package com.fashion.api;

import com.fashion.classifier.GarmentClassifier;
import com.fashion.model.Annotation;
import com.fashion.model.ClassificationResult;
import com.fashion.model.ImageRecord;
import com.fashion.storage.ImageRepository;
import com.fashion.util.Json;
import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;
import java.io.IOException;
import java.net.InetSocketAddress;
import java.net.URLDecoder;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Instant;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;

public class FashionHttpServer {
    private final HttpServer server;
    private final Path root;
    private final Path uploadDir;
    private final ImageRepository repository = new ImageRepository();
    private final GarmentClassifier classifier = new GarmentClassifier();

    public FashionHttpServer(int port, Path root) throws IOException {
        this.root = root;
        this.uploadDir = root.resolve("data/uploads");
        Files.createDirectories(uploadDir);
        this.server = HttpServer.create(new InetSocketAddress(port), 0);
        this.server.createContext("/", this::handle);
    }

    public void start() {
        server.start();
    }

    public void stop() {
        server.stop(0);
    }

    private void handle(HttpExchange exchange) throws IOException {
        try {
            String path = exchange.getRequestURI().getPath();
            if (path.equals("/api/images") && exchange.getRequestMethod().equals("POST")) handleUpload(exchange);
            else if (path.equals("/api/images") && exchange.getRequestMethod().equals("GET")) handleImages(exchange);
            else if (path.equals("/api/filters")) json(exchange, Json.filters(repository.filters()), 200);
            else if (path.matches("/api/images/[^/]+/annotations") && exchange.getRequestMethod().equals("POST")) handleAnnotation(exchange);
            else if (path.startsWith("/uploads/")) serveUpload(exchange, path);
            else serveStatic(exchange, path);
        } catch (Exception ex) {
            json(exchange, "{\"error\":\"" + ex.getMessage().replace("\"", "'") + "\"}", 500);
        }
    }

    private void handleImages(HttpExchange exchange) throws IOException {
        json(exchange, Json.records(repository.search(query(exchange))), 200);
    }

    private void handleUpload(HttpExchange exchange) throws IOException {
        String contentType = exchange.getRequestHeaders().getFirst("Content-Type");
        if (contentType == null || !contentType.contains("multipart/form-data")) {
            json(exchange, "{\"error\":\"multipart/form-data required\"}", 400);
            return;
        }
        String boundary = "--" + contentType.substring(contentType.indexOf("boundary=") + 9);
        byte[] body = exchange.getRequestBody().readAllBytes();
        MultipartForm form = MultipartForm.parse(body, boundary);
        MultipartForm.FilePart file = form.file;
        if (file == null) {
            json(exchange, "{\"error\":\"file is required\"}", 400);
            return;
        }
        String id = UUID.randomUUID().toString();
        String extension = file.fileName().contains(".") ? file.fileName().substring(file.fileName().lastIndexOf('.')) : ".jpg";
        Path saved = uploadDir.resolve(id + extension);
        Files.write(saved, file.bytes());

        Map<String, String> context = new LinkedHashMap<>(form.fields);
        ClassificationResult result = classifier.classify(saved, file.fileName(), context);
        ImageRecord record = new ImageRecord();
        record.id = id;
        record.fileName = file.fileName();
        record.imageUrl = "/uploads/" + saved.getFileName();
        record.designer = context.getOrDefault("designer", "Unassigned");
        record.capturedAt = context.getOrDefault("capturedAt", "");
        record.createdAt = Instant.now().toString();
        record.description = result.description();
        record.attributes = result.attributes();
        repository.save(record);
        json(exchange, Json.record(record), 201);
    }

    private void handleAnnotation(HttpExchange exchange) throws IOException {
        String path = exchange.getRequestURI().getPath();
        String id = path.split("/")[3];
        Annotation annotation = Json.annotationFrom(new String(exchange.getRequestBody().readAllBytes(), StandardCharsets.UTF_8));
        repository.annotate(id, annotation)
                .ifPresentOrElse(r -> {
                    try { json(exchange, Json.record(r), 200); } catch (IOException e) { throw new RuntimeException(e); }
                }, () -> {
                    try { json(exchange, "{\"error\":\"not found\"}", 404); } catch (IOException e) { throw new RuntimeException(e); }
                });
    }

    private Map<String, String> query(HttpExchange exchange) {
        Map<String, String> out = new HashMap<>();
        String raw = exchange.getRequestURI().getRawQuery();
        if (raw == null || raw.isBlank()) return out;
        for (String pair : raw.split("&")) {
            String[] parts = pair.split("=", 2);
            String key = decode(parts[0]);
            String value = parts.length > 1 ? decode(parts[1]) : "";
            out.put(key, value);
        }
        return out;
    }

    private String decode(String value) {
        return URLDecoder.decode(value, StandardCharsets.UTF_8);
    }

    private void json(HttpExchange exchange, String body, int status) throws IOException {
        byte[] bytes = body.getBytes(StandardCharsets.UTF_8);
        exchange.getResponseHeaders().set("Content-Type", "application/json");
        exchange.getResponseHeaders().set("Access-Control-Allow-Origin", "*");
        exchange.sendResponseHeaders(status, bytes.length);
        exchange.getResponseBody().write(bytes);
        exchange.close();
    }

    private void serveUpload(HttpExchange exchange, String path) throws IOException {
        Path file = uploadDir.resolve(path.substring("/uploads/".length())).normalize();
        if (!file.startsWith(uploadDir) || !Files.exists(file)) {
            exchange.sendResponseHeaders(404, -1);
            exchange.close();
            return;
        }
        exchange.getResponseHeaders().set("Content-Type", "image/jpeg");
        exchange.sendResponseHeaders(200, Files.size(file));
        Files.copy(file, exchange.getResponseBody());
        exchange.close();
    }

    private void serveStatic(HttpExchange exchange, String path) throws IOException {
        Path staticRoot = root.resolve("static");
        Path file = path.equals("/") ? staticRoot.resolve("index.html") : staticRoot.resolve(path.substring(1)).normalize();
        if (!file.startsWith(staticRoot) || !Files.exists(file)) {
            exchange.sendResponseHeaders(404, -1);
            exchange.close();
            return;
        }
        String type = file.toString().endsWith(".css") ? "text/css" : file.toString().endsWith(".js") ? "text/javascript" : "text/html";
        exchange.getResponseHeaders().set("Content-Type", type);
        exchange.sendResponseHeaders(200, Files.size(file));
        Files.copy(file, exchange.getResponseBody());
        exchange.close();
    }
}
