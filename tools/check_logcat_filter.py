"""无需 Android SDK，编译实际 ProcessBuffer 并验证日志分流。"""
from pathlib import Path
import re
import shutil
import subprocess
import tempfile

ROOT = Path(__file__).resolve().parents[1]
source = (ROOT / "daemon/src/main/jni/logcat.cpp").read_text(encoding="utf-8")
method = re.search(r"void Logcat::ProcessBuffer\(.*?(?=\nvoid Logcat::EnsureLogWatchDog)",
                   source, re.S)
if method is None:
    raise SystemExit("未找到生产 ProcessBuffer")
compiler = shutil.which("g++")
if compiler is None:
    raise SystemExit("请在有 g++ 的 Linux/WSL 环境中运行")

harness = r'''
#include <cassert>
#include <cstdio>
#include <string>
#include <string_view>
using namespace std::string_view_literals;
enum class log_id { LOG_ID_MAIN, LOG_ID_CRASH };
struct AndroidLogEntry {
    int pid;
    const char *tag;
    size_t tagLen;
    const char *message;
    size_t messageLen;
};
struct log_msg {
    AndroidLogEntry entry;
    log_id buffer;
    log_id id() { return buffer; }
};
int android_log_processLogBuffer(AndroidLogEntry *in, AndroidLogEntry *out) {
    *out = *in;
    return 0;
}
struct LogFile {
    std::string text;
    LogFile *get() { return this; }
};
class Logcat {
public:
    void ProcessBuffer(log_msg *buf);
    static size_t PrintLogLine(const AndroidLogEntry &entry, LogFile *out) {
        out->text.append(entry.message, entry.messageLen);
        return entry.messageLen;
    }
    void RefreshFd(bool) {}
    bool verbose_ = true;
    int my_pid_ = 100;
    size_t modules_print_count_ = 0, verbose_print_count_ = 0;
    LogFile modules_file_, verbose_file_;
};
'''
harness += method.group()
harness += r'''
void check(const char *tag, bool verbose, bool expected, bool module = false,
           int pid = 200, log_id buffer = log_id::LOG_ID_MAIN) {
    Logcat logger;
    logger.verbose_ = verbose;
    const std::string payload = "runtime module loaded";
    log_msg msg{{pid, tag, std::char_traits<char>::length(tag) + 1,
                 payload.data(), payload.size()}, buffer};
    logger.ProcessBuffer(&msg);
    assert(logger.verbose_file_.text == (expected ? payload : ""));
    assert(logger.modules_file_.text == (module ? payload : ""));
}
int main() {
    check("IrenaNative", true, true);
    check("Irena", true, true);
    check("IrenaNative", false, false);
    check("UnrelatedApp", true, false);
    check("LSPosedContext", true, true, true);
    check("LSPosedContext", false, false, true);
    check("VectorNative", true, true);
    check("zygisk-core64", true, true);
    check("daemon", true, true, false, 100);
    check("crash", true, true, false, 200, log_id::LOG_ID_CRASH);
    puts("日志分流回归通过：Irena 子进程日志、开关、旧标签及非框架日志");
}
'''
with tempfile.TemporaryDirectory(prefix="lspd-logcat-check-") as directory:
    work = Path(directory)
    test_source = work / "filter.cpp"
    test_source.write_text(harness, encoding="utf-8")
    executable = work / "filter_test"
    subprocess.run([compiler, "-std=c++20", "-Wall", "-Wextra", str(test_source),
                    "-o", str(executable)], check=True)
    subprocess.run([str(executable)], check=True, timeout=10)
