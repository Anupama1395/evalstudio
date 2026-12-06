package com.example.demo;

import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.beans.factory.annotation.Value;
import java.net.URI;
import java.net.http.*;
import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest(
    webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT
)
class EvaluationAcceptanceTest {

    @Value("${local.server.port}")
    private int port;

    @Test
    void userCanOpenDashboard() throws Exception {

        HttpRequest request = HttpRequest.newBuilder()
            .uri(URI.create("http://localhost:" + port + "/"))
            .GET()
            .build();

        var response = HttpClient.newHttpClient().send(
            request, HttpResponse.BodyHandlers.ofString());

        assertEquals(200, response.statusCode());
        assertTrue(response.body().contains("EvalStudio"));
        assertTrue(response.body().contains("Benchmark Dataset"));
    }

    @Test
    void userCanRunBenchmark() throws Exception {

        HttpRequest request = HttpRequest.newBuilder()
            .uri(URI.create("http://localhost:" + port + "/evaluate"))
            .header("Content-Type",
                "application/x-www-form-urlencoded")
            .header("Accept-Language", "en-US")
            .POST(HttpRequest.BodyPublishers
                .ofString("provider=mock"))
            .build();

        var response = HttpClient.newHttpClient().send(
            request, HttpResponse.BodyHandlers.ofString());

        assertEquals(200, response.statusCode());
        assertTrue(response.body().contains("80.0%"));
        assertTrue(response.body().contains("PASS"));
        assertTrue(response.body().contains("FAIL"));
        assertTrue(response.body().contains("INSERT"));
    }

    @Test
    void invalidProviderShowsError() throws Exception {

        HttpRequest request = HttpRequest.newBuilder()
            .uri(URI.create("http://localhost:" + port + "/evaluate"))
            .header("Content-Type",
                "application/x-www-form-urlencoded")
            .POST(HttpRequest.BodyPublishers
                .ofString("provider=invalid"))
            .build();

        var response = HttpClient.newHttpClient().send(
            request, HttpResponse.BodyHandlers.ofString());

        assertEquals(200, response.statusCode());
        assertTrue(response.body().contains("Evaluation failed"));
    }
}
