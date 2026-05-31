package com.fashion.model;

import java.util.LinkedHashMap;
import java.util.Map;

public class ImageRecord {
    public String id;
    public String fileName;
    public String imageUrl;
    public String designer;
    public String capturedAt;
    public String createdAt;
    public String description;
    public Map<String, String> attributes = new LinkedHashMap<>();
    public Annotation annotation = new Annotation();
}
