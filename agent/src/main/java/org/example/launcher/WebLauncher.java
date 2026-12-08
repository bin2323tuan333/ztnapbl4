package org.example.launcher;

import java.awt.Desktop;
import java.net.URI;

public class WebLauncher implements AppLauncher {
    @Override
    public void launch(int port) throws Exception {
        URI uri = URI.create("http://127.0.0.1:" + port + "/");
        if (Desktop.isDesktopSupported() && Desktop.getDesktop().isSupported(Desktop.Action.BROWSE)) {
            Desktop.getDesktop().browse(uri);
            return;
        }
        String os = AppLauncher.os();
        if (os.contains("win")) {
            new ProcessBuilder("rundll32", "url.dll,FileProtocolHandler", uri.toString()).start();
        } else if (os.contains("mac")) {
            new ProcessBuilder("open", uri.toString()).start();
        } else {
            new ProcessBuilder("xdg-open", uri.toString()).start();
        }
    }
}
