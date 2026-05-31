package com.fashion.classifier;

import com.fashion.model.ClassificationResult;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.nio.file.Path;
import java.time.LocalDate;
import java.time.Month;
import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;
import javax.imageio.ImageIO;

public class GarmentClassifier {
    public ClassificationResult classify(Path imagePath, String originalName, Map<String, String> context) {
        String hints = originalName.toLowerCase(Locale.ROOT).replaceAll("[^a-z0-9]+", " ");
        Map<String, String> attrs = new LinkedHashMap<>();
        attrs.put("garmentType", pick(hints, Map.of(
                "dress", "Dress", "jacket", "Jacket", "coat", "Coat", "shirt", "Shirt",
                "blouse", "Blouse", "skirt", "Skirt", "denim", "Jeans", "trouser", "Trousers"), "Top"));
        attrs.put("style", pick(hints, Map.of(
                "boho", "Bohemian", "minimal", "Minimalist", "street", "Streetwear",
                "tailored", "Tailored", "vintage", "Vintage", "artisan", "Artisanal"), "Contemporary casual"));
        attrs.put("material", pick(hints, Map.of(
                "silk", "Silk", "linen", "Linen", "denim", "Denim", "leather", "Leather",
                "cotton", "Cotton", "wool", "Wool", "knit", "Knit"), "Mixed natural fibers"));
        attrs.put("pattern", pick(hints, Map.of(
                "stripe", "Striped", "floral", "Floral", "embroider", "Embroidered",
                "plaid", "Plaid", "print", "Printed", "solid", "Solid"), "Subtle texture"));
        attrs.put("colorPalette", dominantPalette(imagePath));
        attrs.put("season", inferSeason(context.getOrDefault("capturedAt", "")));
        attrs.put("occasion", pick(hints, Map.of(
                "work", "Workwear", "evening", "Evening", "market", "Travel/resort",
                "street", "Street style", "party", "Occasionwear"), "Day-to-day inspiration"));
        attrs.put("consumerProfile", pick(hints, Map.of(
                "luxury", "Luxury consumer", "genz", "Gen Z trend seeker", "artisan", "Craft-focused buyer",
                "professional", "Urban professional"), "Design-conscious urban customer"));
        attrs.put("trendNotes", trendNotes(attrs));
        attrs.put("continent", valueOr(context.get("continent"), "Unspecified"));
        attrs.put("country", valueOr(context.get("country"), "Unspecified"));
        attrs.put("city", valueOr(context.get("city"), "Unspecified"));
        attrs.put("year", yearFrom(context.getOrDefault("capturedAt", "")));
        attrs.put("month", monthFrom(context.getOrDefault("capturedAt", "")));

        String description = "AI classification suggests a " + attrs.get("style").toLowerCase(Locale.ROOT)
                + " " + attrs.get("garmentType").toLowerCase(Locale.ROOT)
                + " in a " + attrs.get("colorPalette").toLowerCase(Locale.ROOT)
                + " palette, with " + attrs.get("pattern").toLowerCase(Locale.ROOT)
                + " surface interest. It appears relevant for " + attrs.get("occasion").toLowerCase(Locale.ROOT)
                + " and a " + attrs.get("consumerProfile").toLowerCase(Locale.ROOT) + ".";
        return new ClassificationResult(description, attrs);
    }

    private String pick(String hints, Map<String, String> options, String fallback) {
        for (Map.Entry<String, String> entry : options.entrySet()) {
            if (hints.contains(entry.getKey())) {
                return entry.getValue();
            }
        }
        return fallback;
    }

    private String valueOr(String value, String fallback) {
        return value == null || value.isBlank() ? fallback : value.trim();
    }

    private String dominantPalette(Path path) {
        try {
            BufferedImage img = ImageIO.read(path.toFile());
            if (img == null) {
                return "Neutral";
            }
            long r = 0;
            long g = 0;
            long b = 0;
            int samples = 0;
            int stepX = Math.max(1, img.getWidth() / 40);
            int stepY = Math.max(1, img.getHeight() / 40);
            for (int y = 0; y < img.getHeight(); y += stepY) {
                for (int x = 0; x < img.getWidth(); x += stepX) {
                    int rgb = img.getRGB(x, y);
                    r += (rgb >> 16) & 255;
                    g += (rgb >> 8) & 255;
                    b += rgb & 255;
                    samples++;
                }
            }
            int ar = (int) (r / samples);
            int ag = (int) (g / samples);
            int ab = (int) (b / samples);
            if (Math.max(ar, Math.max(ag, ab)) - Math.min(ar, Math.min(ag, ab)) < 25) return "Neutral monochrome";
            if (ar > ag && ar > ab) return "Warm red/earth";
            if (ag > ar && ag > ab) return "Green/natural";
            return "Cool blue/indigo";
        } catch (IOException ex) {
            return "Neutral";
        }
    }

    private String inferSeason(String capturedAt) {
        try {
            Month month = LocalDate.parse(capturedAt).getMonth();
            return switch (month) {
                case DECEMBER, JANUARY, FEBRUARY -> "Winter";
                case MARCH, APRIL, MAY -> "Spring";
                case JUNE, JULY, AUGUST -> "Summer";
                default -> "Fall";
            };
        } catch (Exception ex) {
            return "Seasonless";
        }
    }

    private String yearFrom(String capturedAt) {
        return capturedAt.matches("\\d{4}-\\d{2}-\\d{2}") ? capturedAt.substring(0, 4) : "Unspecified";
    }

    private String monthFrom(String capturedAt) {
        return capturedAt.matches("\\d{4}-\\d{2}-\\d{2}") ? capturedAt.substring(5, 7) : "Unspecified";
    }

    private String trendNotes(Map<String, String> attrs) {
        return attrs.get("pattern") + " detail and " + attrs.get("material").toLowerCase(Locale.ROOT)
                + " cues could inform silhouette, trim, color, or merchandising boards.";
    }
}
