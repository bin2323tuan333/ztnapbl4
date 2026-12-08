package org.example;

import org.example.http.HttpServer;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public class Agent {
    private static final Logger log = LoggerFactory.getLogger(Agent.class);

    public static void main(String[] args) throws Exception {
        hintConsoleEncoding();
        AgentConfig config;
        try {
            config = AgentConfig.load(args);
        } catch (IllegalArgumentException e) {
            System.err.println(e.getMessage());
            System.err.println("Cách chạy: java -jar agent.jar [SERVER_URL] [SERVER_CERT]");
            System.exit(1);
            return;
        }
        log.info("ZTNA Server: {}", config.getGatewayUrl());

        Factory.init(config);
        Runtime.getRuntime().addShutdownHook(new Thread(Factory::shutdown, "agent-shutdown"));

        HttpServer httpServer = new HttpServer(config.getHttpPort());
        httpServer.start();

        Thread.currentThread().join();
    }

    /** Console Windows chưa ở UTF-8 thì log tiếng Việt thành dấu "?": nhắc bằng chữ không dấu. */
    private static void hintConsoleEncoding() {
        String enc = System.getProperty("stdout.encoding", System.getProperty("sun.stdout.encoding"));
        if (System.console() != null && enc != null && !enc.toUpperCase().contains("UTF")
                && System.getProperty("os.name", "").startsWith("Windows")) {
            System.err.println("[Goi y] Chay lenh 'chcp 65001' truoc khi chay java de log tieng Viet hien dung dau.");
        }
    }
}
