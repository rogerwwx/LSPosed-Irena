/*
 * This file is part of LSPosed.
 *
 * LSPosed is free software: you can redistribute it and/or modify
 * it under the terms of the GNU General Public License as published by
 * the Free Software Foundation, either version 3 of the License, or
 * (at your option) any later version.
 *
 * LSPosed is distributed in the hope that it will be useful,
 * but WITHOUT ANY WARRANTY; without even the implied warranty of
 * MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE.  See the
 * GNU General Public License for more details.
 *
 * You should have received a copy of the GNU General Public License
 * along with LSPosed.  If not, see <https://www.gnu.org/licenses/>.
 *
 * Copyright (C) 2021 - 2022 LSPosed Contributors
 */

package org.lsposed.lspd.service;

import static org.lsposed.lspd.service.ServiceManager.TAG;
import static org.lsposed.lspd.service.ServiceManager.toGlobalNamespace;

import android.content.res.AssetManager;
import android.content.res.Resources;
import android.os.Binder;
import android.os.ParcelFileDescriptor;
import android.os.Process;
import android.os.RemoteException;
import android.os.SELinux;
import android.os.SharedMemory;
import android.system.ErrnoException;
import android.system.Os;
import android.system.OsConstants;
import android.util.Log;

import androidx.annotation.Nullable;

import org.lsposed.daemon.BuildConfig;
import org.lsposed.lspd.models.PreLoadedApk;
import org.lsposed.lspd.util.InstallerVerifier;
import org.lsposed.lspd.util.Utils;

import java.io.BufferedReader;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.OutputStream;
import java.lang.reflect.Method;
import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.nio.channels.Channels;
import java.nio.channels.FileChannel;
import java.nio.channels.FileLock;
import java.nio.file.FileVisitResult;
import java.nio.file.Files;
import java.nio.file.LinkOption;
import java.nio.file.OpenOption;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.nio.file.SimpleFileVisitor;
import java.nio.file.StandardCopyOption;
import java.nio.file.StandardOpenOption;
import java.nio.file.attribute.BasicFileAttributes;
import java.nio.file.attribute.PosixFilePermissions;
import java.time.Instant;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Properties;
import java.util.zip.Deflater;
import java.util.zip.ZipEntry;
import java.util.zip.ZipFile;
import java.util.zip.ZipOutputStream;

import hidden.HiddenApiBridge;

public class ConfigFileManager {
    static final Path basePath = Paths.get("/data/adb/lspd");
    static final Path modulePath = basePath.resolve("modules");
    static final Path daemonApkPath = Paths.get(System.getProperty("java.class.path", null));
    static final Path managerApkPath = daemonApkPath.getParent().resolve("manager.apk");
    static final File magiskDbPath = new File("/data/adb/magisk.db");
    private static final Path lockPath = basePath.resolve("lock");
    private static final Path configDirPath = basePath.resolve("config");
    static final File dbPath = configDirPath.resolve("modules_config.db").toFile();
    private static final Path activeScopePath = configDirPath.resolve("active_scope");
    private static final Path activeScopeTmpPath = configDirPath.resolve("active_scope.tmp");
    private static final Path bootIdPath = Paths.get("/proc/sys/kernel/random/boot_id");
    private static final Object activeScopeLock = new Object();
    private static volatile String cachedBootId = null;
    private static final Path logDirPath = basePath.resolve("log");
    private static final Path oldLogDirPath = basePath.resolve("log.old");
    private static final DateTimeFormatter formatter =
            DateTimeFormatter.ISO_LOCAL_DATE_TIME.withZone(Utils.getZoneId());
    @SuppressWarnings("FieldCanBeLocal")
    private static FileLocker locker = null;
    private static Resources res = null;
    private static ParcelFileDescriptor fd = null;
    private static SharedMemory preloadDex = null;

    static {
        try {
            Files.createDirectories(basePath);
            SELinux.setFileContext(basePath.toString(), "u:object_r:system_file:s0");
            Files.createDirectories(configDirPath);
            // The special release never creates the log directory; without this guard the
            // daemon would still materialize /data/adb/lspd/log on every boot.
            if (!BuildConfig.SPECIAL_BUILD) createLogDirPath();
            Path path = modulePath;
            if (Files.isDirectory(path)) {
                Files.walkFileTree(path, new SimpleFileVisitor<>() {
                    public FileVisitResult preVisitDirectory(Path dir, BasicFileAttributes attrs) {
                        Path relative = path.relativize(dir);
                        if (relative.getNameCount() >= 2) {
                            SELinux.setFileContext(dir.toString(), "u:object_r:app_data_file:s0");
                        }
                        return FileVisitResult.CONTINUE;
                    }

                    public FileVisitResult visitFile(Path file, BasicFileAttributes attrs){
                        Path relative = path.relativize(file);
                        if (relative.getNameCount() >= 2) {
                            SELinux.setFileContext(file.toString(), "u:object_r:app_data_file:s0");
                        }
                        return FileVisitResult.CONTINUE;
                    }
                });
            }
        } catch (IOException e) {
            Log.e(TAG, Log.getStackTraceString(e));
        }
    }

    public static void transfer(InputStream in, OutputStream out) throws IOException {
        int size = 8192;
        var buffer = new byte[size];
        int read;
        while ((read = in.read(buffer, 0, size)) >= 0) {
            out.write(buffer, 0, read);
        }
    }

    private static void createLogDirPath() throws IOException {
        if (!Files.isDirectory(logDirPath, LinkOption.NOFOLLOW_LINKS)) {
            Files.deleteIfExists(logDirPath);
        }
        Files.createDirectories(logDirPath);
    }

    public static Resources getResources() {
        loadRes();
        return res;
    }

    private static void loadRes() {
        if (res != null) return;
        try {
            var am = AssetManager.class.newInstance();
            //noinspection JavaReflectionMemberAccess DiscouragedPrivateApi
            Method addAssetPath = AssetManager.class.getDeclaredMethod("addAssetPath", String.class);
            addAssetPath.setAccessible(true);
            //noinspection ConstantConditions
            if ((int) addAssetPath.invoke(am, daemonApkPath.toString()) > 0) {
                //noinspection deprecation
                res = new Resources(am, null, null);
            }
        } catch (Throwable e) {
            Log.e(TAG, Log.getStackTraceString(e));
        }
    }

    static void reloadConfiguration() {
        loadRes();
        try {
            var conf = ActivityManagerService.getConfiguration();
            if (conf != null)
                //noinspection deprecation
                res.updateConfiguration(conf, res.getDisplayMetrics());
        } catch (Throwable e) {
            Log.e(TAG, "reload configuration", e);
        }
    }

    static ParcelFileDescriptor getManagerApk() throws IOException {
        if (fd != null) return fd.dup();
        InstallerVerifier.verifyInstallerSignature(managerApkPath.toString());

        SELinux.setFileContext(managerApkPath.toString(), "u:object_r:system_file:s0");
        fd = ParcelFileDescriptor.open(managerApkPath.toFile(), ParcelFileDescriptor.MODE_READ_ONLY);
        return fd.dup();
    }

    static void deleteFolderIfExists(Path target) throws IOException {
        if (Files.notExists(target)) return;
        Files.walkFileTree(target, new SimpleFileVisitor<>() {
            @Override
            public FileVisitResult visitFile(Path file, BasicFileAttributes attrs)
                    throws IOException {
                Files.delete(file);
                return FileVisitResult.CONTINUE;
            }

            @Override
            public FileVisitResult postVisitDirectory(Path dir, IOException e)
                    throws IOException {
                if (e == null) {
                    Files.delete(dir);
                    return FileVisitResult.CONTINUE;
                } else {
                    throw e;
                }
            }
        });
    }

    public static boolean chattr0(Path path) {
        try {
            var dir = Os.open(path.toString(), OsConstants.O_RDONLY, 0);
            HiddenApiBridge.Os_ioctlInt(dir, Process.is64Bit() ? 0x40086602 : 0x40046602, 0);
            Os.close(dir);
            return true;
        } catch (Throwable e) {
            Log.d(TAG, "chattr 0", e);
            return false;
        }
    }

    static void moveLogDir() {
        try {
            if (Files.exists(logDirPath)) {
                if (chattr0(logDirPath)) {
                    deleteFolderIfExists(oldLogDirPath);
                    Files.move(logDirPath, oldLogDirPath);
                }
            }
            Files.createDirectories(logDirPath);
        } catch (IOException e) {
            Log.e(TAG, Log.getStackTraceString(e));
        }
    }

    private static String getNewLogFileName(String prefix) {
        return prefix + "_" + formatter.format(Instant.now()) + ".log";
    }

    static File getNewVerboseLogPath() throws IOException {
        createLogDirPath();
        return logDirPath.resolve(getNewLogFileName("verbose")).toFile();
    }

    static File getNewModulesLogPath() throws IOException {
        createLogDirPath();
        return logDirPath.resolve(getNewLogFileName("modules")).toFile();
    }

    static File getPropsPath() throws IOException {
        createLogDirPath();
        return logDirPath.resolve("props.txt").toFile();
    }

    static File getKmsgPath() throws IOException {
        createLogDirPath();
        return logDirPath.resolve("kmsg.log").toFile();
    }

    static void getLogs(ParcelFileDescriptor zipFd) throws IllegalStateException {
        try (zipFd; var os = new ZipOutputStream(new FileOutputStream(zipFd.getFileDescriptor()))) {
            var comment = String.format(Locale.ROOT, "LSPosed %s %s (%d)",
                    BuildConfig.BUILD_TYPE, BuildConfig.VERSION_NAME, BuildConfig.VERSION_CODE);
            os.setComment(comment);
            os.setLevel(Deflater.BEST_COMPRESSION);
            zipAddDir(os, logDirPath);
            zipAddDir(os, oldLogDirPath);
            zipAddDir(os, Paths.get("/data/tombstones"));
            zipAddDir(os, Paths.get("/data/anr"));
            var data = Paths.get("/data/data");
            var app1 = data.resolve(BuildConfig.MANAGER_INJECTED_PKG_NAME + "/cache/crash");
            var app2 = data.resolve(BuildConfig.DEFAULT_MANAGER_PACKAGE_NAME + "/cache/crash");
            zipAddDir(os, app1);
            zipAddDir(os, app2);
            zipAddProcOutput(os, "full.log", "logcat", "-b", "all", "-d");
            zipAddProcOutput(os, "dmesg.log", "dmesg");
            var magiskDataDir = Paths.get("/data/adb");
            try (var l = Files.list(magiskDataDir.resolve("modules"))) {
                l.forEach(p -> {
                    zipAddFile(os, p, magiskDataDir);
                    zipAddFile(os, p.resolve("module.prop"), magiskDataDir);
                    zipAddFile(os, p.resolve("remove"), magiskDataDir);
                    zipAddFile(os, p.resolve("disable"), magiskDataDir);
                    zipAddFile(os, p.resolve("update"), magiskDataDir);
                    zipAddFile(os, p.resolve("sepolicy.rule"), magiskDataDir);
                });
            }
            var proc = Paths.get("/proc");
            for (var pid : new String[]{"self", String.valueOf(Binder.getCallingPid())}) {
                var pidPath = proc.resolve(pid);
                zipAddFile(os, pidPath.resolve("maps"), proc);
                zipAddFile(os, pidPath.resolve("mountinfo"), proc);
                zipAddFile(os, pidPath.resolve("status"), proc);
            }
            zipAddFile(os, dbPath.toPath(), configDirPath);
            ConfigManager.getInstance().exportScopes(os);
        } catch (Throwable e) {
            Log.w(TAG, "get log", e);
            throw new IllegalStateException(e);
        }
    }

    private static void zipAddProcOutput(ZipOutputStream os, String name, String... command) {
        try (var is = new ProcessBuilder(command).start().getInputStream()) {
            os.putNextEntry(new ZipEntry(name));
            transfer(is, os);
            os.closeEntry();
        } catch (IOException e) {
            Log.w(TAG, name, e);
        }
    }

    private static void zipAddFile(ZipOutputStream os, Path path, Path base) {
        var name = base.relativize(path).toString();
        if (Files.isDirectory(path)) {
            try {
                os.putNextEntry(new ZipEntry(name + "/"));
                os.closeEntry();
            } catch (IOException e) {
                Log.w(TAG, name, e);
            }
        } else if (Files.exists(path)) {
            try (var is = new FileInputStream(path.toFile())) {
                os.putNextEntry(new ZipEntry(name));
                transfer(is, os);
                os.closeEntry();
            } catch (IOException e) {
                Log.w(TAG, name, e);
            }
        }
    }

    private static void zipAddDir(ZipOutputStream os, Path path) throws IOException {
        if (!Files.isDirectory(path)) return;
        Files.walkFileTree(path, new SimpleFileVisitor<>() {
            public FileVisitResult visitFile(Path file, BasicFileAttributes attrs) {
                if (Files.isRegularFile(file)) {
                    var name = path.getParent().relativize(file).toString();
                    try (var is = new FileInputStream(file.toFile())) {
                        os.putNextEntry(new ZipEntry(name));
                        transfer(is, os);
                        os.closeEntry();
                    } catch (IOException e) {
                        Log.w(TAG, name, e);
                    }
                }
                return FileVisitResult.CONTINUE;
            }
        });
    }

    private static void closeQuietly(SharedMemory memory) {
        if (memory == null) return;
        try {
            memory.close();
        } catch (Throwable ignored) {
        }
    }

    private static SharedMemory readDex(InputStream in, boolean obfuscate) throws IOException, ErrnoException {
        var memory = SharedMemory.create(null, in.available());
        ByteBuffer mapped = null;
        try {
            mapped = memory.mapReadWrite();
            Channels.newChannel(in).read(mapped);
            SharedMemory.unmap(mapped);
            mapped = null;
            if (obfuscate) {
                var newMemory = ObfuscationManager.obfuscateDex(memory);
                if (memory != newMemory) {
                    memory.close();
                    memory = newMemory;
                }
            }
        } catch (IOException | ErrnoException | RuntimeException | OutOfMemoryError e) {
            // Nothing has handed this dex out yet; dropping it must not leak the ashmem mapping.
            if (mapped != null) SharedMemory.unmap(mapped);
            closeQuietly(memory);
            throw e;
        }
        memory.setProtect(OsConstants.PROT_READ);
        return memory;
    }

    private static void readDexes(ZipFile apkFile, List<SharedMemory> preLoadedDexes,
                                  boolean obfuscate) {
        int secondary = 2;
        for (var dexFile = apkFile.getEntry("classes.dex"); dexFile != null;
             dexFile = apkFile.getEntry("classes" + secondary + ".dex"), secondary++) {
            try (var is = apkFile.getInputStream(dexFile)) {
                preLoadedDexes.add(readDex(is, obfuscate));
            } catch (IOException | ErrnoException e) {
                Log.w(TAG, "Can not load " + dexFile + " in " + apkFile, e);
            }
        }
    }

    private static void readName(ZipFile apkFile, String initName, List<String> names) {
        var initEntry = apkFile.getEntry(initName);
        if (initEntry == null) return;
        try (var in = apkFile.getInputStream(initEntry)) {
            var reader = new BufferedReader(new InputStreamReader(in));
            String name;
            while ((name = reader.readLine()) != null) {
                name = name.trim();
                if (name.isEmpty() || name.startsWith("#")) continue;
                names.add(name);
            }
        } catch (IOException | OutOfMemoryError e) {
            Log.e(TAG, "Can not open " + initEntry, e);
        }
    }

    private static Properties readModuleProperties(ZipFile apkFile) {
        var propEntry = apkFile.getEntry("META-INF/xposed/module.prop");
        if (propEntry == null) return null;
        var properties = new Properties();
        try (var in = apkFile.getInputStream(propEntry)) {
            properties.load(in);
            return properties;
        } catch (IOException e) {
            Log.e(TAG, "Can not open " + propEntry, e);
            return null;
        }
    }

    private static int readApiVersion(Properties properties, String key) {
        var value = properties.getProperty(key);
        if (value == null || value.trim().isEmpty()) {
            return 0;
        }
        value = value.trim();
        int result = 0;
        int length = value.length();
        int offset = 0;
        for (; offset < length; offset++) {
            char c = value.charAt(offset);
            if ('0' <= c && c <= '9') {
                result = result * 10 + (c - '0');
            } else {
                break;
            }
        }
        if (offset == 0) {
            return 0;
        }
        return result;
    }

    /** How an APK's xposed integration should be treated. */
    enum ModuleFlavor {
        /** Not a loadable module - including modules whose declared API is too new. */
        NONE,
        /** A loadable libxposed module. */
        MODERN,
        /** A loadable legacy xposed_init module. */
        LEGACY,
    }

    /**
     * Decides an APK's {@link ModuleFlavor} in a single pass over its entries. A module declaring
     * a min API newer than the framework cannot load; one targeting the modern API needs
     * {@code META-INF/xposed/java_init.list}; everything else falls back to {@code assets/xposed_init}.
     */
    static ModuleFlavor readModuleFlavor(ZipFile apkFile) {
        var properties = readModuleProperties(apkFile);
        if (properties == null) {
            return apkFile.getEntry("assets/xposed_init") != null ? ModuleFlavor.LEGACY : ModuleFlavor.NONE;
        }
        int minApiVersion = readApiVersion(properties, "minApiVersion");
        int targetApiVersion = readApiVersion(properties, "targetApiVersion");
        if (minApiVersion > LSPModuleService.XPOSED_API_VERSION) return ModuleFlavor.NONE;
        // Modern (libxposed) modules are selected by targetApiVersion >= 101, independently of
        // the framework's current API, so modules built against 101 keep loading on 102.
        if (targetApiVersion >= 101) {
            return apkFile.getEntry("META-INF/xposed/java_init.list") != null
                    ? ModuleFlavor.MODERN : ModuleFlavor.NONE;
        }
        return apkFile.getEntry("assets/xposed_init") != null ? ModuleFlavor.LEGACY : ModuleFlavor.NONE;
    }

    private static boolean isExceptionPassthrough(Properties properties) {
        if (properties == null) {
            return false;
        }
        return "passthrough".equals(properties.getProperty("exceptionMode", "").trim());
    }

    @Nullable
    static PreLoadedApk loadModule(String path, boolean obfuscate) {
        if (path == null) return null;
        var file = new PreLoadedApk();
        var preLoadedDexes = new ArrayList<SharedMemory>();
        var moduleClassNames = new ArrayList<String>(1);
        var moduleLibraryNames = new ArrayList<String>(1);
        try (var apkFile = new ZipFile(toGlobalNamespace(path))) {
            readDexes(apkFile, preLoadedDexes, obfuscate);
            var properties = readModuleProperties(apkFile);
            if (properties != null && readApiVersion(properties, "minApiVersion") > LSPModuleService.XPOSED_API_VERSION) {
                return null;
            }
            var targetApiVersion = properties == null ? 0 : readApiVersion(properties, "targetApiVersion");
            // Modern (libxposed) modules are selected by targetApiVersion >= 101, independently of
            // the framework's current API, so modules built against 101 keep loading on 102.
            if (targetApiVersion >= 101) {
                file.legacy = false;
                file.targetApiVersion = targetApiVersion;
                file.autoHotReload = properties != null && "true".equalsIgnoreCase(properties.getProperty("autoHotReload", "").trim());
                readName(apkFile, "META-INF/xposed/java_init.list", moduleClassNames);
                readName(apkFile, "META-INF/xposed/native_init.list", moduleLibraryNames);
                file.exceptionPassthrough = isExceptionPassthrough(properties);
            } else {
                file.legacy = true;
                readName(apkFile, "assets/xposed_init", moduleClassNames);
                readName(apkFile, "assets/native_init", moduleLibraryNames);
            }
        } catch (IOException e) {
            Log.e(TAG, "Can not open " + path, e);
            return null;
        }
        if (preLoadedDexes.isEmpty()) return null;
        if (moduleClassNames.isEmpty()) return null;

        if (obfuscate) {
            var signatures = ObfuscationManager.getSignatures();
            for (int i = 0; i < moduleClassNames.size(); i++) {
                var s = moduleClassNames.get(i);
                for (var entry : signatures.entrySet()) {
                    if (s.startsWith(entry.getKey())) {
                        moduleClassNames.set(i, s.replace(entry.getKey(), entry.getValue()));
                    }
                }
            }
        }

        file.preLoadedDexes = preLoadedDexes;
        file.moduleClassNames = moduleClassNames;
        file.moduleLibraryNames = moduleLibraryNames;
        return file;
    }

    static boolean tryLock() {
        var openOptions = new HashSet<OpenOption>();
        openOptions.add(StandardOpenOption.CREATE);
        openOptions.add(StandardOpenOption.WRITE);
        var p = PosixFilePermissions.fromString("rw-------");
        var permissions = PosixFilePermissions.asFileAttribute(p);

        try {
            var lockChannel = FileChannel.open(lockPath, openOptions, permissions);
            locker = new FileLocker(lockChannel);
            return locker.isValid();
        } catch (Throwable e) {
            return false;
        }
    }

    synchronized static SharedMemory getPreloadDex(boolean obfuscate) {
        if (preloadDex == null) {
            try (var is = new FileInputStream("framework/lspd.dex")) {
                preloadDex = readDex(is, obfuscate);
            } catch (Throwable e) {
                Log.e(TAG, "preload dex", e);
            }
        }
        return preloadDex;
    }

    static void ensureModuleFilePath(String path) throws RemoteException {
        if (path == null || path.indexOf(File.separatorChar) >= 0 || ".".equals(path) || "..".equals(path)) {
            throw new RemoteException("Invalid path: " + path);
        }
    }

    static Path resolveModuleDir(String packageName, String dir, int userId, int uid) throws IOException {
        var path = modulePath.resolve(String.valueOf(userId)).resolve(packageName).resolve(dir).normalize();
        if (uid != -1) {
            if (path.toFile().mkdirs()) {
                try {
                    SELinux.setFileContext(path.toString(), "u:object_r:app_data_file:s0");
                    Os.chown(path.toString(), uid, uid);
                    Os.chmod(path.toString(), 493);
                } catch (ErrnoException e) {
                    throw new IOException(e);
                }
            }
        }
        return path;
    }

    private static String getBootId() {
        String id = cachedBootId;
        if (id != null) return id;
        try {
            id = Files.readString(bootIdPath, StandardCharsets.UTF_8).trim();
            if (!id.isEmpty()) {
                cachedBootId = id;
                return id;
            }
        } catch (IOException e) {
            Log.w(TAG, "Failed to read boot_id", e);
        }
        return null;
    }

    /**
     * 原子写出当前生效的作用域快照，供 Zygisk root 伴生进程在应用降权前快速预过滤，
     * 避免非作用域应用在 postAppSpecialize 阶段触发 Binder 通信。
     */
    static void writeActiveScope(int managerUid, Collection<ConfigManager.ProcessScope> scopes) {
        String bootId = getBootId();
        if (bootId == null) return;
        StringBuilder sb = new StringBuilder();
        sb.append("lspd-scope 1\n");
        sb.append("boot_id=").append(bootId).append('\n');
        sb.append("manager_uid=").append(managerUid).append('\n');
        for (var scope : scopes) {
            if (scope == null || scope.processName == null || scope.processName.isEmpty()) continue;
            if (scope.processName.indexOf('\n') >= 0 || scope.processName.indexOf('\r') >= 0) continue;
            sb.append(scope.uid).append('\t').append(scope.processName).append('\n');
        }
        synchronized (activeScopeLock) {
            int prevEuid = Os.geteuid();
            boolean elevated = false;
            try {
                if (prevEuid != 0) {
                    Os.seteuid(0);
                    elevated = true;
                }
                Files.createDirectories(configDirPath);
                Files.writeString(activeScopeTmpPath, sb.toString(), StandardCharsets.UTF_8,
                        StandardOpenOption.CREATE, StandardOpenOption.TRUNCATE_EXISTING);
                Os.chmod(activeScopeTmpPath.toString(), 0600);
                Files.move(activeScopeTmpPath, activeScopePath,
                        StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING);
            } catch (Throwable t) {
                Log.w(TAG, "Failed to publish active scope snapshot", t);
                try {
                    Files.deleteIfExists(activeScopeTmpPath);
                } catch (IOException ignored) {
                }
            } finally {
                if (elevated) {
                    try {
                        Os.seteuid(prevEuid);
                    } catch (ErrnoException ignored) {
                    }
                }
            }
        }
    }

    /** 缓存失效时移除快照，使伴生进程自动放行并回退到 BridgeService 判断。 */
    static void clearActiveScope() {
        synchronized (activeScopeLock) {
            int prevEuid = Os.geteuid();
            boolean elevated = false;
            try {
                if (prevEuid != 0) {
                    Os.seteuid(0);
                    elevated = true;
                }
                Files.deleteIfExists(activeScopePath);
            } catch (Throwable t) {
                Log.w(TAG, "Failed to clear active scope snapshot", t);
            } finally {
                if (elevated) {
                    try {
                        Os.seteuid(prevEuid);
                    } catch (ErrnoException ignored) {
                    }
                }
            }
        }
    }

    private static class FileLocker {
        private final FileChannel lockChannel;
        private final FileLock locker;

        FileLocker(FileChannel lockChannel) throws IOException {
            this.lockChannel = lockChannel;
            this.locker = lockChannel.tryLock();
        }

        boolean isValid() {
            return this.locker != null && this.locker.isValid();
        }

        @Override
        protected void finalize() throws Throwable {
            this.locker.release();
            this.lockChannel.close();
        }
    }
}
