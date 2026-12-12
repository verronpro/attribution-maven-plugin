package pro.verron.maven.attribution;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.io.IOException;
import java.nio.file.Path;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class AttributionRegistryTest {

    @TempDir
    Path temp;

    @Test
    void writesAndReadsRegistry() throws IOException {
        AttributionRegistry registry = new AttributionRegistry();
        registry.put("demo.Sample", new AttributionEntry(
                List.of("Joseph Verron", "Tom Hombergs"),
                "1.0.0",
                List.of("legacy/Sample.java")
        ));

        Path file = temp.resolve("attribution.xml");
        registry.write(file);

        AttributionRegistry reloaded = AttributionRegistry.read(file);
        assertEquals(1, reloaded.size());
        assertEquals(List.of("Joseph Verron", "Tom Hombergs"), reloaded.get("demo.Sample").authors());
        assertEquals("1.0.0", reloaded.get("demo.Sample").since());
        assertEquals(List.of("legacy/Sample.java"), reloaded.get("demo.Sample").lineage());
    }
}
