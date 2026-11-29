package com.batchbeam.worker.jobs;

import com.sun.net.httpserver.HttpServer;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.net.InetSocketAddress;
import java.util.concurrent.atomic.AtomicInteger;

import static org.assertj.core.api.Assertions.assertThat;

class HeartbeatJobTest {

    private HttpServer server;
    private final AtomicInteger pings = new AtomicInteger();

    @BeforeEach
    void startServer() throws IOException {
        server = HttpServer.create(new InetSocketAddress("localhost", 0), 0);
        server.createContext("/beat", exchange -> {
            pings.incrementAndGet();
            exchange.sendResponseHeaders(200, -1);
            exchange.close();
        });
        server.start();
    }

    @AfterEach
    void stopServer() {
        server.stop(0);
    }

    @Test
    void pingCallsTheHeartbeatUrl() {
        // Given
        HeartbeatJob job = new HeartbeatJob("http://localhost:" + server.getAddress().getPort() + "/beat");

        // When
        job.ping();

        // Then
        assertThat(pings).hasValue(1);
    }

    @Test
    void pingDoesNothingWithoutAUrl() {
        // Given
        HeartbeatJob job = new HeartbeatJob("");

        // When
        job.ping();

        // Then
        assertThat(pings).hasValue(0);
    }
}
