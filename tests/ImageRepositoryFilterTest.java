import com.fashion.model.ImageRecord;
import com.fashion.storage.ImageRepository;
import java.util.Map;

public class ImageRepositoryFilterTest {
    public static void main(String[] args) {
        ImageRepository repo = new ImageRepository();
        repo.save(record("1", "Paris embroidered blouse", "Europe", "France", "Paris", "2026", "05", "Blouse", "Spring"));
        repo.save(record("2", "Tokyo denim street jacket", "Asia", "Japan", "Tokyo", "2025", "11", "Jacket", "Fall"));

        assert repo.search(Map.of("country", "France")).size() == 1 : "country filter";
        assert repo.search(Map.of("year", "2025", "city", "Tokyo")).size() == 1 : "time + city filter";
        assert repo.search(Map.of("garmentType", "Blouse", "search", "embroidered")).size() == 1 : "search + garment filter";
        assert repo.filters().get("city").contains("Paris") : "dynamic city filter generated";
        assert repo.filters().containsKey("trendNotes") : "trend notes filter field generated";
        assert repo.filters().containsKey("designer") : "designer filter field generated";
        assert repo.filters().containsKey("month") : "month filter field generated";
        System.out.println("ImageRepositoryFilterTest passed");
    }

    private static ImageRecord record(String id, String description, String continent, String country, String city,
                                      String year, String month, String garmentType, String season) {
        ImageRecord r = new ImageRecord();
        r.id = id;
        r.fileName = id + ".jpg";
        r.imageUrl = "/uploads/" + id + ".jpg";
        r.designer = "Alison";
        r.createdAt = "2026-05-31T00:00:00Z";
        r.description = description;
        r.attributes.put("continent", continent);
        r.attributes.put("country", country);
        r.attributes.put("city", city);
        r.attributes.put("year", year);
        r.attributes.put("month", month);
        r.attributes.put("garmentType", garmentType);
        r.attributes.put("season", season);
        r.attributes.put("style", "Artisanal");
        r.attributes.put("material", "Linen");
        r.attributes.put("colorPalette", "Warm neutral");
        r.attributes.put("pattern", "Embroidered");
        r.attributes.put("occasion", "Travel/resort");
        r.attributes.put("consumerProfile", "Craft-focused buyer");
        r.attributes.put("trendNotes", "embroidered neckline and artisan market details");
        return r;
    }
}
