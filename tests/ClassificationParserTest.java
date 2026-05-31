import com.fashion.classifier.ClassificationParser;
import com.fashion.model.ClassificationResult;

public class ClassificationParserTest {
    public static void main(String[] args) {
        String modelOutput = """
                Description: Embroidered neckline on a linen resort blouse.
                Garment Type: Blouse
                Style: Artisan resort
                Material: Linen
                Occasion: Travel/resort
                Location Context: artisan market
                """;
        ClassificationResult result = new ClassificationParser().parse(modelOutput);
        assert result.description().contains("Embroidered neckline") : "description parsed";
        assert result.attributes().get("garmentType").equals("Blouse") : "garment type parsed";
        assert result.attributes().get("locationContext").equals("artisan market") : "location context parsed";
        System.out.println("ClassificationParserTest passed");
    }
}
