package com.fashion.storage;

import com.fashion.model.Annotation;
import com.fashion.model.ImageRecord;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.TreeSet;

public class ImageRepository {
    private final List<ImageRecord> records = new ArrayList<>();

    public synchronized ImageRecord save(ImageRecord record) {
        records.add(record);
        return record;
    }

    public synchronized Optional<ImageRecord> annotate(String id, Annotation annotation) {
        return records.stream().filter(r -> r.id.equals(id)).findFirst().map(r -> {
            r.annotation = annotation;
            return r;
        });
    }

    public synchronized List<ImageRecord> search(Map<String, String> query) {
        String search = query.getOrDefault("search", "").toLowerCase(Locale.ROOT);
        return records.stream()
                .filter(record -> search.isBlank() || searchable(record).contains(search))
                .filter(record -> filtersMatch(record, query))
                .sorted(Comparator.comparing((ImageRecord r) -> r.createdAt).reversed())
                .toList();
    }

    public synchronized Map<String, List<String>> filters() {
        String[] fields = {"garmentType", "style", "material", "colorPalette", "pattern", "occasion",
                "consumerProfile", "trendNotes", "continent", "country", "city", "year", "month", "season",
                "designer"};
        Map<String, TreeSet<String>> sets = new LinkedHashMap<>();
        for (String field : fields) sets.put(field, new TreeSet<>());
        for (ImageRecord r : records) {
            for (String field : fields) {
                String value = field.equals("designer") ? r.designer : r.attributes.get(field);
                if (value != null && !value.isBlank() && !value.equals("Unspecified")) {
                    sets.get(field).add(value);
                }
            }
        }
        Map<String, List<String>> out = new LinkedHashMap<>();
        for (Map.Entry<String, TreeSet<String>> entry : sets.entrySet()) {
            out.put(entry.getKey(), new ArrayList<>(entry.getValue()));
        }
        return out;
    }

    private boolean filtersMatch(ImageRecord record, Map<String, String> query) {
        for (Map.Entry<String, String> entry : query.entrySet()) {
            String key = entry.getKey();
            String expected = entry.getValue();
            if (expected == null || expected.isBlank() || key.equals("search")) continue;
            String actual = key.equals("designer") ? record.designer : record.attributes.getOrDefault(key, "");
            if (!actual.equalsIgnoreCase(expected)) return false;
        }
        return true;
    }

    private String searchable(ImageRecord r) {
        return (r.description + " " + r.fileName + " " + r.designer + " " + r.attributes.values() + " " +
                r.annotation.tags + " " + r.annotation.notes + " " + r.annotation.observations)
                .toLowerCase(Locale.ROOT);
    }
}
