package com.fashion.classifier;

import com.fashion.model.ClassificationResult;
import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.util.Base64;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Optional;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

class OpenAIVisionClassifier {
    private static final URI RESPONSES_URI = URI.create("https://api.openai.com/v1/responses");
    private static final String DEFAULT_MODEL = "gpt-4.1";
    private final HttpClient client = HttpClient.newBuilder()
            .connectTimeout(Duration.ofSeconds(12))
            .build();

    Optional<ClassificationResult> classify(Path imagePath, String originalName, Map<String, String> context) {
        String apiKey = System.getenv("OPENAI_API_KEY");
        if (apiKey == null || apiKey.isBlank()) {
            return Optional.empty();
        }

        try {
            String model = System.getenv().getOrDefault("OPENAI_MODEL", DEFAULT_MODEL);
            String payload = requestPayload(model, imagePath, originalName, context);
            HttpRequest request = HttpRequest.newBuilder(RESPONSES_URI)
                    .timeout(Duration.ofSeconds(45))
                    .header("Authorization", "Bearer " + apiKey)
                    .header("Content-Type", "application/json")
                    .POST(HttpRequest.BodyPublishers.ofString(payload))
                    .build();
            HttpResponse<String> response = client.send(request, HttpResponse.BodyHandlers.ofString());
            if (response.statusCode() < 200 || response.statusCode() >= 300) {
                return Optional.empty();
            }
            String modelText = extractOutputText(response.body());
            ClassificationResult result = parseModelJson(modelText);
            if (result.description().isBlank() || result.attributes().getOrDefault("garmentType", "").isBlank()) {
                return Optional.empty();
            }
            result.attributes().put("classificationSource", "OpenAI " + model);
            return Optional.of(result);
        } catch (Exception ex) {
            return Optional.empty();
        }
    }

    private String requestPayload(String model, Path imagePath, String originalName, Map<String, String> context) throws IOException {
        String prompt = """
                You are a senior fashion archivist helping designers organize inspiration photos.
                Analyze the uploaded garment image directly. Do not rely on filename guesses.

                Return ONLY a compact JSON object with these string fields:
                description, garmentType, style, material, colorPalette, pattern, season, occasion,
                consumerProfile, trendNotes, culturalInfluence, locationContext.

                Be visually specific and correct:
                - If the garment is a dress, gown, sari-inspired gown, lehenga, kaftan, robe, jumpsuit, top, skirt, jacket, or coat, choose the closest visible garment type.
                - Do not label something as a coat unless it is clearly outerwear worn over other clothing.
                - Identify cultural, national, regional, traditional, artisan, ceremonial, or heritage cues when visible.
                - Mention embellishment, drape, silhouette, neckline, sleeve shape, fabric sheen, embroidery, print, and runway/formal context when relevant.
                - Use "Unspecified" only when the image truly does not show enough evidence.

                Upload context:
                originalName: %s
                capturedAt: %s
                continent: %s
                country: %s
                city: %s
                """.formatted(
                originalName,
                context.getOrDefault("capturedAt", "Unspecified"),
                context.getOrDefault("continent", "Unspecified"),
                context.getOrDefault("country", "Unspecified"),
                context.getOrDefault("city", "Unspecified")
        );

        String dataUrl = "data:" + mimeType(imagePath) + ";base64," + Base64.getEncoder().encodeToString(Files.readAllBytes(imagePath));
        return """
                {
                  "model": "%s",
                  "input": [{
                    "role": "user",
                    "content": [
                      {"type": "input_text", "text": "%s"},
                      {"type": "input_image", "image_url": "%s"}
                    ]
                  }],
                  "max_output_tokens": 900,
                  "temperature": 0.1
                }
                """.formatted(escapeJson(model), escapeJson(prompt), escapeJson(dataUrl));
    }

    private String mimeType(Path imagePath) throws IOException {
        String detected = Files.probeContentType(imagePath);
        if (detected != null && detected.startsWith("image/")) {
            return detected;
        }
        String lower = imagePath.getFileName().toString().toLowerCase();
        if (lower.endsWith(".png")) return "image/png";
        if (lower.endsWith(".webp")) return "image/webp";
        return "image/jpeg";
    }

    private ClassificationResult parseModelJson(String jsonText) {
        String json = jsonText.trim();
        if (json.startsWith("```")) {
            json = json.replaceFirst("^```(?:json)?\\s*", "").replaceFirst("\\s*```$", "");
        }

        Map<String, String> attrs = new LinkedHashMap<>();
        String description = extractJsonField(json, "description");
        put(attrs, "garmentType", extractJsonField(json, "garmentType"));
        put(attrs, "style", extractJsonField(json, "style"));
        put(attrs, "material", extractJsonField(json, "material"));
        put(attrs, "colorPalette", extractJsonField(json, "colorPalette"));
        put(attrs, "pattern", extractJsonField(json, "pattern"));
        put(attrs, "season", extractJsonField(json, "season"));
        put(attrs, "occasion", extractJsonField(json, "occasion"));
        put(attrs, "consumerProfile", extractJsonField(json, "consumerProfile"));
        put(attrs, "trendNotes", extractJsonField(json, "trendNotes"));
        put(attrs, "culturalInfluence", extractJsonField(json, "culturalInfluence"));
        put(attrs, "locationContext", extractJsonField(json, "locationContext"));
        return new ClassificationResult(description, attrs);
    }

    private void put(Map<String, String> attrs, String key, String value) {
        attrs.put(key, value == null || value.isBlank() ? "Unspecified" : value);
    }

    private String extractOutputText(String responseJson) {
        int marker = responseJson.indexOf("\"output_text\"");
        int searchFrom = marker >= 0 ? marker : 0;
        int textKey = responseJson.indexOf("\"text\"", searchFrom);
        while (textKey >= 0) {
            int colon = responseJson.indexOf(':', textKey);
            int firstQuote = responseJson.indexOf('"', colon + 1);
            if (firstQuote >= 0) {
                return readJsonString(responseJson, firstQuote);
            }
            textKey = responseJson.indexOf("\"text\"", textKey + 6);
        }
        return "";
    }

    private String extractJsonField(String json, String field) {
        Pattern pattern = Pattern.compile("\"" + Pattern.quote(field) + "\"\\s*:\\s*\"((?:\\\\.|[^\"])*)\"", Pattern.DOTALL);
        Matcher matcher = pattern.matcher(json);
        return matcher.find() ? unescapeJson(matcher.group(1)) : "";
    }

    private String readJsonString(String json, int quoteStart) {
        StringBuilder out = new StringBuilder();
        boolean escaped = false;
        for (int i = quoteStart + 1; i < json.length(); i++) {
            char c = json.charAt(i);
            if (escaped) {
                out.append(switch (c) {
                    case 'n' -> '\n';
                    case 'r' -> '\r';
                    case 't' -> '\t';
                    case '"', '\\', '/' -> c;
                    default -> c;
                });
                escaped = false;
            } else if (c == '\\') {
                escaped = true;
            } else if (c == '"') {
                return out.toString();
            } else {
                out.append(c);
            }
        }
        return out.toString();
    }

    private String escapeJson(String value) {
        return value.replace("\\", "\\\\")
                .replace("\"", "\\\"")
                .replace("\n", "\\n")
                .replace("\r", "\\r")
                .replace("\t", "\\t");
    }

    private String unescapeJson(String value) {
        return readJsonString("\"" + value + "\"", 0);
    }
}
