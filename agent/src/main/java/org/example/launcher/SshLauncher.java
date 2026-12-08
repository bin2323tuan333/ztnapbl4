package org.example.launcher;

import org.example.Factory;

import java.util.List;

public class SshLauncher implements AppLauncher {
    @Override
    public void launch(int port) throws Exception {
        String user = Factory.agentConfig.getSshUser();
        AppLauncher.openTerminal(List.of("ssh", "-o", "StrictHostKeyChecking=no",
                "-p", String.valueOf(port), user + "@127.0.0.1"));
    }
}
