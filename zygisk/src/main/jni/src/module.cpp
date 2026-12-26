#include <common/config.h>
#include <common/logging.h>
#include <core/context.h>
#include <core/art_inline_hook_invalidation.h>
#include <core/native_api.h>
#include <elf/elf_image.h>
#include <elf/symbol_cache.h>
#include <fcntl.h>
#include <jni/jni_bridge.h>
#include <sys/socket.h>
#include <sys/stat.h>
#include <sys/system_properties.h>
#include <sys/time.h>
#include <unistd.h>

#include <cerrno>
#include <cstdint>
#include <cstdlib>
#include <cstring>
#include <mutex>
#include <string>
#include <string_view>
#include <unordered_map>
#include <unordered_set>

#include "api/zygisk.h"

#include "ipc_bridge.h"

using namespace std::literals::string_view_literals;

namespace lspd::native::module {

namespace {

// 仅由 root 权限的 daemon 写入、Zygisk 伴生进程读取的作用域快照路径，位于 0700 的 /data/adb 下。
constexpr auto kActiveScopePath = "/data/adb/lspd/config/active_scope";
constexpr auto kBootIdPath = "/proc/sys/kernel/random/boot_id";
constexpr std::string_view kScopeMagic = "lspd-scope 1";
constexpr std::string_view kBootIdPrefix = "boot_id=";
constexpr std::string_view kManagerUidPrefix = "manager_uid=";
constexpr uint32_t kMaxProcessNameLength = 4096;
constexpr size_t kMaxScopeFileBytes = 4u << 20;
constexpr time_t kCompanionTimeoutSeconds = 2;

struct ScopeQueryHeader {
    uint32_t uid;
    uint32_t name_len;
};

bool SetSocketTimeout(int fd, time_t seconds) {
    timeval tv{.tv_sec = seconds, .tv_usec = 0};
    return setsockopt(fd, SOL_SOCKET, SO_RCVTIMEO, &tv, sizeof(tv)) == 0 &&
           setsockopt(fd, SOL_SOCKET, SO_SNDTIMEO, &tv, sizeof(tv)) == 0;
}

bool RecvAll(int fd, void *buffer, size_t length) {
    auto *out = static_cast<char *>(buffer);
    size_t received = 0;
    while (received < length) {
        const ssize_t n = recv(fd, out + received, length - received, 0);
        if (n < 0 && errno == EINTR) continue;
        if (n <= 0) return false;
        received += static_cast<size_t>(n);
    }
    return true;
}

bool SendAll(int fd, const void *buffer, size_t length) {
    const auto *in = static_cast<const char *>(buffer);
    size_t sent = 0;
    while (sent < length) {
        const ssize_t n = send(fd, in + sent, length - sent, MSG_NOSIGNAL);
        if (n < 0 && errno == EINTR) continue;
        if (n <= 0) return false;
        sent += static_cast<size_t>(n);
    }
    return true;
}

bool ReadSmallFile(const char *path, std::string &out) {
    out.clear();
    const int fd = open(path, O_RDONLY | O_CLOEXEC);
    if (fd < 0) return false;
    char buf[4096];
    while (true) {
        const ssize_t n = read(fd, buf, sizeof(buf));
        if (n < 0 && errno == EINTR) continue;
        if (n < 0) {
            close(fd);
            out.clear();
            return false;
        }
        if (n == 0) break;
        if (out.size() + static_cast<size_t>(n) > kMaxScopeFileBytes) {
            close(fd);
            out.clear();
            return false;
        }
        out.append(buf, static_cast<size_t>(n));
    }
    close(fd);
    return true;
}

std::string_view TrimLine(std::string_view line) {
    while (!line.empty() && (line.back() == '\r' || line.back() == '\n')) {
        line.remove_suffix(1);
    }
    return line;
}

const std::string &GetCurrentBootId() {
    static const std::string boot_id = [] {
        std::string content;
        if (!ReadSmallFile(kBootIdPath, content)) return std::string{};
        const auto nl = content.find('\n');
        return std::string(TrimLine(std::string_view(content).substr(0, nl)));
    }();
    return boot_id;
}

struct ScopeCache {
    std::mutex mutex;
    bool loaded = false;
    bool valid = false;
    ino_t ino = 0;
    off_t size = 0;
    time_t mtime_sec = 0;
    long mtime_nsec = 0;
    int32_t manager_uid = -1;
    std::unordered_map<uint32_t, std::unordered_set<std::string>> scopes_by_uid;

    bool ReloadLocked(const struct stat &st) {
        loaded = true;
        valid = false;
        ino = st.st_ino;
        size = st.st_size;
        mtime_sec = st.st_mtim.tv_sec;
        mtime_nsec = st.st_mtim.tv_nsec;
        manager_uid = -1;
        scopes_by_uid.clear();

        std::string content;
        if (!ReadSmallFile(kActiveScopePath, content)) return false;

        size_t pos = 0;
        auto next_line = [&](std::string_view &out) -> bool {
            if (pos >= content.size()) return false;
            const auto end = content.find('\n', pos);
            const auto len = end == std::string::npos ? content.size() - pos : end - pos;
            out = TrimLine(std::string_view(content).substr(pos, len));
            pos = end == std::string::npos ? content.size() : end + 1;
            return true;
        };

        std::string_view header;
        if (!next_line(header) || header != kScopeMagic) return false;

        std::string_view boot_line;
        if (!next_line(boot_line) || boot_line.rfind(kBootIdPrefix, 0) != 0) return false;
        const auto &current_boot_id = GetCurrentBootId();
        if (current_boot_id.empty() ||
            boot_line.substr(kBootIdPrefix.size()) != current_boot_id) {
            return false;
        }

        std::string_view manager_line;
        if (!next_line(manager_line) || manager_line.rfind(kManagerUidPrefix, 0) != 0) {
            return false;
        }
        {
            std::string uid_str(manager_line.substr(kManagerUidPrefix.size()));
            char *end = nullptr;
            const long parsed = std::strtol(uid_str.c_str(), &end, 10);
            if (!end || *end != '\0') return false;
            manager_uid = static_cast<int32_t>(parsed);
        }

        std::string_view entry;
        while (next_line(entry)) {
            if (entry.empty()) continue;
            const auto tab = entry.find('\t');
            if (tab == std::string_view::npos || tab == 0 || tab + 1 >= entry.size()) continue;
            std::string uid_str(entry.substr(0, tab));
            char *end = nullptr;
            const unsigned long uid = std::strtoul(uid_str.c_str(), &end, 10);
            if (!end || *end != '\0') continue;
            scopes_by_uid[static_cast<uint32_t>(uid)].emplace(entry.substr(tab + 1));
        }

        valid = true;
        return true;
    }

    bool ShouldInject(uint32_t uid, const std::string &process_name) {
        std::lock_guard<std::mutex> lock(mutex);
        struct stat st{};
        if (stat(kActiveScopePath, &st) != 0 || !S_ISREG(st.st_mode)) {
            // 快照尚未就绪（例如早期启动或 daemon 重启中）时放行，回退到 BridgeService 判断。
            loaded = false;
            valid = false;
            return true;
        }
        if (!loaded || st.st_ino != ino || st.st_size != size ||
            st.st_mtim.tv_sec != mtime_sec || st.st_mtim.tv_nsec != mtime_nsec) {
            ReloadLocked(st);
        }
        if (!valid) return true;
        if (manager_uid >= 0 && uid == static_cast<uint32_t>(manager_uid)) return true;
        const auto it = scopes_by_uid.find(uid);
        if (it == scopes_by_uid.end()) return false;
        return it->second.find(process_name) != it->second.end();
    }
};

ScopeCache &GetScopeCache() {
    static ScopeCache cache;
    return cache;
}

bool QueryCompanionScope(zygisk::Api *api, uid_t uid, std::string_view process_name) {
    if (!api || process_name.empty() || process_name.size() > kMaxProcessNameLength) {
        return true;
    }
    const int fd = api->connectCompanion();
    if (fd < 0) return true;

    SetSocketTimeout(fd, kCompanionTimeoutSeconds);
    const ScopeQueryHeader header{
        .uid = static_cast<uint32_t>(uid),
        .name_len = static_cast<uint32_t>(process_name.size()),
    };
    uint8_t decision = 1;
    const bool ok = SendAll(fd, &header, sizeof(header)) &&
                    SendAll(fd, process_name.data(), process_name.size()) &&
                    RecvAll(fd, &decision, sizeof(decision));
    close(fd);
    return ok ? (decision != 0) : true;
}

}  // namespace

void ScopeCompanionHandler(int client_fd) {
    SetSocketTimeout(client_fd, kCompanionTimeoutSeconds);
    ScopeQueryHeader header{};
    if (!RecvAll(client_fd, &header, sizeof(header)) || header.name_len == 0 ||
        header.name_len > kMaxProcessNameLength) {
        return;
    }
    std::string process_name(header.name_len, '\0');
    if (!RecvAll(client_fd, process_name.data(), header.name_len)) {
        return;
    }
    const uint8_t decision = GetScopeCache().ShouldInject(header.uid, process_name) ? 1 : 0;
    SendAll(client_fd, &decision, sizeof(decision));
}

// --- Process UID Constants ---
// Values used to identify special Android processes to avoid injection.
// https://android.googlesource.com/platform/system/core/+/master/libcutils/include/private/android_filesystem_config.h

// The range of UIDs used for isolated processes (e.g., web renderers, WebView).
constexpr int FIRST_ISOLATED_UID = 99000;
constexpr int LAST_ISOLATED_UID = 99999;

// The range of UIDs used for application zygotes, which are also not targets.
constexpr int FIRST_APP_ZYGOTE_ISOLATED_UID = 90000;
constexpr int LAST_APP_ZYGOTE_ISOLATED_UID = 98999;

// UID for the process responsible for creating shared RELRO files.
constexpr int SHARED_RELRO_UID = 1037;

// Android uses this to separate users. UID = AppID + UserID * 10000.
constexpr int PER_USER_RANGE = 100000;

constexpr uid_t kManagerUid = INJECTED_AID;  // com.android.shell
constexpr uid_t GID_INET = 3003;     // Android's Internet group ID.

// A simply ConfigBridge implemnetation holding obfuscation maps in memory
using obfuscation_map_t = std::map<std::string, std::string>;
class ConfigImpl : public ConfigBridge {
public:
    inline static void Init() { instance_ = std::make_unique<ConfigImpl>(); }

    virtual obfuscation_map_t &obfuscation_map() override { return obfuscation_map_; }

    virtual void obfuscation_map(obfuscation_map_t m) override { obfuscation_map_ = std::move(m); }

private:
    ConfigImpl() = default;

    friend std::unique_ptr<ConfigImpl> std::make_unique<ConfigImpl>();
    obfuscation_map_t obfuscation_map_;
};

/**
 * @class LspdModule
 * @brief The core implementation of the Zygisk module for the LSPosed framework.
 *
 * This class is the main entry point for Zygisk. It inherits from:
 * - zygisk::ModuleBase:      To receive lifecycle callbacks from the Zygisk loader.
 * - lspd::native::Context: To gain the core injection capabilities (DEX loading, ART hooking)
 *                            from the 'native' library.
 *
 * It orchestrates the injection process by deciding which processes to target,
 * using the IPCBridge to fetch the framework from the manager service, and then
 * using the Context base to perform the actual injection.
 */
class LspdModule : public zygisk::ModuleBase, public lspd::native::Context {
public:
    void onLoad(zygisk::Api *api, JNIEnv *env) override;
    void preAppSpecialize(zygisk::AppSpecializeArgs *args) override;
    void postAppSpecialize(const zygisk::AppSpecializeArgs *args) override;
    void preServerSpecialize(zygisk::ServerSpecializeArgs *args) override;
    void postServerSpecialize(const zygisk::ServerSpecializeArgs *args) override;

protected:
    /**
     * @brief Provides the concrete implementation for loading the framework DEX.
     *
     * This method is a pure virtual in the native::core::Context base class and
     * must be implemented here.
     * It uses an InMemoryDexClassLoader to load our framework into the target process.
     */
    void LoadDex(JNIEnv *env, PreloadedDex &&dex) override;

    /**
     * @brief Provides the concrete implementation for finding the Java entry
     * class.
     *
     * This method is also a pure virtual in the base class.
     * It uses the obfuscation map to determine the real entry class name and
     * finds it in the ClassLoader we created in LoadDex.
     */
    void SetupEntryClass(JNIEnv *env) override;

private:
    /**
     * @brief Encapsulates the logic for telling Zygisk whether to unload our library.
     *
     * If we don't inject into a process, we allow Zygisk to dlclose our .so.
     * Otherwise, we MUST prevent this.
     * @param unload True to allow unloading, false to prevent it.
     */
    void SetAllowUnload(bool unload);

    zygisk::Api *api_ = nullptr;
    JNIEnv *env_ = nullptr;

    // --- ART Hooker Configuration ---
    const lsplant::InitInfo init_info_{
        .inline_hooker =
            [](auto target, auto replace) -> void * {
                void *backup = nullptr;
                if (HookInline(target, replace, &backup) != 0) return nullptr;
                RecordArtInlineHookInvalidationTarget(target);
                return backup;
            },
        .inline_unhooker = [](auto target) {
            if (UnhookInline(target) != 0) return false;
            ForgetArtInlineHookInvalidationTarget(target);
            return true;
        },
        .art_symbol_resolver =
            [](auto symbol) { return ElfSymbolCache::GetArt()->getSymbAddress(symbol); },
        .art_symbol_prefix_resolver =
            [](auto symbol) { return ElfSymbolCache::GetArt()->getSymbPrefixFirstAddress(symbol); },
    };

    // State managed within the class instance for each forked process.
    bool should_inject_ = false;
    bool is_manager_app_ = false;
};

// =========================================================================================
// Implementation of LspdModule
// =========================================================================================

void LspdModule::LoadDex(JNIEnv *env, PreloadedDex &&dex) {
    LOGV("Loading framework DEX into memory (size: {}).", dex.size());

    // Get the system ClassLoader. This will be the parent of our new loader.
    auto classloader_class = lsplant::JNI_FindClass(env, "java/lang/ClassLoader");
    if (!classloader_class) {
        LOGE("Failed to find java.lang.ClassLoader");
        return;
    }
    auto getsyscl_mid = lsplant::JNI_GetStaticMethodID(
        env, classloader_class.get(), "getSystemClassLoader", "()Ljava/lang/ClassLoader;");
    auto system_classloader =
        lsplant::JNI_CallStaticObjectMethod(env, classloader_class.get(), getsyscl_mid);
    if (!system_classloader) {
        LOGE("Failed to get SystemClassLoader");
        return;
    }

    // Create a Java ByteBuffer wrapping our in-memory DEX data.
    auto byte_buffer_class = lsplant::JNI_FindClass(env, "java/nio/ByteBuffer");
    if (!byte_buffer_class) {
        LOGE("Failed to find java.nio.ByteBuffer");
        return;
    }
    auto dex_buffer =
        lsplant::ScopedLocalRef(env, env->NewDirectByteBuffer(dex.data(), dex.size()));
    if (!dex_buffer) {
        LOGE("Failed to create DirectByteBuffer for DEX.");
        return;
    }

    // Create an InMemoryDexClassLoader instance.
    auto in_memory_cl_class = lsplant::JNI_FindClass(env, "dalvik/system/InMemoryDexClassLoader");
    if (!in_memory_cl_class) {
        LOGE("Failed to find InMemoryDexClassLoader.");
        return;
    }
    auto init_mid = lsplant::JNI_GetMethodID(env, in_memory_cl_class.get(), "<init>",
                                             "(Ljava/nio/ByteBuffer;Ljava/lang/ClassLoader;)V");
    if (!init_mid) {
        LOGE("Failed to find InMemoryDexClassLoader constructor.");
        return;
    }

    auto new_cl =
        lsplant::ScopedLocalRef(env, env->NewObject(in_memory_cl_class.get(), init_mid,
                                                    dex_buffer.get(), system_classloader.get()));
    if (env->ExceptionCheck() || !new_cl) {
        LOGE("Failed to create InMemoryDexClassLoader instance.");
        env->ExceptionClear();
        return;
    }

    // Store a global reference to our new ClassLoader.
    inject_class_loader_ = env->NewGlobalRef(new_cl.get());
    LOGV("Framework ClassLoader created successfully.");
}

void LspdModule::SetupEntryClass(JNIEnv *env) {
    if (!inject_class_loader_) {
        LOGE("Cannot setup entry class: ClassLoader is null.");
        return;
    }

    // Use the obfuscation map from the config to get the real class name.
    const auto &obfs_map = ConfigBridge::GetInstance()->obfuscation_map();
    std::string entry_class_name;
    entry_class_name = obfs_map.at("org.lsposed.lspd.core.") + "Main";

    // We must find the class through our custom ClassLoader.
    auto entry_class = this->FindClassFromLoader(env, inject_class_loader_, entry_class_name);
    if (!entry_class) {
        LOGE("Failed to find entry class '{}' in the loaded DEX.", entry_class_name.c_str());
        return;
    }

    // Store a global reference to the entry class.
    entry_class_ = lsplant::JNI_NewGlobalRef(env, entry_class);
    LOGV("Framework entry class '{}' located.", entry_class_name.c_str());
}

void LspdModule::onLoad(zygisk::Api *api, JNIEnv *env) {
    this->api_ = api;
    this->env_ = env;

    // Create two singlton instances for classes Context and ConfigBridge
    instance_.reset(this);
    ConfigImpl::Init();
    LOGD("LSPosed-Irena Zygisk module loaded");
}

void LspdModule::preAppSpecialize(zygisk::AppSpecializeArgs *args) {
    // Reset state for this new process fork.
    should_inject_ = false;
    is_manager_app_ = false;

    // --- Manager App Special Handling ---
    // We identify our manager app by a special UID and
    // grant it internet permissions by adding it to the INET group.
    if (args->uid == kManagerUid) {
        lsplant::JUTFString nice_name_str(env_, args->nice_name);
        if (nice_name_str.get() == "org.lsposed.manager"sv) {
            LOGI("Manager app detected. Granting internet permissions.");
            is_manager_app_ = true;

            // Add GID_INET to the GID list.
            int original_gids_count = env_->GetArrayLength(args->gids);
            jintArray new_gids = env_->NewIntArray(original_gids_count + 1);
            if (env_->ExceptionCheck()) {
                LOGE("Failed to create new GID array for manager.");
                env_->ExceptionClear();  // Clear exception to prevent a crash.
                return;
            }

            jint *gids_array = env_->GetIntArrayElements(args->gids, nullptr);
            env_->SetIntArrayRegion(new_gids, 0, original_gids_count, gids_array);
            env_->ReleaseIntArrayElements(args->gids, gids_array, JNI_ABORT);

            jint inet_gid = GID_INET;
            env_->SetIntArrayRegion(new_gids, original_gids_count, 1, &inet_gid);

            args->nice_name = env_->NewStringUTF("com.android.shell");
            args->gids = new_gids;
        }
    }

    // --- Injection Decision Logic ---
    // Determine if the current process is a valid target for injection.
    lsplant::JUTFString nice_name_str(env_, args->nice_name);

    // An app without a data directory cannot be a target.
    if (!args->app_data_dir) {
        LOGD("Skipping injection for '{}': no app_data_dir.", nice_name_str.get());
        return;
    }

    // Child Zygotes are specialized zygotes for apps like WebView and are not targets.
    if (args->is_child_zygote && *args->is_child_zygote) {
        LOGD("Skipping injection for '{}': is a child zygote.", nice_name_str.get());
        return;
    }

    // Skip isolated processes, which are heavily sandboxed.
    const uid_t app_id = args->uid % PER_USER_RANGE;
    if ((app_id >= FIRST_ISOLATED_UID && app_id <= LAST_ISOLATED_UID) ||
        (app_id >= FIRST_APP_ZYGOTE_ISOLATED_UID && app_id <= LAST_APP_ZYGOTE_ISOLATED_UID) ||
        app_id == SHARED_RELRO_UID) {
        LOGV("Skipping injection for '{}': is an isolated process (UID: {}).", nice_name_str.get(),
             app_id);
        return;
    }

    // 在降权前向 root 伴生进程查询当前进程是否处于作用域内，非作用域应用直接跳过，
    // 避免在 postAppSpecialize 中触发任何 Binder 通信或 JNI 全局引用残留。
    if (!is_manager_app_ && !QueryCompanionScope(api_, args->uid, nice_name_str.get())) {
        LOGV("Skipping injection for '{}' (UID: {}): not in scope.", nice_name_str.get(),
             args->uid);
        return;
    }

    // If we passed all checks, mark this process for injection.
    should_inject_ = true;
    LOGV("Process '{}' (UID: {}) is marked for injection.", nice_name_str.get(), args->uid);
}

void LspdModule::postAppSpecialize(const zygisk::AppSpecializeArgs *args) {
    if (!should_inject_) {
        SetAllowUnload(true);  // Not a target, allow module to be unloaded.
        return;
    }

    if (is_manager_app_) {
        args->nice_name = env_->NewStringUTF("org.lsposed.manager");
    }

    // --- Framework Injection ---
    lsplant::JUTFString nice_name_str(env_, args->nice_name);
    LOGD("Attempting injection into '{}'.", nice_name_str.get());

    auto &ipc_bridge = IPCBridge::GetInstance();
    ipc_bridge.Initialize(env_);
    auto binder = ipc_bridge.RequestAppBinder(env_, args->nice_name);
    if (!binder) {
        LOGD("No IPC binder obtained for '{}'. Skipping injection.", nice_name_str.get());
        ipc_bridge.Release(env_);
        SetAllowUnload(true);
        return;
    }

    // Fetch resources from the manager service.
    auto [dex_fd, dex_size] = ipc_bridge.FetchFrameworkDex(env_, binder.get());
    if (dex_fd < 0) {
        LOGE("Failed to fetch framework DEX for '{}'.", nice_name_str.get());
        ipc_bridge.Release(env_);
        SetAllowUnload(true);
        return;
    }

    auto obfs_map = ipc_bridge.FetchObfuscationMap(env_, binder.get());
    ConfigBridge::GetInstance()->obfuscation_map(std::move(obfs_map));

    {
        PreloadedDex dex(dex_fd, dex_size);
        this->LoadDex(env_, std::move(dex));
    }
    close(dex_fd);  // The FD is duplicated by mmap, we can close it now.

    // Initialize ART hooks via the native library.
    ConfigureArtInlineHookInvalidation(
        !is_manager_app_ && ipc_bridge.ShouldInvalidateArtInlineHooks(env_, binder.get()));
    this->InitArtHooker(env_, init_info_);
    // Initialize JNI hooks via the native library.
    this->InitHooks(env_);
    // Find the Java entrypoint.
    this->SetupEntryClass(env_);

    // Hand off control to the Java side of the framework.
    const bool bootstrapped = this->FindAndCall(env_, "forkCommon",
                      "(ZLjava/lang/String;Ljava/lang/String;Landroid/os/IBinder;)V", JNI_FALSE,
                      args->nice_name, args->app_data_dir, binder.get());

    if (!bootstrapped) {
        ConfigureArtInlineHookInvalidation(false);
    } else if (!InvalidateArtInlineHooksIfEnabled()) {
        LOGW("ART inline hook compatibility mode was not fully applied to '{}'.",
             nice_name_str.get());
    }

    LOGV("Injected LSPosed framework into '{}'.", nice_name_str.get());
    SetAllowUnload(false);  // We are injected, PREVENT module unloading.
}

void LspdModule::preServerSpecialize(zygisk::ServerSpecializeArgs *args) {
    // The system server is always a target for injection.
    should_inject_ = true;
    LOGI("System server process detected. Marking for injection.");

    // Initialize our IPC bridge singleton.
    IPCBridge::GetInstance().Initialize(env_);
}

void LspdModule::postServerSpecialize(const zygisk::ServerSpecializeArgs *args) {
    if (!should_inject_) {
        SetAllowUnload(true);
        return;
    }

    LOGD("Attempting injection into system_server.");

    // --- Device-Specific Workaround ---
    // Some ZTE devices require argv[0] to be explicitly set to "system_server"
    // for certain services to function correctly after modification.
    if (__system_property_find("ro.vendor.product.ztename")) {
        LOGV("Applying ZTE-specific workaround: setting argv[0] to system_server.");
        auto process_class = lsplant::ScopedLocalRef(env_, env_->FindClass("android/os/Process"));
        if (process_class) {
            auto set_argv0_mid =
                env_->GetStaticMethodID(process_class.get(), "setArgV0", "(Ljava/lang/String;)V");
            auto name_str = lsplant::ScopedLocalRef(env_, env_->NewStringUTF("system_server"));
            if (set_argv0_mid && name_str) {
                env_->CallStaticVoidMethod(process_class.get(), set_argv0_mid, name_str.get());
            }
        }
        if (env_->ExceptionCheck()) {
            LOGW("Exception occurred during ZTE workaround.");
            env_->ExceptionClear();
        }
    }

    // --- Framework Injection for System Server ---
    auto &ipc_bridge = IPCBridge::GetInstance();
    auto system_binder = ipc_bridge.RequestSystemServerBinder(env_);
    if (!system_binder) {
        LOGE("Failed to get system server IPC binder. Aborting injection.");
        ipc_bridge.Release(env_);
        SetAllowUnload(true);  // Allow unload on failure.
        return;
    }

    auto manager_binder =
        ipc_bridge.RequestManagerBinderFromSystemServer(env_, system_binder.get());

    // Use either the direct manager binder if available,
    // otherwise proxy through the system binder.
    jobject effective_binder = manager_binder ? manager_binder.get() : system_binder.get();

    auto [dex_fd, dex_size] = ipc_bridge.FetchFrameworkDex(env_, effective_binder);
    if (dex_fd < 0) {
        LOGE("Failed to fetch framework DEX for system_server.");
        ipc_bridge.Release(env_);
        SetAllowUnload(true);
        return;
    }

    auto obfs_map = ipc_bridge.FetchObfuscationMap(env_, effective_binder);
    ConfigBridge::GetInstance()->obfuscation_map(std::move(obfs_map));

    {
        PreloadedDex dex(dex_fd, dex_size);
        this->LoadDex(env_, std::move(dex));
    }
    close(dex_fd);

    ipc_bridge.HookBridge(env_);

    // Never remove system_server's ART maintenance hooks.
    ConfigureArtInlineHookInvalidation(false);
    this->InitArtHooker(env_, init_info_);
    this->InitHooks(env_);
    this->SetupEntryClass(env_);

    auto system_name = lsplant::ScopedLocalRef(env_, env_->NewStringUTF("system"));
    this->FindAndCall(env_, "forkCommon",
                      "(ZLjava/lang/String;Ljava/lang/String;Landroid/os/IBinder;)V", JNI_TRUE,
                      system_name.get(), nullptr, manager_binder.get());

    LOGI("Injected LSPosed framework into system_server.");
    SetAllowUnload(false);  // We are injected, PREVENT module unloading.
}

void LspdModule::SetAllowUnload(bool unload) {
    if (api_ && unload) {
        LOGD("Allowing Zygisk to unload module library.");
        api_->setOption(zygisk::DLCLOSE_MODULE_LIBRARY);

        // Release the pointer from the unique_ptr's control. This prevents the
        // static unique_ptr's destructor from calling delete on our object, which
        // would cause a double-free when the Zygisk framework cleans up.
        if (instance_.release() != nullptr) {
            LOGD("Module context singleton released.");
        }
    } else {
        LOGD("Preventing Zygisk from unloading module library.");
    }
}

}  // namespace lspd::native::module

// =========================================================================================
// Zygisk Module Registration
// =========================================================================================
REGISTER_ZYGISK_MODULE(lspd::native::module::LspdModule);
REGISTER_ZYGISK_COMPANION(lspd::native::module::ScopeCompanionHandler);
