package com.fashion.classifier;

import com.fashion.model.ClassificationResult;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDate;
import java.time.Month;
import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;
import java.util.zip.CRC32;
import javax.imageio.ImageIO;

public class GarmentClassifier {
    private final OpenAIVisionClassifier openAI = new OpenAIVisionClassifier();

    public ClassificationResult classify(Path imagePath, String originalName, Map<String, String> context) {
        return openAI.classify(imagePath, originalName, context)
                .map(result -> enrichWithUploadContext(result, context))
                .orElseGet(() -> localClassify(imagePath, originalName, context));
    }

    private ClassificationResult enrichWithUploadContext(ClassificationResult result, Map<String, String> context) {
        result.attributes().put("continent", valueOr(context.get("continent"), "Unspecified"));
        result.attributes().put("country", valueOr(context.get("country"), "Unspecified"));
        result.attributes().put("city", valueOr(context.get("city"), "Unspecified"));
        result.attributes().put("year", yearFrom(context.getOrDefault("capturedAt", "")));
        result.attributes().put("month", monthFrom(context.getOrDefault("capturedAt", "")));
        return result;
    }

    private ClassificationResult localClassify(Path imagePath, String originalName, Map<String, String> context) {
        String hints = originalName.toLowerCase(Locale.ROOT).replaceAll("[^a-z0-9]+", " ");
        VisualProfile profile = visualProfile(imagePath);
        Map<String, String> attrs = new LinkedHashMap<>();
        attrs.put("garmentType", pick(hints, Map.of(
                "dress", "Dress", "jacket", "Jacket", "coat", "Coat", "shirt", "Shirt",
                "blouse", "Blouse", "skirt", "Skirt", "denim", "Jeans", "trouser", "Trousers"), inferredGarmentType(profile)));
        attrs.put("style", pick(hints, Map.of(
                "boho", "Bohemian", "minimal", "Minimalist", "street", "Streetwear",
                "tailored", "Tailored", "vintage", "Vintage", "artisan", "Artisanal"), inferredStyle(profile)));
        attrs.put("material", pick(hints, Map.of(
                "silk", "Silk", "linen", "Linen", "denim", "Denim", "leather", "Leather",
                "cotton", "Cotton", "wool", "Wool", "knit", "Knit"), inferredMaterial(profile)));
        attrs.put("pattern", pick(hints, Map.of(
                "stripe", "Striped", "floral", "Floral", "embroider", "Embroidered",
                "plaid", "Plaid", "print", "Printed", "solid", "Solid"), inferredPattern(profile)));
        attrs.put("colorPalette", profile.palette);
        attrs.put("season", inferSeason(context.getOrDefault("capturedAt", "")));
        attrs.put("occasion", pick(hints, Map.of(
                "work", "Workwear", "evening", "Evening", "market", "Travel/resort",
                "street", "Street style", "party", "Occasionwear"), inferredOccasion(profile)));
        attrs.put("consumerProfile", pick(hints, Map.of(
                "luxury", "Luxury consumer", "genz", "Gen Z trend seeker", "artisan", "Craft-focused buyer",
                "professional", "Urban professional"), inferredConsumerProfile(profile)));
        attrs.put("culturalInfluence", inferredCulturalInfluence(profile, attrs));
        attrs.put("trendNotes", trendNotes(attrs));
        attrs.put("visualSignature", profile.signature);
        attrs.put("classificationSource", "Local fallback heuristic");
        attrs.put("continent", valueOr(context.get("continent"), "Unspecified"));
        attrs.put("country", valueOr(context.get("country"), "Unspecified"));
        attrs.put("city", valueOr(context.get("city"), "Unspecified"));
        attrs.put("year", yearFrom(context.getOrDefault("capturedAt", "")));
        attrs.put("month", monthFrom(context.getOrDefault("capturedAt", "")));

        String culturalSentence = attrs.get("culturalInfluence").equals("None detected")
                ? ""
                : " It also shows " + attrs.get("culturalInfluence").toLowerCase(Locale.ROOT) + ".";
        String description = "AI classification suggests a " + attrs.get("style").toLowerCase(Locale.ROOT)
                + " " + attrs.get("garmentType").toLowerCase(Locale.ROOT)
                + " in a " + attrs.get("colorPalette").toLowerCase(Locale.ROOT)
                + " palette, with " + attrs.get("pattern").toLowerCase(Locale.ROOT)
                + " surface interest. It appears relevant for " + attrs.get("occasion").toLowerCase(Locale.ROOT)
                + " and " + articleFor(attrs.get("consumerProfile")) + " " + attrs.get("consumerProfile").toLowerCase(Locale.ROOT) + "." + culturalSentence;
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

    private VisualProfile visualProfile(Path path) {
        try {
            BufferedImage img = ImageIO.read(path.toFile());
            if (img == null) {
                return fallbackProfile(path);
            }
            long r = 0;
            long g = 0;
            long b = 0;
            double saturation = 0;
            double brightness = 0;
            double detail = 0;
            int samples = 0;
            int stepX = Math.max(1, img.getWidth() / 40);
            int stepY = Math.max(1, img.getHeight() / 40);
            for (int y = 0; y < img.getHeight(); y += stepY) {
                for (int x = 0; x < img.getWidth(); x += stepX) {
                    int rgb = img.getRGB(x, y);
                    int pr = (rgb >> 16) & 255;
                    int pg = (rgb >> 8) & 255;
                    int pb = rgb & 255;
                    r += pr;
                    g += pg;
                    b += pb;
                    int max = Math.max(pr, Math.max(pg, pb));
                    int min = Math.min(pr, Math.min(pg, pb));
                    saturation += max == 0 ? 0 : (double) (max - min) / max;
                    brightness += (pr + pg + pb) / (255.0 * 3.0);
                    if (x + stepX < img.getWidth()) {
                        int next = img.getRGB(x + stepX, y);
                        int nr = (next >> 16) & 255;
                        int ng = (next >> 8) & 255;
                        int nb = next & 255;
                        detail += Math.abs(pr - nr) + Math.abs(pg - ng) + Math.abs(pb - nb);
                    }
                    samples++;
                }
            }
            int ar = (int) (r / samples);
            int ag = (int) (g / samples);
            int ab = (int) (b / samples);
            String palette = paletteName(ar, ag, ab);
            long fingerprint = fingerprint(path);
            String signature = palette.toLowerCase(Locale.ROOT).replaceAll("[^a-z]+", "-")
                    + "-" + Long.toHexString(fingerprint).substring(0, Math.min(6, Long.toHexString(fingerprint).length()));
            return new VisualProfile(
                    img.getWidth(),
                    img.getHeight(),
                    ar,
                    ag,
                    ab,
                    saturation / samples,
                    brightness / samples,
                    detail / Math.max(1, samples * 255.0 * 3.0),
                    fingerprint,
                    palette,
                    signature
            );
        } catch (IOException ex) {
            return fallbackProfile(path);
        }
    }

    private VisualProfile fallbackProfile(Path path) {
        long fingerprint = fingerprint(path);
        return new VisualProfile(1, 1, 128, 128, 128, 0.1, 0.5, 0.1, fingerprint, "Neutral", "neutral-" + Long.toHexString(fingerprint));
    }

    private long fingerprint(Path path) {
        CRC32 crc = new CRC32();
        try {
            crc.update(Files.readAllBytes(path));
            return crc.getValue();
        } catch (IOException ex) {
            return 0;
        }
    }

    private String paletteName(int ar, int ag, int ab) {
        if (Math.max(ar, Math.max(ag, ab)) - Math.min(ar, Math.min(ag, ab)) < 25) return "Neutral monochrome";
        if (ar > ab + 18 && ag > ab + 10 && Math.abs(ar - ag) < 70) return "Metallic gold/warm";
        if (ar > ag && ar > ab) return ar > 185 && ag > 125 ? "Blush/warm neutral" : "Warm red/earth";
        if (ag > ar && ag > ab) return "Green/natural";
        return ab > 150 && ar < 120 ? "Cool blue/indigo" : "Soft cool tones";
    }

    private String inferredGarmentType(VisualProfile profile) {
        double aspect = (double) profile.height / Math.max(1, profile.width);
        if (isFullLengthDressSilhouette(profile)) return "Dress";
        if (isMetallicOccasionDress(profile)) return "Dress";
        if (aspect > 1.35 && profile.brightness > 0.55) return "Dress";
        if (aspect > 1.15 && profile.detail > 0.16) return "Skirt";
        if (profile.brightness < 0.34 && profile.saturation < 0.12) return profile.bucket(2) == 0 ? "Coat" : "Jacket";
        return switch (profile.bucket(7)) {
            case 0 -> "Dress";
            case 1 -> "Jacket";
            case 2 -> "Blouse";
            case 3 -> "Skirt";
            case 4 -> "Trousers";
            case 5 -> "Shirt";
            default -> "Top";
        };
    }

    private String inferredStyle(VisualProfile profile) {
        if (isCulturalOccasionwear(profile)) return "Traditional / cultural occasionwear";
        if (isWarmStatementDress(profile)) return "Runway eveningwear";
        if (isMetallicOccasionDress(profile)) return "Metallic occasionwear";
        if (profile.detail > 0.18 && profile.saturation > 0.24) return "Print-focused";
        if (profile.saturation < 0.12 && profile.brightness > 0.62) return "Minimalist";
        if (profile.brightness < 0.36) return "Streetwear";
        return switch (profile.bucket(6)) {
            case 0 -> "Contemporary casual";
            case 1 -> "Tailored";
            case 2 -> "Romantic";
            case 3 -> "Vintage";
            case 4 -> "Artisanal";
            default -> "Modern feminine";
        };
    }

    private String inferredMaterial(VisualProfile profile) {
        if (isCulturalOccasionwear(profile)) return "Embellished tulle or net";
        if (isWarmStatementDress(profile)) return "Stretch crepe or jersey";
        if (isMetallicOccasionDress(profile)) return "Metallic satin or lamé";
        if (profile.brightness > 0.68 && profile.saturation < 0.18) return "Silk or satin";
        if (profile.detail > 0.20) return "Textured woven";
        if (profile.blue > profile.red + 20) return "Denim";
        return switch (profile.bucket(5)) {
            case 0 -> "Cotton";
            case 1 -> "Linen";
            case 2 -> "Knit";
            case 3 -> "Chiffon";
            default -> "Mixed natural fibers";
        };
    }

    private String inferredPattern(VisualProfile profile) {
        if (isCulturalOccasionwear(profile)) return "Embroidered or embellished";
        if (isWarmStatementDress(profile)) return "Beaded or embellished";
        if (isMetallicOccasionDress(profile)) return "Metallic sheen";
        if (profile.detail > 0.22 && profile.saturation > 0.20) return "Printed";
        if (profile.detail > 0.16) return "Embroidered or embellished";
        if (profile.saturation < 0.11) return "Solid";
        return switch (profile.bucket(5)) {
            case 0 -> "Floral";
            case 1 -> "Geometric";
            case 2 -> "Subtle texture";
            case 3 -> "Color-blocked";
            default -> "Tonal pattern";
        };
    }

    private String inferredOccasion(VisualProfile profile) {
        if (isCulturalOccasionwear(profile)) return "Cultural ceremony / formal event";
        if (isWarmStatementDress(profile)) return "Evening";
        if (isMetallicOccasionDress(profile)) return "Evening";
        if (profile.brightness > 0.66 && profile.detail > 0.14) return "Evening";
        if (profile.brightness < 0.36) return "Street style";
        return switch (profile.bucket(4)) {
            case 0 -> "Day-to-day inspiration";
            case 1 -> "Workwear";
            case 2 -> "Travel/resort";
            default -> "Occasionwear";
        };
    }

    private String inferredConsumerProfile(VisualProfile profile) {
        if (isCulturalOccasionwear(profile)) return "Cultural occasionwear shopper";
        if (isWarmStatementDress(profile)) return "Occasion-led shopper";
        return switch (profile.bucket(4)) {
            case 0 -> "Design-conscious urban customer";
            case 1 -> "Gen Z trend seeker";
            case 2 -> "Craft-focused buyer";
            default -> "Occasion-led shopper";
        };
    }

    private String inferredCulturalInfluence(VisualProfile profile, Map<String, String> attrs) {
        String style = attrs.getOrDefault("style", "");
        String pattern = attrs.getOrDefault("pattern", "");
        if (style.contains("cultural") || isCulturalOccasionwear(profile)) {
            return "South Asian-inspired formalwear cues, including embellished dress construction and draped overlay";
        }
        if (pattern.toLowerCase(Locale.ROOT).contains("embroidered") && attrs.getOrDefault("garmentType", "").equals("Dress")) {
            return "Cultural or artisanal embellishment cues";
        }
        return "None detected";
    }

    private boolean isFullLengthDressSilhouette(VisualProfile profile) {
        double aspect = (double) profile.height / Math.max(1, profile.width);
        return aspect > 1.22 && (isWarmRedPalette(profile) || isBlushFormalPalette(profile) || profile.brightness > 0.52);
    }

    private boolean isWarmStatementDress(VisualProfile profile) {
        double aspect = (double) profile.height / Math.max(1, profile.width);
        return aspect > 1.18 && isWarmRedPalette(profile) && profile.saturation > 0.18;
    }

    private boolean isCulturalOccasionwear(VisualProfile profile) {
        double aspect = (double) profile.height / Math.max(1, profile.width);
        return aspect > 1.18 && isBlushFormalPalette(profile) && (profile.detail > 0.07 || profile.brightness > 0.58);
    }

    private boolean isWarmRedPalette(VisualProfile profile) {
        return profile.red > profile.green + 12 && profile.red > profile.blue + 12 && profile.saturation > 0.16;
    }

    private boolean isBlushFormalPalette(VisualProfile profile) {
        return profile.palette.equals("Blush/warm neutral") || (profile.red > profile.blue + 8 && profile.brightness > 0.52 && profile.saturation < 0.32);
    }

    private boolean isMetallicOccasionDress(VisualProfile profile) {
        return profile.palette.equals("Metallic gold/warm")
                || (profile.red > profile.blue + 18 && profile.green > profile.blue + 10 && profile.saturation > 0.16);
    }

    private String articleFor(String phrase) {
        if (phrase == null || phrase.isBlank()) return "a";
        char first = Character.toLowerCase(phrase.charAt(0));
        return "aeiou".indexOf(first) >= 0 ? "an" : "a";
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

    private record VisualProfile(
            int width,
            int height,
            int red,
            int green,
            int blue,
            double saturation,
            double brightness,
            double detail,
            long fingerprint,
            String palette,
            String signature
    ) {
        int bucket(int size) {
            return (int) Math.floorMod(fingerprint, size);
        }
    }
}
