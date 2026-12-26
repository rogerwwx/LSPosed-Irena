package org.lsposed.lspd.service;

import static org.lsposed.lspd.ILSPManagerService.HYOS_RUNTIME_ACTIVE;
import static org.lsposed.lspd.ILSPManagerService.HYOS_RUNTIME_NOT_PRESENT;
import static org.lsposed.lspd.ILSPManagerService.HYOS_RUNTIME_UNAVAILABLE;
import static org.lsposed.lspd.service.ServiceManager.TAG;
import static org.lsposed.lspd.service.ServiceManager.toGlobalNamespace;

import android.net.LocalSocket;
import android.net.LocalSocketAddress;
import android.os.Build;
import android.os.SELinux;
import android.os.SystemProperties;
import android.system.ErrnoException;
import android.system.Os;
import android.util.Log;

import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.FileVisitResult;
import java.nio.file.Files;
import java.nio.file.LinkOption;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.nio.file.SimpleFileVisitor;
import java.nio.file.StandardCopyOption;
import java.nio.file.StandardOpenOption;
import java.nio.file.attribute.BasicFileAttributes;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;
import java.util.concurrent.atomic.AtomicLong;
import java.util.zip.ZipEntry;
import java.util.zip.ZipFile;

/**
 * Publishes the module state a process spawned by the HyperOS Rust Runtime's spawner
 * (<code>/system_ext/bin/hyos_spawner</code>) reads to find the native libraries in its scope.
 *
 * Such a process has no JVM, no JNIEnv and no binder of its own, so the binder-based module list
 * every ART process fetches is unavailable there. A file is the only channel there is: the reader
 * lives in the Zygisk Next module (<code>zygisk/src/main/jni/src/hyos_runtime.cpp</code>), which is
 * the only consumer of everything this class writes, and the two sets of constants have to agree or
 * the feature quietly does nothing.
 *
 * Nothing here does anything on a device without that runtime, and nothing happens for a module
 * that declares no native libraries — there is no <code>native_init</code> to call and so nothing
 * to load.
 */
public class HyosRuntime {

    /**
     * The properties the HyperOS Rust Runtime advertises itself with.
     *
     * Read rather than looking for <code>/system_ext/bin/hyos_spawner</code>: the runtime can be
     * switched off on a device that still ships that binary, and an index nothing will ever read is
     * work done for nothing. These are the same two properties LSPosed 2.2.0 reads for the same
     * decision, in its daemon's <code>ILSPManagerService</code> transaction 67.
     */
    private static final String HYOS_ACTIVE_PROPERTY = "rust.runtime_active";
    private static final String HYOS_VERSION_PROPERTY = "rust.runtime_version";

    // Must match kMonitorPath in zygisk/src/main/jni/src/hyos_runtime.cpp.
    private static final String HYOS_MONITOR_PATH = "/data/adb/lspd/hyos_monitor";
    private static final int HYOS_MONITOR_TIMEOUT_MS = 1000;

    /**
     * The pointer file the Zygisk Next companion reads to find the real directory, because there is
     * nothing to list. Stored under /data/adb/lspd (inside /data/adb with mode 0700 root:root) and
     * mode 0600, so no application process can stat or read it.
     */
    private static final String HYOS_POINTER_PATH = "/data/adb/lspd/hyos_pointer";
    private static final String LEGACY_HYOS_POINTER_PATH = "/data/misc/lspd.hyos";

    /** The index directory inside the daemon's random directory, and its marker file. */
    private static final String HYOS_INDEX_DIR = "hyos";
    private static final String HYOS_INDEX_MARKER = ".version";
    private static final String HYOS_INDEX_MAGIC = "lspd-hyos 1";

    /**
     * A stamp that moves on every publish, so a reader that already holds a table can tell whether
     * it is still current with one round trip and no payload. Never zero, which the reader treats
     * as "nothing published yet"; written after the index files, so a table fetched for a given
     * stamp is never older than that stamp says.
     */
    private static final String HYOS_INDEX_GENERATION = ".generation";
    private static final AtomicLong HYOS_GENERATION = new AtomicLong(System.currentTimeMillis());

    /**
     * The subdirectory of the misc root holding copies of module libraries that a HyperOS process
     * cannot map out of the module's APK: it cannot be told a search path the way an injected ART
     * process is, so it is handed absolute paths in the index and needs the libraries to exist at
     * those paths. The APK itself would do — /data/app is readable and mappable by any app domain —
     * but the entry has to be STORED inside the zip for the loader to open it, and a module that
     * compressed its libraries would silently lose its native part. A copy has neither problem.
     */
    private static final String HYOS_LIBRARY_DIR = "libhyos";

    /** One module a scope names, reduced to what publishing an index needs. */
    public static final class ModuleRef {
        public final String packageName;
        public final String apkPath;
        public final List<String> libraryNames;

        public ModuleRef(String packageName, String apkPath, List<String> libraryNames) {
            this.packageName = packageName;
            this.apkPath = apkPath;
            this.libraryNames = libraryNames;
        }
    }

    /** One native library the index names for one process. */
    private static final class LibraryRef {
        final String modulePackage;
        final String libraryName;
        final String libraryPath;

        LibraryRef(String modulePackage, String libraryName, String libraryPath) {
            this.modulePackage = modulePackage;
            this.libraryName = libraryName;
            this.libraryPath = libraryPath;
        }
    }

    /** Whether this device runs applications on the HyperOS Rust Runtime at all. */
    public static boolean hasHyosRuntime() {
        return SystemProperties.getBoolean(HYOS_ACTIVE_PROPERTY, false)
                && !SystemProperties.get(HYOS_VERSION_PROPERTY, "").isEmpty();
    }

    /**
     * Reads the companion's live registration report. Only the binary byte 1 is success;
     * a missing/refused socket, EOF, timeout or any other byte means injection is unavailable.
     * The manager asks once per process and reuses the answer, so the value it shows is the
     * state at manager start; a companion restart mid-session becomes visible only after the
     * manager is reopened. The answer itself stays uncached here so other callers (and any
     * future re-check) still read the live socket.
     */
    public static int getRuntimeStatus() {
        if (!hasHyosRuntime()) return HYOS_RUNTIME_NOT_PRESENT;

        try (var socket = new LocalSocket()) {
            // LocalSocket creates its descriptor lazily; setSoTimeout alone does not create it.
            var input = socket.getInputStream();
            // LocalSocket sets both SO_RCVTIMEO and SO_SNDTIMEO. Set them before connecting
            // so a full listener backlog is bounded as well as a silent monitor's read.
            socket.setSoTimeout(HYOS_MONITOR_TIMEOUT_MS);
            socket.connect(new LocalSocketAddress(HYOS_MONITOR_PATH,
                    LocalSocketAddress.Namespace.FILESYSTEM));
            return input.read() == 1
                    ? HYOS_RUNTIME_ACTIVE : HYOS_RUNTIME_UNAVAILABLE;
        } catch (IOException e) {
            Log.d(TAG, "HyperOS Runtime injection monitor unavailable", e);
            return HYOS_RUNTIME_UNAVAILABLE;
        }
    }

    /**
     * Stages every module native library the scopes name and publishes the per-process index.
     *
     * Each module is extracted once rather than once per process it is scoped to: extraction is the
     * expensive half of this, and every reader gets the same file names from the same copy. The
     * index is keyed by process name only — the reader carries no uid, so a multi-user device with
     * the same process name in several users serves whichever scope was written last — and a
     * process with no entry is in nobody's scope.
     */
    public static void publishHyosRuntimeIndex(Path miscPath, Map<String, List<ModuleRef>> scopes) {
        if (!hasHyosRuntime() || miscPath == null) return;

        try {
            // A module that ships nothing this ABI can load stages nothing — an ordinary answer,
            // and one worth remembering so the next scope does not ask again.
            Map<String, String> staged = new HashMap<>();
            for (List<ModuleRef> modules : scopes.values()) {
                for (ModuleRef module : modules) {
                    if (module.libraryNames == null || module.libraryNames.isEmpty()) continue;
                    if (staged.containsKey(module.packageName)) continue;
                    String dir = stageHyosNativeLibraries(miscPath, module.packageName,
                            module.apkPath, new HashSet<>(module.libraryNames));
                    if (dir != null) staged.put(module.packageName, dir);
                }
            }

            Map<String, List<LibraryRef>> index = new HashMap<>();
            scopes.forEach((processName, modules) -> {
                List<LibraryRef> libraries = new ArrayList<>();
                for (ModuleRef module : modules) {
                    String dir = staged.get(module.packageName);
                    if (dir == null) continue;
                    for (String name : module.libraryNames) {
                        Path path = Paths.get(dir, name);
                        if (Files.isReadable(path)) {
                            libraries.add(new LibraryRef(module.packageName, name, path.toString()));
                        } else {
                            // The module named a library its APK does not carry for this ABI. It
                            // still loads everywhere else; only this half has nothing to load.
                            Log.w(TAG, "Module " + module.packageName + " declares " + name
                                    + ", which is not in " + dir);
                        }
                    }
                }
                if (!libraries.isEmpty()) index.put(processName, libraries);
            });

            pruneHyosNativeLibraries(miscPath, staged.keySet());
            publishHyosIndex(miscPath, index);
        } catch (Throwable t) {
            Log.e(TAG, "Failed to publish the HyperOS Runtime index", t);
        }
    }

    /** 暂存 Runtime ABI 的入口和同目录依赖；失败或没有兼容入口时返回 null。 */
    private static String stageHyosNativeLibraries(Path miscPath, String packageName,
                                                   String apkPath, Set<String> libraryNames) {
        if (apkPath == null || !isSafeHyosName(packageName)
                || libraryNames == null || libraryNames.isEmpty()
                || libraryNames.stream().anyMatch(name -> !isSafeHyosName(name)
                || !name.endsWith(".so"))) return null;
        Path libRoot = miscPath.resolve(HYOS_LIBRARY_DIR);
        Path dir = libRoot.resolve(packageName);
        Path marker = dir.resolve(".source");
        if (Files.isSymbolicLink(libRoot) || Files.isSymbolicLink(dir)) return null;
        try {
            File apk = toGlobalNamespace(apkPath);
            try (ZipFile apkFile = new ZipFile(apk)) {
                // 当前 zn_modules 只向 arm64 spawner 注入，不能回退到设备支持的32位 ABI。
                if (Build.SUPPORTED_ABIS.length == 0
                        || !"arm64-v8a".equals(Build.SUPPORTED_ABIS[0])) {
                    throw new IOException("Unsupported HyperOS Runtime ABI");
                }
                String abi = Build.SUPPORTED_ABIS[0];
                String prefix = "lib/" + abi + "/";
                boolean hasEntry = libraryNames.stream().anyMatch(name -> {
                    ZipEntry entry = apkFile.getEntry(prefix + name);
                    return entry != null && !entry.isDirectory();
                });
                if (!hasEntry) throw new IOException("No native entry for " + abi);

                Map<String, ZipEntry> libraries = new HashMap<>();
                var entries = apkFile.entries();
                while (entries.hasMoreElements()) {
                    ZipEntry entry = entries.nextElement();
                    if (!entry.getName().startsWith(prefix) || entry.isDirectory()
                            || !entry.getName().endsWith(".so")) continue;
                    String name = entry.getName().substring(prefix.length());
                    if (!isSafeHyosName(name)) {
                        throw new IOException("Unsafe native library path: " + entry.getName());
                    }
                    if (libraries.put(name, entry) != null) {
                        throw new IOException("Duplicate native library: " + name);
                    }
                }

                // 版本升级使只复制入口的旧缓存失效；ABI 和入口集合也属于缓存条件。
                String sourceMarker = "lspd-hyos-libs 2\n" + apkPath + "@" + apk.lastModified()
                        + "@" + apk.length() + "\n" + abi + "\n"
                        + String.join(",", new TreeSet<>(libraryNames)) + "\n";
                boolean cached = Files.isRegularFile(marker, LinkOption.NOFOLLOW_LINKS)
                        && sourceMarker.equals(Files.readString(marker, StandardCharsets.UTF_8))
                        && libraries.keySet().stream().allMatch(name ->
                        Files.isRegularFile(dir.resolve(name), LinkOption.NOFOLLOW_LINKS));
                if (cached) {
                    try (var files = Files.list(dir)) {
                        cached = files.count() == libraries.size() + 1L;
                    }
                }
                if (!cached) {
                    Files.deleteIfExists(marker);
                    deleteFolder(dir);
                    Files.createDirectories(dir);
                    // 同 ABI 的平级 .so 一起复制，供入口通过 $ORIGIN 解析依赖。
                    for (var library : libraries.entrySet()) {
                        try (var in = apkFile.getInputStream(library.getValue())) {
                            Files.copy(in, dir.resolve(library.getKey()));
                        }
                    }
                }
                setHyosFileAccess(libRoot, 0711);
                setHyosFileAccess(dir, 0711);
                for (String name : libraries.keySet()) {
                    setHyosFileAccess(dir.resolve(name), 0644);
                }
                if (cached) {
                    setHyosFileAccess(marker, 0600);
                } else {
                    // 复制、权限及标签全部成功后才发布完成标记。
                    Path temporaryMarker = dir.resolve(".source.tmp");
                    Files.writeString(temporaryMarker, sourceMarker, StandardCharsets.UTF_8,
                            StandardOpenOption.CREATE_NEW);
                    setHyosFileAccess(temporaryMarker, 0600);
                    Files.move(temporaryMarker, marker, StandardCopyOption.ATOMIC_MOVE);
                }
            }
            return dir.toString();
        } catch (IOException e) {
            try {
                Files.deleteIfExists(marker);
            } catch (IOException cleanupError) {
                e.addSuppressed(cleanupError);
            }
            Log.w(TAG, "Failed to stage native libraries of " + packageName, e);
            return null;
        }
    }

    private static boolean isSafeHyosName(String name) {
        return name != null && name.matches("[A-Za-z0-9_][A-Za-z0-9_.+-]*");
    }

    /** 暂存不能把权限或标签失败当成成功，否则缓存会永久复用不可加载的文件。 */
    private static void setHyosFileAccess(Path path, int mode) throws IOException {
        try {
            Os.chmod(path.toString(), mode);
        } catch (ErrnoException e) {
            throw new IOException("Failed to chmod " + path, e);
        }
        if (!SELinux.setFileContext(path.toString(), "u:object_r:system_file:s0")) {
            throw new IOException("Failed to label " + path);
        }
    }

    /** Drops HyperOS-staged libraries of modules that are in no scope any more. */
    private static void pruneHyosNativeLibraries(Path miscPath, Set<String> keep) {
        try {
            Path libRoot = miscPath.resolve(HYOS_LIBRARY_DIR);
            if (!Files.isDirectory(libRoot, LinkOption.NOFOLLOW_LINKS)) return;
            try (var stream = Files.list(libRoot)) {
                stream.filter(p -> !keep.contains(p.getFileName().toString()))
                        .forEach(HyosRuntime::deleteFolderIfExists);
            }
        } catch (IOException e) {
            Log.w(TAG, "Failed to prune staged HyperOS native libraries", e);
        }
    }

    private static void deleteFolderIfExists(Path path) {
        try {
            deleteFolder(path);
        } catch (IOException e) {
            Log.w(TAG, "Failed to delete " + path, e);
        }
    }

    /** 删除失败必须传给暂存调用方；遍历不跟随符号链接，避免清理越出暂存目录。 */
    private static void deleteFolder(Path path) throws IOException {
        if (!Files.exists(path, LinkOption.NOFOLLOW_LINKS)) return;
        Files.walkFileTree(path, new SimpleFileVisitor<>() {
            @Override
            public FileVisitResult visitFile(Path file, BasicFileAttributes attrs) throws IOException {
                Files.delete(file);
                return FileVisitResult.CONTINUE;
            }

            @Override
            public FileVisitResult postVisitDirectory(Path dir, IOException error) throws IOException {
                if (error != null) throw error;
                Files.delete(dir);
                return FileVisitResult.CONTINUE;
            }
        });
    }

    /**
     * Publishes the index a process spawned by the HyperOS Rust Runtime reads to find the modules
     * in its scope.
     *
     * The whole file lives inside the daemon's random directory and is readable by path to anything
     * that knows the path, which is deliberate: the reader is a process with no binder and no JVM,
     * so a file is the only channel there is. What keeps the list private is that the path is not
     * discoverable — see {@link #HYOS_POINTER_PATH} for the half of that which the companion reads.
     */
    private static void publishHyosIndex(Path miscPath, Map<String, List<LibraryRef>> index)
            throws IOException {
        Path dir = miscPath.resolve(HYOS_INDEX_DIR);
        Files.createDirectories(dir);

        Set<String> written = new HashSet<>();
        index.forEach((processName, libraries) -> {
            // A process name is a manifest string that becomes a file name here. Android's own
            // validation is not something to lean on for a write performed as root, so anything
            // that is not a plain name is refused rather than resolved.
            if (processName.isEmpty() || processName.contains("/")
                    || processName.equals(".") || processName.equals("..")) {
                Log.w(TAG, "Refusing to publish an index under the name '" + processName + "'");
                return;
            }
            try {
                StringBuilder text = new StringBuilder();
                text.append(HYOS_INDEX_MAGIC).append('\n');
                for (LibraryRef library : libraries) {
                    text.append(library.modulePackage).append('\t')
                            .append(library.libraryName).append('\t')
                            .append(library.libraryPath).append('\n');
                }
                Path target = dir.resolve(processName);
                Files.writeString(target, text.toString(), StandardCharsets.UTF_8,
                        StandardOpenOption.CREATE, StandardOpenOption.TRUNCATE_EXISTING);
                chmod(target.toString(), 0644);
                written.add(processName);
            } catch (IOException e) {
                Log.w(TAG, "Failed to write the index of " + processName, e);
            }
        });

        Path marker = dir.resolve(HYOS_INDEX_MARKER);
        Files.writeString(marker, HYOS_INDEX_MAGIC + "\n", StandardCharsets.UTF_8,
                StandardOpenOption.CREATE, StandardOpenOption.TRUNCATE_EXISTING);
        chmod(marker.toString(), 0644);

        Path generation = dir.resolve(HYOS_INDEX_GENERATION);
        Files.writeString(generation, Long.toString(HYOS_GENERATION.incrementAndGet()),
                StandardCharsets.UTF_8,
                StandardOpenOption.CREATE, StandardOpenOption.TRUNCATE_EXISTING);
        chmod(generation.toString(), 0644);

        try (var stream = Files.list(dir)) {
            stream.filter(p -> {
                String name = p.getFileName().toString();
                return !name.equals(HYOS_INDEX_MARKER)
                        && !name.equals(HYOS_INDEX_GENERATION)
                        && !written.contains(name);
            }).forEach(HyosRuntime::deleteFolderIfExists);
        }

        // The daemon runs with a zero umask, so every mode here is set rather than inherited. The
        // directory is searchable but not listable, the way the rest of the staged tree is, and the
        // system_file label lets application domains traverse, read, and dlopen without custom policy.
        chmod(dir.toString(), 0711);
        setSelinuxContextRecursive(dir, "u:object_r:system_file:s0");

        writePointerFile(miscPath);
    }

    private static void writePointerFile(Path miscPath) throws IOException {
        Path pointer = Path.of(HYOS_POINTER_PATH);
        Path tmpPointer = pointer.resolveSibling(pointer.getFileName() + ".tmp");
        int prevEuid = Os.geteuid();
        boolean elevated = false;
        try {
            if (prevEuid != 0) {
                Os.seteuid(0);
                elevated = true;
            }
            if (pointer.getParent() != null) {
                Files.createDirectories(pointer.getParent());
            }
            Files.writeString(tmpPointer, "misc=" + miscPath + "\n", StandardCharsets.UTF_8,
                    StandardOpenOption.CREATE, StandardOpenOption.TRUNCATE_EXISTING);
            chmod(tmpPointer.toString(), 0600);
            Files.move(tmpPointer, pointer,
                    StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING);
            Files.deleteIfExists(Path.of(LEGACY_HYOS_POINTER_PATH));
        } catch (ErrnoException e) {
            throw new IOException("Failed to elevate euid for " + pointer, e);
        } finally {
            try {
                Files.deleteIfExists(tmpPointer);
            } catch (IOException ignored) {
            }
            if (elevated) {
                try {
                    Os.seteuid(prevEuid);
                } catch (ErrnoException ignored) {
                }
            }
        }
    }

    private static void setSelinuxContextRecursive(Path dir, String context) {
        try {
            Files.walkFileTree(dir, new SimpleFileVisitor<>() {
                @Override
                public FileVisitResult preVisitDirectory(Path d, BasicFileAttributes attrs) {
                    SELinux.setFileContext(d.toString(), context);
                    return FileVisitResult.CONTINUE;
                }

                @Override
                public FileVisitResult visitFile(Path file, BasicFileAttributes attrs) {
                    SELinux.setFileContext(file.toString(), context);
                    return FileVisitResult.CONTINUE;
                }
            });
        } catch (IOException e) {
            Log.w(TAG, "Failed to label " + dir, e);
        }
    }

    private static void chmod(String path, int mode) {
        try {
            Os.chmod(path, mode);
        } catch (Throwable t) {
            Log.w(TAG, "Failed to chmod " + path, t);
        }
    }
}
