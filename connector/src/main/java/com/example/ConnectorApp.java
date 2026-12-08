package com.example;

import com.example.configuration.ConnectorConfig;
import com.example.ws.ConnectorClient;

import java.net.URI;

public class ConnectorApp {

    public static void main(String[] args) {
        ConnectorConfig config = ConnectorConfig.init(args);

        if (config.getToken() == null) {
            System.err.println("Thiếu CONNECTOR_TOKEN (biến môi trường hoặc tham số thứ 2).");
            System.err.println("Cách chạy: java -jar connector.jar [SERVER_URL] [CONNECTOR_TOKEN]");
            System.exit(1);
        }
        String scheme;
        try {
            scheme = URI.create(config.getServerUrl()).getScheme();
        } catch (IllegalArgumentException e) {
            scheme = null;
        }
        if (!"ws".equals(scheme) && !"wss".equals(scheme)) {
            System.err.println("SERVER_URL phải bắt đầu bằng ws:// hoặc wss://, nhận: " + config.getServerUrl());
            System.exit(1);
        }

        ConnectorClient client = ConnectorClient.getInstance();
        Runtime.getRuntime().addShutdownHook(new Thread(client::stop, "connector-shutdown"));
        client.start();
    }
}
