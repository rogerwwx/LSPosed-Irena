#include <cassert>
#include <cstdio>
#include <cstdlib>
#include <cstring>
#include <thread>
#include "../main/jni/src/artd_injection.cpp"
extern "C" int __system_property_get(const char *, char *value) { *value = 0; return 0; }
extern "C" int __android_log_write(int, const char *, const char *) { return 0; }
static int calls;
static int testFd;
static int observedChildFd;
static int spawnCalls;
static int reentrantExecCalls;
static bool spawnShouldFail;
static bool expectLocalActions;
static const posix_spawn_file_actions_t *expectedActions;
static char *const *expectedEnv;
static int FakeExecv(const char *path, char *const argv[]) {
    ++calls;
    if (calls == 1) {
        assert(lspd::artd::Prefix(path, "/proc/self/fd/"));
        assert(!(fcntl(testFd, F_GETFD) & FD_CLOEXEC));
        assert(!strcmp(argv[1], "/apex/com.android.art/bin/dex2oat64"));
    } else {
        assert(!strcmp(path, "/apex/com.android.art/bin/dex2oat64"));
        assert(fcntl(testFd, F_GETFD) & FD_CLOEXEC);
        assert(!strcmp(argv[0], "dex2oat64"));
    }
    errno = ENOENT;
    return -1;
}
static int FakeExecve(const char *path, char *const argv[], char *const env[]) {
    assert(env == expectedEnv);
    return FakeExecv(path, argv);
}
static int FakeReentrantExecve(const char *path, char *const argv[], char *const env[]) {
    ++reentrantExecCalls;
    assert(!strcmp(path, "/apex/com.android.art/bin/dex2oat64"));
    assert(!strcmp(argv[0], "dex2oat64"));
    assert(env == expectedEnv);
    return 0;
}
static int FakePosixSpawn(pid_t *, const char *path, const posix_spawn_file_actions_t *actions,
                          const posix_spawnattr_t *, char *const argv[], char *const env[]) {
    ++spawnCalls;
    assert(env == expectedEnv);
    assert(fcntl(testFd, F_GETFD) & FD_CLOEXEC);
    if (spawnCalls == 1) {
        assert(lspd::artd::Prefix(path, "/proc/self/fd/"));
        assert(!strcmp(argv[1], "/apex/com.android.art/bin/dex2oat64"));
        observedChildFd = static_cast<int>(std::strtol(path + 14, nullptr, 10));
        assert(observedChildFd >= 3 && observedChildFd != testFd);
        int childFlags = fcntl(observedChildFd, F_GETFD);
        assert(childFlags >= 0);
        if (expectLocalActions) {
            assert(actions != nullptr && actions != expectedActions);
            assert(childFlags & FD_CLOEXEC);
        } else {
            assert(actions == expectedActions);
            assert(!(childFlags & FD_CLOEXEC));
        }
        // Inside posix_spawn, nested execve on the same thread must not double-rewrite.
        char nestedArg0[] = "dex2oat64";
        char *nestedArgs[] = {nestedArg0, nullptr};
        assert(HookExecve("/apex/com.android.art/bin/dex2oat64", nestedArgs, env) == 0);
        return spawnShouldFail ? ENOENT : 0;
    }
    assert(!strcmp(path, "/apex/com.android.art/bin/dex2oat64"));
    assert(actions == expectedActions);
    assert(!strcmp(argv[0], "dex2oat64"));
    return 0;
}
static int pltScenario;
static int FakePltHook(void *base, const char *symbol, void *replacement, void **original) {
    auto id = reinterpret_cast<uintptr_t>(base);
    if (pltScenario == 1) {
        // Single ELF that only imports execv (no execve).
        if (id == 0x1000 && !strcmp(symbol, "execv")) {
            *original = reinterpret_cast<void *>(FakeExecv);
            return ZN_SUCCESS;
        }
        *original = nullptr;
        return ZN_FAILED;
    }
    if (pltScenario == 2) {
        // Multi-ELF: base1 has execv; base2 has execve + posix_spawn, lacks execv.
        if (id == 0x1000 && !strcmp(symbol, "execv")) {
            *original = reinterpret_cast<void *>(FakeExecv);
            return ZN_SUCCESS;
        }
        if (id == 0x2000 && !strcmp(symbol, "execve")) {
            *original = reinterpret_cast<void *>(FakeExecve);
            return ZN_SUCCESS;
        }
        if (id == 0x2000 && !strcmp(symbol, "posix_spawn")) {
            *original = reinterpret_cast<void *>(FakePosixSpawn);
            return ZN_SUCCESS;
        }
        *original = nullptr;
        return ZN_FAILED;
    }
    if (pltScenario == 3) {
        // Broken pltHook returning ZN_SUCCESS with null or self pointer must be rejected.
        *original = !strcmp(symbol, "execv") ? nullptr : replacement;
        return ZN_SUCCESS;
    }
    return ZN_FAILED;
}
static void ResetOriginals() {
    originalExecv = nullptr;
    originalExecve = nullptr;
    originalPosixSpawn = nullptr;
    originalPosixSpawnp = nullptr;
}
static void TestTargetFilterAndPltInstall() {
    assert(!UseArtDFor(33, "true"));
    assert(!UseArtDFor(34, ""));
    assert(!UseArtDFor(34, "false"));
    assert(UseArtDFor(34, "true"));
    assert(UseArtDFor(34, "1"));
    assert(UseArtDFor(35, ""));
    assert(UseArtDFor(37, "false"));

    assert(IsHookTarget(""));
    assert(IsHookTarget("/apex/com.android.art/bin/artd"));
    assert(IsHookTarget("/apex/com.android.art/lib64/libart.so"));
    assert(IsHookTarget("/apex/com.android.art/lib64/libartd.so"));
    assert(IsHookTarget("/apex/com.android.art/lib64/libarttools.so"));
    assert(IsHookTarget("/apex/com.android.art/lib64/libartbase.so"));
    assert(IsHookTarget("/apex/com.android.art/lib64/libartbased.so"));
    assert(!IsHookTarget("/data/adb/modules/zygisk_lsposed/zygisk/artd.so"));
    assert(!IsHookTarget("/system/lib64/libc.so"));
    assert(!IsHookTarget("linux-vdso.so.1"));

    ZygiskNextAPI api{};
    api.pltHook = FakePltHook;
    void *oneBase[] = {reinterpret_cast<void *>(0x1000)};
    void *twoBases[] = {reinterpret_cast<void *>(0x1000), reinterpret_cast<void *>(0x2000)};

    ResetOriginals();
    pltScenario = 1;
    assert(InstallPltHooks(&api, oneBase, 1) == 1);
    assert(originalExecv == FakeExecv && originalExecve == nullptr);

    ResetOriginals();
    pltScenario = 2;
    assert(InstallPltHooks(&api, twoBases, 2) == 3);
    assert(originalExecv == FakeExecv && originalExecve == FakeExecve && originalPosixSpawn == FakePosixSpawn);

    ResetOriginals();
    pltScenario = 3;
    assert(InstallPltHooks(&api, oneBase, 1) == 0);
    assert(originalExecv == nullptr && originalExecve == nullptr);
}
static void TestReceipt(int ack, bool expected) {
    int sockets[2];
    assert(socketpair(AF_UNIX, SOCK_STREAM | SOCK_CLOEXEC, 0, sockets) == 0);
    BoundSocket(sockets[0]);
    BoundSocket(sockets[1]);
    std::thread lspd([&] {
        unsigned char message[5]{};
        assert(recv(sockets[1], message, sizeof(message), MSG_WAITALL) == sizeof(message));
        const unsigned char expectedMessage[] = {1, 0x01, 0x02, 0x03, 0x04};
        assert(!memcmp(message, expectedMessage, sizeof(message)));
        if (ack >= 0) {
            auto response = static_cast<unsigned char>(ack);
            assert(send(sockets[1], &response, 1, MSG_NOSIGNAL) == 1);
        }
        close(sockets[1]);
    });
    assert(SendReceipt(sockets[0], 0x01020304) == expected);
    close(sockets[0]);
    lspd.join();
}
int main() {
    TestTargetFilterAndPltInstall();
    TestReceipt(1, true);
    TestReceipt(0, false);
    TestReceipt(2, false);
    TestReceipt(-1, false);
    testFd = open("/dev/null", O_RDONLY | O_CLOEXEC);
    assert(testFd >= 0);
    wrappers[1] = testFd;
    enabled = true;
    originalExecv = FakeExecv;
    originalExecve = FakeExecve;
    char arg0[] = "dex2oat64", arg1[] = "--zip-fd=10", env0[] = "A=B";
    char *args[] = {arg0, arg1, nullptr};
    char *env[] = {env0, nullptr};
    expectedEnv = env;
    assert(HookExecv("/apex/com.android.art/bin/dex2oat64", args) == -1);
    assert(calls == 2 && errno == ENOENT && (fcntl(testFd, F_GETFD) & FD_CLOEXEC));
    calls = 0;
    assert(HookExecve("/apex/com.android.art/bin/dex2oat64", args, env) == -1);
    assert(calls == 2 && errno == ENOENT);

    // posix_spawn with null caller actions uses local file_actions and CLOEXEC placeholder FD.
    ResolveSpawnHelpers();
    originalExecve = FakeReentrantExecve;
    originalPosixSpawn = FakePosixSpawn;
    originalPosixSpawnp = FakePosixSpawn;
    pid_t pid = 0;
    spawnCalls = 0;
    reentrantExecCalls = 0;
    observedChildFd = -1;
    spawnShouldFail = true;
    expectLocalActions = true;
    expectedActions = nullptr;
    assert(HookPosixSpawn(&pid, "/apex/com.android.art/bin/dex2oat64", nullptr, nullptr, args, env) == 0);
    assert(spawnCalls == 2 && reentrantExecCalls == 1 && spawnDepth == 0);
    assert(fcntl(observedChildFd, F_GETFD) == -1 && errno == EBADF);
    assert(fcntl(testFd, F_GETFD) & FD_CLOEXEC);

    // posix_spawnp with caller-supplied actions uses a per-call dup FD without mutating wrappers[].
    posix_spawn_file_actions_t callerActions{};
    spawnCalls = 0;
    reentrantExecCalls = 0;
    observedChildFd = -1;
    spawnShouldFail = false;
    expectLocalActions = false;
    expectedActions = &callerActions;
    assert(HookPosixSpawnp(&pid, "/apex/com.android.art/bin/dex2oat64", &callerActions, nullptr, args, env) == 0);
    assert(spawnCalls == 1 && reentrantExecCalls == 1 && spawnDepth == 0);
    assert(fcntl(observedChildFd, F_GETFD) == -1 && errno == EBADF);
    assert(fcntl(testFd, F_GETFD) & FD_CLOEXEC);

    close(testFd);
    puts("artd receipt protocol, multi-ELF PLT, exec/posix_spawn fallback and CLOEXEC tests passed");
}
