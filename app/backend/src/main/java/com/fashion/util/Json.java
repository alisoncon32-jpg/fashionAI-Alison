package com.fashion.util;

import com.fashion.model.Annotation;
import com.fashion.model.ImageRecord;
import java.util.ArrayList;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

public class Json {
    public static String record(ImageRecord r) {
        return "{" +
                prop("id", r.id) + "," +
                prop("fileName", r.fileName) + "," +
                prop("imageUrl", r.imageUrl) + "," +
                prop("designer", r.designer) + "," +
                prop("capturedAt", r.capturedAt) + "," +
                prop("createdAt", r.createdAt) + "," +
                prop("description", r.description) + "," +
                "\"attributes\":" + object(r.attributes) + "," +
                "\"annotation\":" + annotation(r.annotation) +
                "}";
    }

    public static String records(Collection<ImageRecord> records) {
        return array(records.stream().map(Json::record).toList());
    }

    public static String filters(Map<String, List<String>> filters) {
        List<String> props = new ArrayList<>();
        for (Map.Entry<String, List<String>> entry : filters.entrySet()) {
            props.add(quote(entry.getKey()) + ":" + array(entry.getValue().stream().map(Json::quote).toList()));
        }
        return "{" + String.join(",", props) + "}";
    }

    public static String object(Map<String, String> attrs) {
        List<String> props = new ArrayList<>();
        for (Map.Entry<String, String> entry : attrs.entrySet()) {
            props.add(prop(entry.getKey(), entry.getValue()));
        }
        return "{" + String.join(",", props) + "}";
    }

    public static Map<String, String> flatObject(String json) {
        Map<String, String> out = new LinkedHashMap<>();
        String body = json.trim();
        if (body.startsWith("{")) body = body.substring(1);
        if (body.endsWith("}")) body = body.substring(0, body.length() - 1);
        for (String part : body.split(",(?=(?:[^\"]*\"[^\"]*\")*[^\"]*$)")) {
            int idx = part.indexOf(':');
            if (idx < 0) continue;
            String key = unquote(part.substring(0, idx).trim());
            String value = part.substring(idx + 1).trim();
            out.put(key, unquote(value));
        }
        return out;
    }

    public static Annotation annotationFrom(String json) {
        Map<String, String> flat = flatObject(json);
        Annotation a = new Annotation();
        a.notes = flat.getOrDefault("notes", "");
        a.observations = flat.getOrDefault("observations", "");
        String tags = flat.getOrDefault("tags", "");
        for (String tag : tags.replace("[", "").replace("]", "").split("\\s*[|;]\\s*|\\s*,\\s*")) {
            String cleaned = unquote(tag.trim());
            if (!cleaned.isBlank()) a.tags.add(cleaned);
        }
        return a;
    }

    private static String annotation(Annotation a) {
        return "{" + prop("tags", String.join(", ", a.tags)) + "," + prop("notes", a.notes) + "," +
                prop("observations", a.observations) + "}";
    }

    private static String prop(String key, String value) {
        return quote(key) + ":" + quote(value == null ? "" : value);
    }

    private static String array(List<String> values) {
        return "[" + String.join(",", values) + "]";
    }

    private static String quote(String value) {
        return "\"" + value.replace("\\", "\\\\").replace("\"", "\\\"").replace("\n", "\\n") + "\"";
    }

    private static String unquote(String value) {
        String v = value.trim();
        if (v.startsWith("\"") && v.endsWith("\"") && v.length() >= 2) {
            v = v.substring(1, v.length() - 1);
        }
        return v.replace("\\n", "\n").replace("\\\"", "\"").replace("\\\\", "\\");
    }
}
