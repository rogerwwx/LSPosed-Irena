import android.os.Build;
import android.os.SELinux;
import android.system.Os;
import android.util.Log;

import org.lsposed.lspd.service.HyosRuntime;

import java.io.IOException;
import java.lang.reflect.Method;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.attribute.FileTime;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;

/** 用伪 APK 调用实际暂存方法；不模拟 ELF 加载或 Android 的权限执行。 */
public final class HyosStagingTest {
    private static final String PACKAGE = "test.module";
    private static final String ENTRY = "libentry.so";
    private static final String DEPENDENCY = "liblsplt.so";
    private static final String LABEL = "u:object_r:lsposed_file:s0";
    private static final Method STAGE;
    private static Path root;
    private static int passed, failed;

    static {
        try {
            STAGE = HyosRuntime.class.getDeclaredMethod("stageHyosNativeLibraries",
                    Path.class, String.class, String.class, Set.class);
            STAGE.setAccessible(true);
        } catch (ReflectiveOperationException e) {
            throw new ExceptionInInitializerError(e);
        }
    }

    @FunctionalInterface
    interface Check { void run(Path work) throws Exception; }

    public static void main(String[] args) throws Exception {
        root = Files.createDirectories(Path.of(args[0]));
        check("复制入口同 ABI 的所有依赖", HyosStagingTest::dependencies);
        check("同一 APK 的旧缓存迁移", HyosStagingTest::legacyCache);
        check("64位 Runtime 拒绝仅32位入口", HyosStagingTest::abiSelection);
        check("多个入口不混用 ABI", HyosStagingTest::noMixedAbis);
        check("APK 更新后删除旧库", HyosStagingTest::staleLibraries);
        check("缺少入口时不暂存依赖", HyosStagingTest::missingEntry);
        check("入口集合变化使缓存失效", HyosStagingTest::changedEntries);
        check("完整缓存可复用，缺少依赖时重建", HyosStagingTest::cacheIntegrity);
        check("拒绝危险包名", HyosStagingTest::unsafePackages);
        check("拒绝危险入口名", HyosStagingTest::unsafeEntries);
        check("拒绝 ZIP 越界依赖路径", HyosStagingTest::unsafeZipEntries);
        check("复制失败不留下成功标记", HyosStagingTest::copyFailure);
        check("库和目录的权限及标签", HyosStagingTest::permissions);
        check("chmod 失败不写成功标记，可重试", HyosStagingTest::modeFailure);
        check("SELinux 标签失败不写成功标记，可重试", HyosStagingTest::labelFailure);
        check("标记标签失败不发布成功标记", HyosStagingTest::markerFailure);
        check("依赖库不进入 native 入口索引", HyosStagingTest::entryIndex);
        System.out.println("暂存回归：通过 " + passed + "，失败 " + failed);
        if (failed != 0) throw new AssertionError("暂存回归未通过");
    }

    private static void check(String name, Check check) throws Exception {
        SELinux.labels.clear();
        Os.modes.clear();
        SELinux.failPath = SELinux.stopPath = Os.failPath = null;
        Log.lastError = null;
        Build.SUPPORTED_ABIS = new String[]{"arm64-v8a", "armeabi-v7a"};
        try {
            check.run(Files.createDirectories(root.resolve("case-" + (passed + failed))));
            passed++;
            System.out.println("通过：" + name);
        } catch (Throwable e) {
            failed++;
            System.out.println("失败：" + name + "：" + e);
        }
    }

    private static Path apk(Path work, Map<String, String> entries) throws IOException {
        Path apk = work.resolve("module.apk");
        try (var zip = new ZipOutputStream(Files.newOutputStream(apk), StandardCharsets.UTF_8)) {
            for (var entry : entries.entrySet()) {
                zip.putNextEntry(new ZipEntry(entry.getKey()));
                zip.write(entry.getValue().getBytes(StandardCharsets.UTF_8));
                zip.closeEntry();
            }
        }
        return apk;
    }

    private static Map<String, String> libraries() {
        return Map.of("lib/arm64-v8a/" + ENTRY, "入口64",
                "lib/arm64-v8a/" + DEPENDENCY, "依赖64",
                "lib/arm64-v8a/libextra.so", "额外依赖64",
                "lib/armeabi-v7a/" + ENTRY, "入口32",
                "lib/armeabi-v7a/" + DEPENDENCY, "依赖32",
                "assets/not-a-library.so", "资源",
                "lib/arm64-v8a/notice.txt", "说明");
    }

    private static Path dir(Path work) { return work.resolve("misc/libhyos/" + PACKAGE); }

    private static String stage(Path work, Path apk, String pkg, Set<String> entries) throws Exception {
        return (String) STAGE.invoke(null, work.resolve("misc"), pkg, apk.toString(), entries);
    }

    private static String stage(Path work, Path apk) throws Exception {
        return stage(work, apk, PACKAGE, Set.of(ENTRY));
    }

    private static String text(Path path) throws IOException {
        return Files.readString(path, StandardCharsets.UTF_8);
    }

    private static Set<String> names(Path dir) throws IOException {
        try (var files = Files.list(dir)) {
            return files.map(p -> p.getFileName().toString()).collect(java.util.stream.Collectors.toSet());
        }
    }

    private static void require(boolean value, String message) {
        if (!value) throw new AssertionError(message);
    }

    private static void dependencies(Path work) throws Exception {
        require(stage(work, apk(work, libraries())) != null, "应暂存成功");
        require(text(dir(work).resolve(DEPENDENCY)).equals("依赖64"), "缺少同 ABI 依赖");
        require(names(dir(work)).equals(Set.of(ENTRY, DEPENDENCY, "libextra.so", ".source")),
                "只应复制选定 ABI 平级 .so 及标记");
    }

    private static void legacyCache(Path work) throws Exception {
        Path apk = apk(work, libraries());
        Files.createDirectories(dir(work));
        String legacy = apk + "@" + apk.toFile().lastModified();
        Files.writeString(dir(work).resolve(ENTRY), "旧入口", StandardCharsets.UTF_8);
        Files.writeString(dir(work).resolve("libobsolete.so"), "旧依赖", StandardCharsets.UTF_8);
        Files.writeString(dir(work).resolve(".source"), legacy, StandardCharsets.UTF_8);
        require(stage(work, apk) != null, "旧缓存应重建");
        require(text(dir(work).resolve(DEPENDENCY)).equals("依赖64"), "旧缓存迁移未补齐依赖");
        require(!text(dir(work).resolve(".source")).trim().equals(legacy), "应升级标记格式");
        require(!Files.exists(dir(work).resolve("libobsolete.so")), "旧库未清理");
    }

    private static void abiSelection(Path work) throws Exception {
        Path apk = apk(work, Map.of("lib/arm64-v8a/" + DEPENDENCY, "不含入口",
                "lib/armeabi-v7a/" + ENTRY, "入口32", "lib/armeabi-v7a/" + DEPENDENCY, "依赖32"));
        require(stage(work, apk) == null, "64位 Runtime 不能回退加载32位入口");
        require(!Files.exists(dir(work).resolve(".source")), "不支持的 ABI 不能写成功标记");
        require(!Files.exists(dir(work).resolve(ENTRY)), "不能提供32位入口给64位进程");
    }

    private static void noMixedAbis(Path work) throws Exception {
        Path apk = apk(work, Map.of("lib/arm64-v8a/" + ENTRY, "入口64",
                "lib/arm64-v8a/" + DEPENDENCY, "依赖64",
                "lib/armeabi-v7a/libsecond.so", "另一个入口32",
                "lib/armeabi-v7a/lib32only.so", "仅32"));
        require(stage(work, apk, PACKAGE, Set.of(ENTRY, "libsecond.so")) != null, "可用入口应保留");
        require(!Files.exists(dir(work).resolve("libsecond.so")), "不能为另一个入口混入不同 ABI");
        require(!Files.exists(dir(work).resolve("lib32only.so")), "不能混入不同 ABI 依赖");
        require(text(dir(work).resolve(DEPENDENCY)).equals("依赖64"), "缺少64位依赖");
    }

    private static void staleLibraries(Path work) throws Exception {
        Path apk = apk(work, libraries());
        require(stage(work, apk) != null, "初次暂存失败");
        long modified = apk.toFile().lastModified();
        Files.writeString(dir(work).resolve("libstale.so"), "旧库", StandardCharsets.UTF_8);
        Files.createDirectories(dir(work).resolve("old/nested"));
        Files.writeString(dir(work).resolve("old/nested/libstale.so"), "旧嵌套库", StandardCharsets.UTF_8);
        apk(work, Map.of("lib/arm64-v8a/" + ENTRY, "新入口"));
        Files.setLastModifiedTime(apk, FileTime.fromMillis(modified + 5000));
        require(stage(work, apk) != null, "更新应成功");
        require(names(dir(work)).equals(Set.of(ENTRY, ".source")), "旧库或旧子目录残留");
        require(text(dir(work).resolve(ENTRY)).equals("新入口"), "入口没有更新");
    }

    private static void missingEntry(Path work) throws Exception {
        Path apk = apk(work, Map.of("lib/arm64-v8a/" + DEPENDENCY, "无入口"));
        require(stage(work, apk) == null, "只有依赖不能算作入口");
        require(!Files.exists(dir(work).resolve(".source")), "缺入口不能留下成功标记");
        require(!Files.exists(dir(work).resolve(DEPENDENCY)), "缺入口无需复制依赖");
    }

    private static void changedEntries(Path work) throws Exception {
        Path apk = apk(work, Map.of("lib/arm64-v8a/" + ENTRY, "入口64",
                "lib/armeabi-v7a/libsecond.so", "另一个入口32"));
        require(stage(work, apk) != null, "初次暂存失败");
        require(stage(work, apk, PACKAGE, Set.of("libsecond.so")) == null, "新入口不能使64位 Runtime 回退到32位");
        require(!Files.exists(dir(work).resolve(".source")), "不能复用没有有效入口的旧缓存");
        require(stage(work, apk, PACKAGE, Set.of("libmissing.so")) == null, "无可用入口不能复用缓存");
        require(!Files.exists(dir(work).resolve(".source")), "无入口后旧成功标记应清除");
    }

    private static void cacheIntegrity(Path work) throws Exception {
        Path apk = apk(work, libraries());
        require(stage(work, apk) != null, "初次暂存失败");
        Path entry = dir(work).resolve(ENTRY);
        FileTime sentinel = FileTime.fromMillis(1000000000000L);
        Files.setLastModifiedTime(entry, sentinel);
        require(stage(work, apk) != null, "缓存复用失败");
        require(Files.getLastModifiedTime(entry).equals(sentinel), "完整缓存不应重复解压");
        Files.delete(dir(work).resolve(DEPENDENCY));
        require(stage(work, apk) != null, "不完整缓存应重建");
        require(text(dir(work).resolve(DEPENDENCY)).equals("依赖64"), "丢失的依赖未恢复");
    }

    private static void unsafePackages(Path work) throws Exception {
        Path apk = apk(work, libraries());
        for (String pkg : new String[]{"../escaped", ".", "..", "bad/name", "bad\\name", "bad\tname"}) {
            require(stage(work, apk, pkg, Set.of(ENTRY)) == null, "应拒绝包名 " + pkg);
        }
        require(!Files.exists(work.resolve("misc/escaped")), "包名越界写出");
    }

    private static void unsafeEntries(Path work) throws Exception {
        for (String name : new String[]{"../escape.so", "nested/escape.so", "bad\\escape.so", "/escape.so", "C:escape.so", "bad\nname.so"}) {
            Path apk = apk(work, Map.of("lib/arm64-v8a/" + name, "危险入口"));
            require(stage(work, apk, PACKAGE, Set.of(name)) == null, "应拒绝入口 " + name);
        }
        require(!Files.exists(work.resolve("misc/libhyos/escape.so")), "入口越界写出");
    }

    private static void unsafeZipEntries(Path work) throws Exception {
        for (String name : new String[]{"../escaped.so", "bad\\escaped.so", "/escaped.so", "bad\tname.so"}) {
            Path apk = apk(work, Map.of("lib/arm64-v8a/" + ENTRY, "入口",
                    "lib/arm64-v8a/" + name, "危险依赖"));
            require(stage(work, apk) == null, "应拒绝 ZIP 路径 " + name);
            require(!Files.exists(dir(work).resolve(".source")), "危险 ZIP 不能写成功标记");
        }
        require(!Files.exists(work.resolve("misc/libhyos/escaped.so")), "ZIP 越界写出");
    }

    private static void copyFailure(Path work) throws Exception {
        Path apk = apk(work, Map.of("lib/arm64-v8a/" + ENTRY, "损坏的压缩入口".repeat(100)));
        byte[] bytes = Files.readAllBytes(apk);
        int nameLength = (bytes[26] & 255) | ((bytes[27] & 255) << 8);
        int extraLength = (bytes[28] & 255) | ((bytes[29] & 255) << 8);
        // 只损坏 DEFLATE 数据，保留中央目录可读，让错误发生在实际复制中。
        java.util.Arrays.fill(bytes, 30 + nameLength + extraLength, 34 + nameLength + extraLength, (byte) 0xff);
        Files.write(apk, bytes);
        require(stage(work, apk) == null, "压缩数据损坏应使复制失败");
        require(!Files.exists(dir(work).resolve(".source")), "失败不能写成功标记");
        apk(work, libraries());
        require(stage(work, apk) != null, "复制失败后应可重试");
    }

    private static void permissions(Path work) throws Exception {
        require(stage(work, apk(work, libraries())) != null, "暂存失败");
        for (Path directory : List.of(work.resolve("misc/libhyos"), dir(work))) {
            require(Integer.valueOf(0711).equals(Os.modes.get(directory.toString())), "目录权限应为0711");
            require(LABEL.equals(SELinux.labels.get(directory.toString())), "缺少目录标签");
        }
        for (String name : List.of(ENTRY, DEPENDENCY, "libextra.so")) {
            String path = dir(work).resolve(name).toString();
            require(Integer.valueOf(0644).equals(Os.modes.get(path)), "库权限应为0644");
            require(LABEL.equals(SELinux.labels.get(path)), "缺少库标签");
        }
        require(LABEL.equals(SELinux.labels.get(dir(work).resolve(".source").toString()))
                || LABEL.equals(SELinux.labels.get(dir(work).resolve(".source.tmp").toString())),
                "标记应在最终发布前具备标签");
    }

    private static void modeFailure(Path work) throws Exception {
        Path apk = apk(work, libraries());
        Os.failPath = dir(work).resolve(ENTRY).toString();
        require(stage(work, apk) == null, "chmod失败应报告暂存失败");
        require(!Files.exists(dir(work).resolve(".source")), "chmod失败不能写成功标记");
        Os.failPath = null;
        require(stage(work, apk) != null, "修复权限后应可重试");
    }

    private static void labelFailure(Path work) throws Exception {
        Path apk = apk(work, libraries());
        SELinux.failPath = dir(work).resolve(ENTRY).toString();
        require(stage(work, apk) == null, "标签失败应报告暂存失败");
        require(!Files.exists(dir(work).resolve(".source")), "标签失败不能写成功标记");
        SELinux.failPath = null;
        require(stage(work, apk) != null, "恢复标签后应可重试");
    }

    private static void markerFailure(Path work) throws Exception {
        Path apk = apk(work, libraries());
        SELinux.failPath = dir(work).resolve(".source.tmp").toString();
        require(stage(work, apk) == null, "标记标签失败应报告暂存失败");
        require(!Files.exists(dir(work).resolve(".source")), "不能发布未标记完成的缓存");
    }

    private static void entryIndex(Path work) throws Exception {
        Path apk = apk(work, libraries());
        Path misc = work.resolve("misc");
        // 索引写完、访问固定设备指针文件之前，在 Android 标签调用边界终止。
        SELinux.stopPath = misc.resolve("hyos").toString();
        HyosRuntime.publishHyosRuntimeIndex(misc,
                Map.of("com.miui.home", List.of(new HyosRuntime.ModuleRef(PACKAGE,
                        apk.toString(), List.of(ENTRY)))));
        require(Log.lastError == SELinux.STOP, "应在测试边界终止，禁止访问设备固定路径");
        require(Files.exists(dir(work).resolve(DEPENDENCY)), "索引发布前应复制依赖");
        List<String> lines = Files.readAllLines(misc.resolve("hyos/com.miui.home"), StandardCharsets.UTF_8);
        require(lines.size() == 2 && lines.get(1).contains("\t" + ENTRY + "\t"), "索引应仅包含声明入口");
        require(!lines.get(1).contains(DEPENDENCY), "依赖不能作为 native_init 入口");
    }
}
