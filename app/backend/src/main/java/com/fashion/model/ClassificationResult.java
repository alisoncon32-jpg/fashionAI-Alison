package com.fashion.model;

import java.util.LinkedHashMap;
import java.util.Map;

public record ClassificationResult(String description, Map<String, String> attributes) {
    public ClassificationResult {
        attributes = new LinkedHashMap<>(attributes);
    }
}
