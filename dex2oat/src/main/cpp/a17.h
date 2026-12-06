#pragma once

#include <fcntl.h>
#include <sys/mman.h>
#include <sys/sendfile.h>
#include <sys/stat.h>
#include <sys/syscall.h>
#include <sys/time.h>
#include <sys/system_properties.h>

static bool a17_use_artd_for(int sdk, const char *use_art_service) {
    return sdk >= 35 || (sdk == 34 && use_art_service &&
                         (!strcmp(use_art_service, "true") || !strcmp(use_art_service, "1")));
}

static bool a17_use_artd(void) {
    char sdk[PROP_VALUE_MAX] = {};
    __system_property_get("ro.build.version.sdk", sdk);
    char use_art_service[PROP_VALUE_MAX] = {};
    __system_property_get("dalvik.vm.useartservice", use_art_service);
    return a17_use_artd_for(atoi(sdk), use_art_service);
}

// Copy preload library into an anonymous memfd to hide the module path from /proc/<pid>/maps.
// Probe PROT_EXEC in this same dex2oat domain first so strict SELinux policies fall back cleanly.
static int a17_preload_to_memfd(int fd) {
    if (fd < 0) return -1;
#ifdef __NR_memfd_create
    struct stat st;
    if (fstat(fd, &st) != 0 || !S_ISREG(st.st_mode) || st.st_size <= 0) return fd;
    int mem_fd = (int)syscall(__NR_memfd_create, "", 0U);
    if (mem_fd < 0) return fd;
    off_t offset = 0;
    while (offset < st.st_size) {
        ssize_t copied = sendfile(mem_fd, fd, &offset, (size_t)(st.st_size - offset));
        if (copied < 0) {
            if (errno == EINTR) continue;
            close(mem_fd);
            return fd;
        }
        if (copied == 0) {
            close(mem_fd);
            return fd;
        }
    }
    long page_size = sysconf(_SC_PAGESIZE);
    size_t map_len = page_size > 0 ? (size_t)page_size : 4096;
    void *probe = mmap(NULL, map_len, PROT_READ | PROT_EXEC, MAP_PRIVATE, mem_fd, 0);
    if (probe == MAP_FAILED) {
        close(mem_fd);
        return fd;
    }
    munmap(probe, map_len);
    if (lseek(mem_fd, 0, SEEK_SET) != 0) {
        close(mem_fd);
        return fd;
    }
    close(fd);
    return mem_fd;
#else
    return fd;
#endif
}

// Request {version=1, resource}: 1/2=preload32/64, 0x10..0x13=stock32/debug32/64/debug64.
// Reply one byte (1 = OK) with exactly one SCM_RIGHTS descriptor.
static int a17_resource(const char *name, unsigned char resource) {
    int sock = socket(AF_UNIX, SOCK_STREAM | SOCK_CLOEXEC, 0);
    if (sock < 0) return -1;
    struct timeval timeout = {.tv_sec = 1};
    setsockopt(sock, SOL_SOCKET, SO_RCVTIMEO, &timeout, sizeof(timeout));
    setsockopt(sock, SOL_SOCKET, SO_SNDTIMEO, &timeout, sizeof(timeout));
    struct sockaddr_un address = {.sun_family = AF_UNIX};
    snprintf(address.sun_path + 1, sizeof(address.sun_path) - 1, "%s.a17", name);
    if (connect(sock, (struct sockaddr *)&address, sizeof(sa_family_t) + 1 + strlen(address.sun_path + 1))) {
        close(sock); return -1;
    }
    const unsigned char request[2] = {1, resource};
    if (send(sock, request, sizeof(request), MSG_NOSIGNAL) != sizeof(request)) { close(sock); return -1; }
    unsigned char status = 0;
    struct iovec io = {.iov_base = &status, .iov_len = 1};
    union { struct cmsghdr align; char bytes[CMSG_SPACE(sizeof(int) * 4)]; } control = {};
    struct msghdr msg = {.msg_iov = &io, .msg_iovlen = 1,
                        .msg_control = control.bytes, .msg_controllen = sizeof(control.bytes)};
    ssize_t n;
    do { n = recvmsg(sock, &msg, MSG_CMSG_CLOEXEC); } while (n < 0 && errno == EINTR);
    close(sock);
    int fd = -1, count = 0;
    bool valid = n == 1 && status == 1 && !(msg.msg_flags & MSG_CTRUNC);
    if (n < 0) return -1;
    for (struct cmsghdr *c = CMSG_FIRSTHDR(&msg); c; c = CMSG_NXTHDR(&msg, c)) {
        if (c->cmsg_level != SOL_SOCKET || c->cmsg_type != SCM_RIGHTS || c->cmsg_len < CMSG_LEN(0)) {
            valid = false; continue;
        }
        size_t size = c->cmsg_len - CMSG_LEN(0);
        if (size % sizeof(int)) valid = false;
        int *fds = (int *)CMSG_DATA(c);
        for (size_t i = 0; i < size / sizeof(int); ++i) {
            if (count++ == 0) fd = fds[i]; else close(fds[i]);
        }
    }
    unsigned char elf[5];
    struct stat st;
    if (!valid || count != 1 || fstat(fd, &st) || !S_ISREG(st.st_mode) ||
        pread(fd, elf, sizeof(elf), 0) != sizeof(elf) ||
        memcmp(elf, "\177ELF", 4) || elf[4] != LP_SELECT(1, 2) || fcntl(fd, F_SETFD, 0)) {
        if (fd >= 0) close(fd);
        return -1;
    }
    return fd;
}
static int a17_preload(const char *name) {
    return a17_resource(name, LP_SELECT(1, 2));
}

static bool a17_injected(int argc, char **argv) {
    return argc >= 2 && !strncmp(argv[0], "/proc/self/fd/", 14) && !strncmp(argv[1], "/apex/", 6);
}

static int a17_main(int argc, char **argv, const char *socket_name) {
    if (argc < 2) return 1;
    const char *stock = argv[1];
    const char *base = strrchr(stock, '/');
    base = base ? base + 1 : stock;
    // Accept only stock ART paths of this ABI.
    if (strncmp(stock, "/apex/", 6) ||
        (strcmp(base, LP_SELECT("dex2oat32", "dex2oat64")) &&
         strcmp(base, LP_SELECT("dex2oatd32", "dex2oatd64")) &&
         strcmp(base, "dex2oat") && strcmp(base, "dex2oatd"))) return 1;
    struct stat target, self;
    if (stat(stock, &target) || stat("/proc/self/exe", &self)) return 1;
    // The executable descriptor was retained only to cross art_exec. Do not leak it to stock.
    const char prefix[] = "/proc/self/fd/";
    if (!strncmp(argv[0], prefix, sizeof(prefix) - 1)) {
        char *end;
        long wrapper = strtol(argv[0] + sizeof(prefix) - 1, &end, 10);
        struct stat candidate;
        if (!*end && wrapper >= 0 && wrapper <= INT_MAX && !fstat((int)wrapper, &candidate) &&
            candidate.st_dev == self.st_dev && candidate.st_ino == self.st_ino) close((int)wrapper);
    }
    // A late Hook or an older mount namespace can still resolve stock to this wrapper.
    // Let the caller use the daemon's pre-mount stock FD, never recursively exec the path.
    if (target.st_dev == self.st_dev && target.st_ino == self.st_ino) return -2;
    int fd = a17_preload_to_memfd(a17_preload(socket_name));
    char *old = getenv("LD_PRELOAD");
    char *saved = old ? strdup(old) : NULL;
    if (old && !saved) { if (fd >= 0) close(fd); fd = -1; }
    if (fd >= 0) {
        char path[64];
        snprintf(path, sizeof(path), "/proc/self/fd/%d", fd);
        if (setenv("LD_PRELOAD", path, 1) == 0) {
            LOGI("A17: executing stock dex2oat with preload");
            execve(stock, argv + 1, environ);
            PLOGE("A17: enhanced exec failed");
            if (saved) setenv("LD_PRELOAD", saved, 1); else unsetenv("LD_PRELOAD");
        }
        close(fd);
    }
    free(saved);
    LOGW("A17: preload unavailable; executing stock dex2oat");
    execve(stock, argv + 1, environ);
    PLOGE("A17: stock exec failed");
    return 1;
}
