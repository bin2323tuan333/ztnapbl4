package org.example.launcher;

import java.util.List;
import java.util.Locale;

/** Mở ứng dụng phía người dùng (trình duyệt, ssh, mysql) trỏ vào cổng local của tunnel. */
public interface AppLauncher {
    void launch(int localPort) throws Exception;

    static AppLauncher forType(String type) {
        if (type == null) return null;
        return switch (type) {
            case "web" -> new WebLauncher();
            case "ssh" -> new SshLauncher();
            case "mysql" -> new MysqlLauncher();
            default -> null;
        };
    }

    static String os() {
        return System.getProperty("os.name", "").toLowerCase(Locale.ROOT);
    }

    /** Mở một cửa sổ terminal mới chạy lệnh đã cho (Windows, macOS, Linux). */
    static void openTerminal(List<String> command) throws Exception {
        String os = os();
        String joined = String.join(" ", command);
        ProcessBuilder pb;
        if (os.contains("win")) {
            pb = new ProcessBuilder("cmd.exe", "/c", "start", "\"ZTNA\"", "cmd.exe", "/k", joined);
        } else if (os.contains("mac")) {
            pb = new ProcessBuilder("osascript", "-e",
                    "tell application \"Terminal\" to do script \"" + joined.replace("\"", "\\\"") + "\"");
        } else {
            pb = new ProcessBuilder("x-terminal-emulator", "-e", joined);
        }
        pb.start();
    }
}
