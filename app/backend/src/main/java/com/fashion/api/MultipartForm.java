package com.fashion.api;

import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.Map;

class MultipartForm {
    final Map<String, String> fields = new LinkedHashMap<>();
    FilePart file;

    static MultipartForm parse(byte[] body, String boundary) {
        MultipartForm form = new MultipartForm();
        String payload = new String(body, StandardCharsets.ISO_8859_1);
        for (String part : payload.split(boundary)) {
            if (!part.contains("Content-Disposition")) continue;
            int split = part.indexOf("\r\n\r\n");
            if (split < 0) continue;
            String headers = part.substring(0, split);
            String value = part.substring(split + 4);
            if (value.endsWith("\r\n")) value = value.substring(0, value.length() - 2);
            String name = headerValue(headers, "name");
            String fileName = headerValue(headers, "filename");
            if (fileName != null && !fileName.isBlank()) {
                byte[] bytes = value.getBytes(StandardCharsets.ISO_8859_1);
                form.file = new FilePart(fileName, Arrays.copyOf(bytes, bytes.length));
            } else if (name != null) {
                form.fields.put(name, value.trim());
            }
        }
        return form;
    }

    private static String headerValue(String headers, String key) {
        String needle = key + "=\"";
        int start = headers.indexOf(needle);
        if (start < 0) return null;
        start += needle.length();
        int end = headers.indexOf('"', start);
        return end < 0 ? null : headers.substring(start, end);
    }

    record FilePart(String fileName, byte[] bytes) {}
}
