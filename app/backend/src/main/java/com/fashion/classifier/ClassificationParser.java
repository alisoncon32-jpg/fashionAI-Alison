package com.fashion.classifier;

import com.fashion.model.ClassificationResult;
import java.util.LinkedHashMap;
import java.util.Map;

public class ClassificationParser {
    public ClassificationResult parse(String modelText) {
        Map<String, String> attrs = new LinkedHashMap<>();
        String description = "";
        for (String rawLine : modelText.split("\\R")) {
            String line = rawLine.trim();
            if (line.isEmpty()) {
                continue;
            }
            int idx = line.indexOf(':');
            if (idx < 0) {
                description = description.isBlank() ? line : description + " " + line;
                continue;
            }
            String key = normalizeKey(line.substring(0, idx));
            String value = line.substring(idx + 1).trim();
            if (key.equals("description")) {
                description = value;
            } else {
                attrs.put(key, value);
            }
        }
        return new ClassificationResult(description, attrs);
    }

    private String normalizeKey(String key) {
        String cleaned = key.trim().toLowerCase().replaceAll("[^a-z0-9]+", " ");
        String[] parts = cleaned.trim().split("\\s+");
        if (parts.length == 0 || parts[0].isBlank()) {
            return "unknown";
        }
        StringBuilder out = new StringBuilder(parts[0]);
        for (int i = 1; i < parts.length; i++) {
            out.append(Character.toUpperCase(parts[i].charAt(0))).append(parts[i].substring(1));
        }
        return out.toString();
    }
}
