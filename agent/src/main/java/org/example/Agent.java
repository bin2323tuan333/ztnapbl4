package org.example;

import org.example.http.HttpServer;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public class Agent {
    private static final Logger log = LoggerFactory.getLogger(Agent.class);

    public static void main(String[] args) throws Exception {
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
}
