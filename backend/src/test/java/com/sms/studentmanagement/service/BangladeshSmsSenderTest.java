package com.sms.studentmanagement.service;

import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.sms.studentmanagement.config.SmsProperties;
import com.sun.net.httpserver.HttpServer;
import java.net.InetSocketAddress;
import java.util.concurrent.Executors;
import org.junit.jupiter.api.Test;

/**
 * PERF-01: গেটওয়ে ঝুলে গেলে SMS call অনন্তকাল অপেক্ষা করবে না — read timeout-এ ব্যর্থ হবে।
 */
class BangladeshSmsSenderTest {

    @Test
    void slowGatewayFailsWithinConfiguredReadTimeout() throws Exception {
        HttpServer server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        server.createContext("/slow", exchange -> {
            try {
                Thread.sleep(3000); // গেটওয়ে ঝুলে আছে
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
            }
            exchange.sendResponseHeaders(200, -1);
            exchange.close();
        });
        server.setExecutor(Executors.newSingleThreadExecutor());
        server.start();

        try {
            SmsProperties properties = new SmsProperties();
            properties.setApiUrl("http://127.0.0.1:" + server.getAddress().getPort() + "/slow");
            properties.setToken("test-token");
            properties.setReadTimeoutSeconds(1);
            BangladeshSmsSender sender = new BangladeshSmsSender(properties);

            long start = System.nanoTime();
            assertThrows(RuntimeException.class, () -> sender.send("01712345678", "test message"));
            long elapsedMillis = (System.nanoTime() - start) / 1_000_000;

            assertTrue(elapsedMillis < 2500,
                    "read timeout কাজ করেনি, " + elapsedMillis + "ms অপেক্ষা করেছে");
        } finally {
            server.stop(0);
        }
    }
}
