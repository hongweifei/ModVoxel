package dev.modvoxel.android.audio;

import android.system.Os;
import android.system.OsConstants;

import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;

/**
 * 对 {@code ModVoxel-Audio*} 线程消耗的总 CPU 时间进行尽力而为的 procfs 诊断。仅由基准日志记录使用；当 procfs 或线程不可用时，返回 {@code -1}。
 */
final class AndroidAudioThreadCpu {

    private AndroidAudioThreadCpu() {
    }

    static long nanoTime() {
        File taskDir = new File("/proc/self/task");
        File[] tasks = taskDir.listFiles();
        if (tasks == null || tasks.length == 0) {
            return -1L;
        }
        long hz;
        try {
            hz = Os.sysconf(OsConstants._SC_CLK_TCK);
        } catch (RuntimeException failure) {
            hz = 100L;
        }
        if (hz <= 0L) {
            hz = 100L;
        }
        long totalTicks = 0L;
        boolean found = false;
        for (File task : tasks) {
            try {
                String comm = new String(Files.readAllBytes(new File(task, "comm").toPath()),
                        StandardCharsets.UTF_8).trim();
                if (!comm.startsWith("ModVoxel-Audio")) {
                    continue;
                }
                String stat = new String(Files.readAllBytes(new File(task, "stat").toPath()),
                        StandardCharsets.UTF_8).trim();
                int close = stat.lastIndexOf(')');
                if (close < 0 || close + 2 >= stat.length()) {
                    continue;
                }
                String[] fields = stat.substring(close + 2).trim().split("\\s+");
                // 通信字段后：fields[0]=状态（字段 3）、fields[11]=utime、fields[12]=stime。
                if (fields.length <= 12) {
                    continue;
                }
                long utime = Long.parseLong(fields[11]);
                long stime = Long.parseLong(fields[12]);
                totalTicks += utime + stime;
                found = true;
            } catch (IOException | NumberFormatException ignored) {
                // 枚举/proc 时，线程可能会消失；跳过它。
            }
        }
        if (!found) {
            return -1L;
        }
        return totalTicks * 1_000_000_000L / hz;
    }
}
