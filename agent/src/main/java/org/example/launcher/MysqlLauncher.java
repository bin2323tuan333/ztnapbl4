package org.example.launcher;

import org.example.Factory;

import java.util.List;

public class MysqlLauncher implements AppLauncher {
    @Override
    public void launch(int port) throws Exception {
        String user = Factory.agentConfig.getMysqlUser();
        AppLauncher.openTerminal(List.of("mysql", "-h", "127.0.0.1", "-P", String.valueOf(port),
                "-u", user, "-p"));
    }
}
