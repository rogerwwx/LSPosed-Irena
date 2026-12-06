#include "artd_exec.h"
#include "zygisk_next_api.h"
#include <android/log.h>
#include <dlfcn.h>
#include <errno.h>
#include <fcntl.h>
#include <link.h>
#include <signal.h>
#include <spawn.h>
#include <sys/socket.h>
#include <sys/stat.h>
#include <sys/system_properties.h>
#include <sys/time.h>
#include <sys/un.h>
#include <sys/xattr.h>
#include <unistd.h>

namespace {
using namespace lspd::artd;
using ExecvFn = int (*)(const char *, char *const []);
using ExecveFn = int (*)(const char *, char *const [], char *const []);
using PosixSpawnFn = int (*)(pid_t *, const char *, const posix_spawn_file_actions_t *,
                             const posix_spawnattr_t *, char *const [], char *const []);
using SpawnActionsInitFn = int (*)(posix_spawn_file_actions_t *);
using SpawnActionsAddDup2Fn = int (*)(posix_spawn_file_actions_t *, int, int);
using SpawnActionsDestroyFn = int (*)(posix_spawn_file_actions_t *);

constexpr size_t kMaxHookTargets = 16;
int wrappers[2] = {-1, -1};
ExecvFn originalExecv = nullptr;
ExecveFn originalExecve = nullptr;
PosixSpawnFn originalPosixSpawn = nullptr;
PosixSpawnFn originalPosixSpawnp = nullptr;
SpawnActionsInitFn spawnActionsInit = nullptr;
SpawnActionsAddDup2Fn spawnActionsAddDup2 = nullptr;
SpawnActionsDestroyFn spawnActionsDestroy = nullptr;
__thread int spawnDepth = 0;
bool enabled = false;
constexpr const char *kReceipt = "/data/adb/lspd/artd_receipt";
void Log(const char *message) {
#ifndef LOG_DISABLED
    __android_log_write(ANDROID_LOG_INFO, "LSPosedDex2Oat", message);
#else
    (void)message;
#endif
}

struct SpawnGuard {
    SpawnGuard() { ++spawnDepth; }
    ~SpawnGuard() { --spawnDepth; }
};

int Execute(const char *path, char *const argv[], char *const env[], bool explicitEnv) {
    ExecvFn execvFn = __atomic_load_n(&originalExecv, __ATOMIC_ACQUIRE);
    ExecveFn execveFn = __atomic_load_n(&originalExecve, __ATOMIC_ACQUIRE);
    if (explicitEnv ? !execveFn : !execvFn) {
        errno = ENOSYS;
        return -1;
    }
    if (spawnDepth > 0) {
        return explicitEnv ? execveFn(path, argv, env) : execvFn(path, argv);
    }
    Rewrite changed{};
    bool rewrite = __atomic_load_n(&enabled, __ATOMIC_ACQUIRE) && Build(path, argv, wrappers, changed);
    int flags = rewrite ? fcntl(changed.fd, F_GETFD) : -1;
    rewrite = rewrite && flags >= 0 && fcntl(changed.fd, F_SETFD, flags & ~FD_CLOEXEC) == 0;
    int result = explicitEnv
        ? execveFn(rewrite ? changed.executable : path, rewrite ? changed.args : argv, env)
        : execvFn(rewrite ? changed.executable : path, rewrite ? changed.args : argv);
    int error = errno;
    if (rewrite) {
        fcntl(changed.fd, F_SETFD, flags);
        // A returning exec has not started the wrapper: retry the original compile attempt.
        return explicitEnv ? execveFn(path, argv, env) : execvFn(path, argv);
    }
    errno = error;
    return result;
}
int HookExecv(const char *path, char *const argv[]) { return Execute(path, argv, nullptr, false); }
int HookExecve(const char *path, char *const argv[], char *const env[]) { return Execute(path, argv, env, true); }

int Spawn(PosixSpawnFn original, pid_t *pid, const char *path,
          const posix_spawn_file_actions_t *actions, const posix_spawnattr_t *attr,
          char *const argv[], char *const env[]) {
    if (!original) return ENOSYS;
    if (spawnDepth > 0 || !__atomic_load_n(&enabled, __ATOMIC_ACQUIRE)) {
        return original(pid, path, actions, attr, argv, env);
    }
    Rewrite probe{};
    if (!Build(path, argv, wrappers, probe)) {
        return original(pid, path, actions, attr, argv, env);
    }
    int width = probe.fd == wrappers[1] ? 1 : probe.fd == wrappers[0] ? 0 : -1;
    if (width < 0) {
        return original(pid, path, actions, attr, argv, env);
    }
    // Never toggle FD_CLOEXEC on the shared wrappers[] FD in a multithreaded parent.
    // Prefer a CLOEXEC placeholder FD duplicated into the child via local file_actions.
    bool useLocalActions = actions == nullptr && spawnActionsInit && spawnActionsAddDup2 && spawnActionsDestroy;
    int childFd = fcntl(probe.fd, useLocalActions ? F_DUPFD_CLOEXEC : F_DUPFD, 3);
    if (childFd < 0) {
        return original(pid, path, actions, attr, argv, env);
    }
    int spawnWrappers[2] = {width == 0 ? childFd : -1, width == 1 ? childFd : -1};
    Rewrite changed{};
    if (!Build(path, argv, spawnWrappers, changed)) {
        close(childFd);
        return original(pid, path, actions, attr, argv, env);
    }
    posix_spawn_file_actions_t localActions{};
    bool actionsReady = false;
    const posix_spawn_file_actions_t *effectiveActions = actions;
    if (useLocalActions) {
        if (spawnActionsInit(&localActions) != 0) {
            close(childFd);
            return original(pid, path, actions, attr, argv, env);
        }
        actionsReady = true;
        if (spawnActionsAddDup2(&localActions, probe.fd, childFd) != 0) {
            spawnActionsDestroy(&localActions);
            close(childFd);
            return original(pid, path, actions, attr, argv, env);
        }
        effectiveActions = &localActions;
    }
    int result;
    {
        SpawnGuard guard;
        result = original(pid, changed.executable, effectiveActions, attr, changed.args, env);
    }
    if (actionsReady) spawnActionsDestroy(&localActions);
    close(childFd);
    if (result != 0) {
        SpawnGuard guard;
        return original(pid, path, actions, attr, argv, env);
    }
    return 0;
}
int HookPosixSpawn(pid_t *pid, const char *path, const posix_spawn_file_actions_t *actions,
                   const posix_spawnattr_t *attr, char *const argv[], char *const env[]) {
    return Spawn(__atomic_load_n(&originalPosixSpawn, __ATOMIC_ACQUIRE), pid, path, actions, attr, argv, env);
}
int HookPosixSpawnp(pid_t *pid, const char *path, const posix_spawn_file_actions_t *actions,
                    const posix_spawnattr_t *attr, char *const argv[], char *const env[]) {
    return Spawn(__atomic_load_n(&originalPosixSpawnp, __ATOMIC_ACQUIRE), pid, path, actions, attr, argv, env);
}

bool IsHookTarget(const char *name) {
    if (!name || !name[0]) return true;
    const char *base = Base(name);
    return Equal(base, "artd") || Equal(base, "libart.so") || Equal(base, "libartd.so") ||
           Equal(base, "libarttools.so") || Equal(base, "libartbase.so") || Equal(base, "libartbased.so");
}
struct HookTargets {
    void *bases[kMaxHookTargets];
    size_t count;
};
int CollectArtTargets(dl_phdr_info *info, size_t, void *result) {
    if (!info || !info->dlpi_addr || !IsHookTarget(info->dlpi_name)) return 0;
    auto *targets = static_cast<HookTargets *>(result);
    void *base = reinterpret_cast<void *>(info->dlpi_addr);
    for (size_t i = 0; i < targets->count; ++i) {
        if (targets->bases[i] == base) return 0;
    }
    if (targets->count < kMaxHookTargets) targets->bases[targets->count++] = base;
    return 0;
}
void ResolveSpawnHelpers() {
    spawnActionsInit = reinterpret_cast<SpawnActionsInitFn>(dlsym(RTLD_DEFAULT, "posix_spawn_file_actions_init"));
    spawnActionsAddDup2 = reinterpret_cast<SpawnActionsAddDup2Fn>(dlsym(RTLD_DEFAULT, "posix_spawn_file_actions_adddup2"));
    spawnActionsDestroy = reinterpret_cast<SpawnActionsDestroyFn>(dlsym(RTLD_DEFAULT, "posix_spawn_file_actions_destroy"));
}
template <typename Fn>
bool HookSymbol(const ZygiskNextAPI *api, void *base, const char *symbol, Fn replacement, Fn &original) {
    void *previous = nullptr;
    if (api->pltHook(base, symbol, reinterpret_cast<void *>(replacement), &previous) != ZN_SUCCESS) {
        return false;
    }
    if (!previous || previous == reinterpret_cast<void *>(replacement)) {
        return false;
    }
    Fn prevFn = reinterpret_cast<Fn>(previous);
    Fn expected = nullptr;
    __atomic_compare_exchange_n(&original, &expected, prevFn, false, __ATOMIC_RELEASE, __ATOMIC_RELAXED);
    return true;
}
size_t InstallPltHooks(const ZygiskNextAPI *api, void *const *bases, size_t count) {
    if (!api || !api->pltHook || !bases || !count) return 0;
    size_t hooked = 0;
    for (size_t i = 0; i < count; ++i) {
        if (!bases[i]) continue;
        if (HookSymbol(api, bases[i], "execv", HookExecv, originalExecv)) ++hooked;
        if (HookSymbol(api, bases[i], "execve", HookExecve, originalExecve)) ++hooked;
        if (HookSymbol(api, bases[i], "posix_spawn", HookPosixSpawn, originalPosixSpawn)) ++hooked;
        if (HookSymbol(api, bases[i], "posix_spawnp", HookPosixSpawnp, originalPosixSpawnp)) ++hooked;
    }
    return hooked;
}
void BoundSocket(int fd) {
    timeval timeout{1, 0};
    setsockopt(fd, SOL_SOCKET, SO_RCVTIMEO, &timeout, sizeof(timeout));
    setsockopt(fd, SOL_SOCKET, SO_SNDTIMEO, &timeout, sizeof(timeout));
}
bool ReceiveWrappers(int fd) {
    unsigned char request = 5, mask = 0;
    if (send(fd, &request, 1, MSG_NOSIGNAL) != 1 || recv(fd, &mask, 1, MSG_WAITALL) != 1) return false;
    union { cmsghdr align; char bytes[CMSG_SPACE(2 * sizeof(int))]; } control{};
    unsigned char count = 0;
    iovec io{&count, 1};
    msghdr msg{};
    msg.msg_iov = &io; msg.msg_iovlen = 1;
    msg.msg_control = control.bytes; msg.msg_controllen = sizeof(control.bytes);
    int received[2] = {-1, -1};
    ssize_t n = recvmsg(fd, &msg, MSG_CMSG_CLOEXEC);
    if (n < 0) return false;
    size_t total = 0;
    bool valid = n == 1 && !(msg.msg_flags & MSG_CTRUNC) && (mask & ~3) == 0;
    for (cmsghdr *c = CMSG_FIRSTHDR(&msg); c; c = CMSG_NXTHDR(&msg, c)) {
        if (c->cmsg_level != SOL_SOCKET || c->cmsg_type != SCM_RIGHTS || c->cmsg_len < CMSG_LEN(0)) { valid = false; continue; }
        size_t bytes = c->cmsg_len - CMSG_LEN(0);
        if (bytes % sizeof(int)) valid = false;
        size_t nfds = bytes / sizeof(int);
        auto *fds = reinterpret_cast<int *>(CMSG_DATA(c));
        for (size_t i = 0; i < nfds; ++i) {
            if (total < 2) received[total++] = fds[i];
            else { close(fds[i]); valid = false; }
        }
    }
    size_t expected = !!(mask & 1) + !!(mask & 2);
    valid = valid && total == expected && count == expected && total != 0;
    if (!valid) { for (int f : received) if (f >= 0) close(f); return false; }
    size_t next = 0;
    if (mask & 1) wrappers[1] = received[next++];
    if (mask & 2) wrappers[0] = received[next];
    return true;
}
bool UseArtDFor(unsigned sdk, const char *useArtService) {
    return sdk >= 35 || (sdk == 34 && (Equal(useArtService, "true") || Equal(useArtService, "1")));
}
void Loaded(void *handle, const ZygiskNextAPI *api) {
    Log("artd ZN module loaded; checking artd injection");
    char sdk[PROP_VALUE_MAX]{};
    __system_property_get("ro.build.version.sdk", sdk);
    unsigned version = 0;
    for (const char *p = sdk; *p >= '0' && *p <= '9'; ++p) version = version * 10 + (*p - '0');
    char useArtService[PROP_VALUE_MAX]{};
    __system_property_get("dalvik.vm.useartservice", useArtService);
    if (!UseArtDFor(version, useArtService) || !api || !api->pltHook || !api->connectCompanion) {
        Log("artd injection disabled: SDK or ZN API unavailable"); return;
    }
    char exe[256]{};
    ssize_t n = readlink("/proc/self/exe", exe, sizeof(exe) - 1);
    if (n <= 0 || !Equal(Base(exe), "artd")) { Log("A17 injection skipped: executable is not artd"); return; }
    HookTargets targets{};
    dl_iterate_phdr(CollectArtTargets, &targets);
    if (targets.count == 0) { Log("A17 injection failed: no artd/libart hook target loaded"); return; }
    int fd = api->connectCompanion(handle);
    if (fd < 0) { Log("A17 injection failed: cannot connect companion"); return; }
    BoundSocket(fd);
    bool ready = ReceiveWrappers(fd);
    close(fd);
    if (!ready) { Log("A17 injection failed: no valid wrapper FD (check labels/ABI)"); return; }
    ResolveSpawnHelpers();
    // Only the PLT entries: artd has no execmem, so an inline hook of the libc symbol
    // cannot even mprotect the page it patches, and the failed patch takes artd down with
    // it. Hook whichever exec/posix_spawn entries exist across artd and libart* ELFs.
    if (InstallPltHooks(api, targets.bases, targets.count) > 0) {
        __atomic_store_n(&enabled, true, __ATOMIC_RELEASE);
        Log("A17 artd exec hooks ready");
        int status = api->connectCompanion(handle);
        if (status >= 0) {
            BoundSocket(status);
            unsigned char request = 6, ack = 0;
            if (send(status, &request, 1, MSG_NOSIGNAL) != 1 || recv(status, &ack, 1, MSG_WAITALL) != 1 || ack != 1)
                Log("A17 injection ready but companion status acknowledgement failed");
            close(status);
        } else Log("A17 injection ready but status connection failed");
    } else Log("A17 injection failed: exec/posix_spawn PLT hook installation failed");
}
bool ArtDAlive(int pid) {
    if (pid <= 0 || kill(pid, 0)) return false;
    char path[kMaxText]{}, exe[256]{};
    size_t n = 0;
    Append(path, n, "/proc/"); Number(path, n, pid); Append(path, n, "/exe");
    return readlink(path, exe, sizeof(exe) - 1) > 0 && Equal(Base(exe), "artd");
}
bool SendReceipt(int fd, int pid) {
    // 固定长度、网络字节序，与 lspd 的 DataInputStream.readInt 对应。
    unsigned char receipt[] = {1, static_cast<unsigned char>(pid >> 24),
                               static_cast<unsigned char>(pid >> 16),
                               static_cast<unsigned char>(pid >> 8), static_cast<unsigned char>(pid)};
    size_t sent = 0;
    while (sent < sizeof(receipt)) {
        ssize_t n = send(fd, receipt + sent, sizeof(receipt) - sent, MSG_NOSIGNAL);
        if (n < 0 && errno == EINTR) continue;
        if (n <= 0) return false;
        sent += static_cast<size_t>(n);
    }
    unsigned char ack = 0;
    ssize_t received;
    do { received = recv(fd, &ack, 1, MSG_WAITALL); } while (received < 0 && errno == EINTR);
    return received == 1 && ack == 1;
}
bool ForwardReceipt(int pid) {
    int fd = socket(AF_UNIX, SOCK_STREAM | SOCK_CLOEXEC, 0);
    if (fd < 0) return false;
    BoundSocket(fd);
    sockaddr_un address{};
    address.sun_family = AF_UNIX;
    size_t n = 0;
    while (kReceipt[n]) { address.sun_path[n] = kReceipt[n]; ++n; }
    bool received = connect(fd, reinterpret_cast<sockaddr *>(&address), sizeof(address)) == 0
                    && SendReceipt(fd, pid);
    close(fd);
    if (!received) Log("A17 companion could not deliver Hook receipt to lspd");
    return received;
}
void Connected(int fd) {
    BoundSocket(fd);
    unsigned char request = 0;
    if (recv(fd, &request, 1, MSG_WAITALL) != 1) { close(fd); return; }
    if (request == 6) {
        ucred peer{};
        socklen_t size = sizeof(peer);
        unsigned char ack = 0;
        if (!getsockopt(fd, SOL_SOCKET, SO_PEERCRED, &peer, &size) && ArtDAlive(peer.pid)) {
            // 成功记录由 lspd 持有，不随 companion 或空闲 artd 退出而丢失。
            ack = ForwardReceipt(peer.pid) ? 1 : 0;
        }
        send(fd, &ack, 1, MSG_NOSIGNAL); close(fd); return;
    }
    if (request != 5) { close(fd); return; }
    int fds[2];
    unsigned char count = 0, mask = 0;
    const char *paths[] = {"/data/adb/modules/zygisk_lsposed/bin/dex2oat64", "/data/adb/modules/zygisk_lsposed/bin/dex2oat32"};
    for (unsigned i = 0; i < 2; ++i) {
        int f = open(paths[i], O_RDONLY | O_CLOEXEC | O_NOFOLLOW);
        struct stat st{};
        unsigned char elf[5]{};
        char context[64]{};
        ssize_t contextSize = f >= 0 ? fgetxattr(f, "security.selinux", context, sizeof(context) - 1) : -1;
        if (f >= 0 && fstat(f, &st) == 0 && S_ISREG(st.st_mode) && st.st_uid == 0 && !(st.st_mode & 0022) &&
            pread(f, elf, sizeof(elf), 0) == sizeof(elf) && elf[0] == 0x7f && elf[1] == 'E' &&
            elf[2] == 'L' && elf[3] == 'F' && elf[4] == (i == 0 ? 2 : 1) &&
            contextSize > 0 && Equal(context, "u:object_r:dex2oat_exec:s0")) {
            fds[count++] = f; mask |= 1 << i;
        }
        else if (f >= 0) close(f);
    }
    if (send(fd, &mask, 1, MSG_NOSIGNAL) == 1 && count) {
        union { cmsghdr align; char bytes[CMSG_SPACE(2 * sizeof(int))]; } control{};
        iovec io{&count, 1};
        msghdr msg{};
        msg.msg_iov = &io; msg.msg_iovlen = 1;
        msg.msg_control = control.bytes; msg.msg_controllen = CMSG_SPACE(count * sizeof(int));
        cmsghdr *c = CMSG_FIRSTHDR(&msg);
        c->cmsg_level = SOL_SOCKET; c->cmsg_type = SCM_RIGHTS; c->cmsg_len = CMSG_LEN(count * sizeof(int));
        for (unsigned i = 0; i < count; ++i) reinterpret_cast<int *>(CMSG_DATA(c))[i] = fds[i];
        sendmsg(fd, &msg, MSG_NOSIGNAL);
    }
    for (unsigned i = 0; i < count; ++i) close(fds[i]);
    close(fd);
}
}
extern "C" {
__attribute__((visibility("default"))) ZygiskNextModule zn_module = {ZYGISK_NEXT_API_VERSION, Loaded};
__attribute__((visibility("default"))) ZygiskNextCompanionModule zn_companion_module = {ZYGISK_NEXT_API_VERSION, nullptr, Connected};
}
