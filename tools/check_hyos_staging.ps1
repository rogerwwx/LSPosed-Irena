#requires -Version 7.0
[CmdletBinding()]
param(
    [string]$Source = (Join-Path $PSScriptRoot '../daemon/src/main/java/org/lsposed/lspd/service/HyosRuntime.java')
)

if ($PSVersionTable.PSEdition -ne 'Core' -or $PSVersionTable.PSVersion.Major -ne 7) {
    throw '请使用 PowerShell 7 运行。'
}
$ErrorActionPreference = 'Stop'
$javac = (Get-Command javac -CommandType Application -ErrorAction Stop).Source
$java = Join-Path (Split-Path -Parent $javac) 'java.exe'
$utf8 = [Text.UTF8Encoding]::new($false, $true)
$tempBase = [IO.Path]::GetFullPath([IO.Path]::GetTempPath()).TrimEnd([IO.Path]::DirectorySeparatorChar)
$work = Join-Path $tempBase ('lspd-hyos-staging-' + [Guid]::NewGuid().ToString('N'))
$sourceRoot = Join-Path $work 'src'
$classRoot = Join-Path $work 'classes'

# 编译实际生产类；Android 调用只记录权限、标签或模拟失败，不访问设备。
$stubs = @{
    'android/os/Build.java' = @'
package android.os;
public class Build {
    public static String[] SUPPORTED_ABIS = {"arm64-v8a", "armeabi-v7a"};
}
'@
    'android/os/SystemProperties.java' = @'
package android.os;
public class SystemProperties {
    public static boolean getBoolean(String key, boolean fallback) { return true; }
    public static String get(String key, String fallback) { return "1"; }
}
'@
    'android/os/SELinux.java' = @'
package android.os;
import java.util.*;
public class SELinux {
    public static final Map<String, String> labels = new HashMap<>();
    public static String failPath, stopPath;
    public static final RuntimeException STOP = new RuntimeException("索引已写出，停止平台调用");
    public static boolean setFileContext(String path, String context) {
        if (path.equals(stopPath)) throw STOP;
        if (path.equals(failPath)) return false;
        labels.put(path, context);
        return true;
    }
}
'@
    'android/system/ErrnoException.java' = @'
package android.system;
public class ErrnoException extends Exception {
    public ErrnoException(String function, int errno) { super(function + ": " + errno); }
}
'@
    'android/system/Os.java' = @'
package android.system;
import java.util.*;
public class Os {
    public static final Map<String, Integer> modes = new HashMap<>();
    public static String failPath;
    public static int geteuid() { return 0; }
    public static void seteuid(int euid) throws ErrnoException {}
    public static void chmod(String path, int mode) throws ErrnoException {
        if (path.equals(failPath)) throw new ErrnoException("chmod", 13);
        modes.put(path, mode);
    }
}
'@
    'android/util/Log.java' = @'
package android.util;
public class Log {
    public static Throwable lastError;
    public static int d(String tag, String message, Throwable t) { return 0; }
    public static int w(String tag, String message) { return 0; }
    public static int w(String tag, String message, Throwable t) { return 0; }
    public static int e(String tag, String message, Throwable t) { lastError = t; return 0; }
}
'@
    'android/net/LocalSocketAddress.java' = @'
package android.net;
public class LocalSocketAddress {
    public enum Namespace { FILESYSTEM }
    public LocalSocketAddress(String name, Namespace namespace) {}
}
'@
    'android/net/LocalSocket.java' = @'
package android.net;
import java.io.*;
public class LocalSocket implements AutoCloseable {
    public InputStream getInputStream() throws IOException { return InputStream.nullInputStream(); }
    public void setSoTimeout(int timeout) throws IOException {}
    public void connect(LocalSocketAddress address) throws IOException {}
    public void close() throws IOException {}
}
'@
    'org/lsposed/lspd/ILSPManagerService.java' = @'
package org.lsposed.lspd;
public class ILSPManagerService {
    public static final int HYOS_RUNTIME_ACTIVE = 1, HYOS_RUNTIME_NOT_PRESENT = 0,
        HYOS_RUNTIME_UNAVAILABLE = -1;
}
'@
    'org/lsposed/lspd/service/ServiceManager.java' = @'
package org.lsposed.lspd.service;
public class ServiceManager {
    public static final String TAG = "测试";
    public static java.io.File toGlobalNamespace(String path) { return new java.io.File(path); }
}
'@
}

try {
    [IO.Directory]::CreateDirectory($sourceRoot) | Out-Null
    [IO.Directory]::CreateDirectory($classRoot) | Out-Null
    foreach ($entry in $stubs.GetEnumerator()) {
        $target = Join-Path $sourceRoot $entry.Key
        [IO.Directory]::CreateDirectory([IO.Path]::GetDirectoryName($target)) | Out-Null
        [IO.File]::WriteAllText($target, $entry.Value, $utf8)
    }
    $production = Join-Path $sourceRoot 'org/lsposed/lspd/service/HyosRuntime.java'
    [IO.File]::WriteAllText($production, (Get-Content -LiteralPath $Source -Raw -Encoding utf8), $utf8)
    $testSource = Join-Path $PSScriptRoot 'hyos/HyosStagingTest.java'
    $sources = @(Get-ChildItem -LiteralPath $sourceRoot -Recurse -Filter '*.java' | ForEach-Object FullName)
    & $javac -encoding UTF-8 --release 21 -d $classRoot @sources $testSource
    if ($LASTEXITCODE -ne 0) { throw '暂存回归测试编译失败。' }
    & $java '-Dfile.encoding=UTF-8' -cp $classRoot HyosStagingTest (Join-Path $work 'fixtures')
    if ($LASTEXITCODE -ne 0) { throw '暂存回归测试失败。' }
} finally {
    # 只删除本脚本创建的临时目录，拒绝越界或被替换的目录。
    $resolvedWork = [IO.Path]::GetFullPath($work)
    if ((Test-Path -LiteralPath $resolvedWork) -and
        $resolvedWork.StartsWith($tempBase + [IO.Path]::DirectorySeparatorChar, [StringComparison]::OrdinalIgnoreCase) -and
        ([IO.Path]::GetFileName($resolvedWork) -match '^lspd-hyos-staging-[0-9a-f]{32}$') -and
        -not ((Get-Item -LiteralPath $resolvedWork).Attributes -band [IO.FileAttributes]::ReparsePoint)) {
        Remove-Item -LiteralPath $resolvedWork -Recurse -Force
    }
}
