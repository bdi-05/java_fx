package com.example.client;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;

import java.net.URI;
import java.net.http.*;
import java.time.Duration;
import java.util.List;

public class BookApi {

    private static final String BASE = "http://localhost:8080/api/books";

    private final HttpClient client = HttpClient.newBuilder()
            .connectTimeout(Duration.ofSeconds(5))
            .build();

    private final ObjectMapper mapper = new ObjectMapper();

    public List<Book> getAll() throws Exception {
        HttpRequest req = HttpRequest.newBuilder(URI.create(BASE))
                .timeout(Duration.ofSeconds(10))
                .GET()
                .build();

        HttpResponse<String> res = client.send(req, HttpResponse.BodyHandlers.ofString());
        ensure(res, 200, "GET");
        return mapper.readValue(res.body(), new TypeReference<List<Book>>() {});
    }

    public Book create(Book b) throws Exception {
        String json = mapper.writeValueAsString(b);

        HttpRequest req = HttpRequest.newBuilder(URI.create(BASE))
                .timeout(Duration.ofSeconds(10))
                .header("Content-Type", "application/json")
                .POST(HttpRequest.BodyPublishers.ofString(json))
                .build();

        HttpResponse<String> res = client.send(req, HttpResponse.BodyHandlers.ofString());
        if (res.statusCode() != 201 && res.statusCode() != 200) {
            ensure(res, 201, "POST");
        }
        if (res.body() == null || res.body().isBlank()) return b;
        return mapper.readValue(res.body(), Book.class);
    }

    public Book update(Long id, Book b) throws Exception {
        String json = mapper.writeValueAsString(b);

        HttpRequest req = HttpRequest.newBuilder(URI.create(BASE + "/" + id))
                .timeout(Duration.ofSeconds(10))
                .header("Content-Type", "application/json")
                .PUT(HttpRequest.BodyPublishers.ofString(json))
                .build();

        HttpResponse<String> res = client.send(req, HttpResponse.BodyHandlers.ofString());
        ensure(res, 200, "PUT");
        if (res.body() == null || res.body().isBlank()) return b;
        return mapper.readValue(res.body(), Book.class);
    }

    public void delete(Long id) throws Exception {
        HttpRequest req = HttpRequest.newBuilder(URI.create(BASE + "/" + id))
                .timeout(Duration.ofSeconds(10))
                .DELETE()
                .build();

        HttpResponse<String> res = client.send(req, HttpResponse.BodyHandlers.ofString());
        if (res.statusCode() != 204 && res.statusCode() != 200) {
            ensure(res, 204, "DELETE");
        }
    }

    private void ensure(HttpResponse<String> res, int expected, String op) {
        if (res.statusCode() != expected) {
            String body = (res.body() == null || res.body().isBlank()) ? "<empty>" : res.body();
            throw new RuntimeException(op + " failed. HTTP " + res.statusCode() + ": " + body);
        }
    }
}