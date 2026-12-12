package pro.verron.maven.attribution;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class AttributionEngineTest {

    @TempDir
    Path temp;

    private Path sourceRoot;
    private Path sourceFile;

    @BeforeEach
    void setUp() throws IOException {
        sourceRoot = temp.resolve("src/main/java");
        Files.createDirectories(sourceRoot.resolve("demo"));
        sourceFile = sourceRoot.resolve("demo/Sample.java");
        Files.writeString(sourceFile, """
                package demo;

                /// @author Old Author
                /// @since 0.9
                public class Sample {
                    /// @author Nested Author
                    /// @since 0.8
                    public static class Inner {
                    }
                }

                /**
                 * A classic Javadoc block.
                 *
                 * @author Classic Author
                 * @since 0.5
                 */
                class Classic {
                }
                """, StandardCharsets.UTF_8);
    }

    @Test
    void bootstrapsMarkdownAndClassicJavadoc() throws IOException {
        Path registryFile = temp.resolve("attribution.xml");

        int count = AttributionEngine.bootstrap(List.of(sourceRoot), registryFile);

        AttributionRegistry registry = AttributionRegistry.read(registryFile);
        assertEquals(3, count);
        assertEquals(List.of("Old Author"), registry.get("demo.Sample").authors());
        assertEquals("0.9", registry.get("demo.Sample").since());
        assertEquals(List.of("Nested Author"), registry.get("demo.Sample$Inner").authors());
        assertEquals("0.8", registry.get("demo.Sample$Inner").since());
        assertEquals(List.of("Classic Author"), registry.get("demo.Classic").authors());
        assertEquals("0.5", registry.get("demo.Classic").since());
    }

    @Test
    void checksDriftAgainstRegistry() throws IOException {
        AttributionRegistry registry = new AttributionRegistry();
        registry.put("demo.Sample", AttributionEntry.of(List.of("New Author"), "1.0.0"));
        registry.put("demo.Classic", AttributionEntry.of(List.of("Classic Author"), "0.5"));

        List<Difference> differences = AttributionEngine.check(List.of(sourceRoot), registry);

        assertEquals(2, differences.size());
        assertTrue(differences.stream().anyMatch(d -> d.kind() == Difference.Kind.MISMATCH
                && d.key().equals("demo.Sample")));
        assertTrue(differences.stream().anyMatch(d -> d.kind() == Difference.Kind.MISSING_REGISTRY
                && d.key().equals("demo.Sample$Inner")));
    }

    @Test
    void appliesRegistryToJavadoc() throws IOException {
        AttributionRegistry registry = new AttributionRegistry();
        registry.put("demo.Sample", AttributionEntry.of(List.of("New Author"), "1.0.0"));
        registry.put("demo.Sample$Inner", AttributionEntry.of(List.of("New Nested"), "1.1.0"));
        registry.put("demo.Classic", AttributionEntry.of(List.of("New Classic"), "1.2.0"));

        List<Path> changed = AttributionEngine.apply(List.of(sourceRoot), registry);

        assertEquals(List.of(sourceFile.toAbsolutePath().normalize()), changed);
        String content = Files.readString(sourceFile, StandardCharsets.UTF_8);
        assertTrue(content.contains("/// @author New Author"));
        assertTrue(content.contains("/// @since 1.0.0"));
        assertTrue(content.contains("/// @author New Nested"));
        assertTrue(content.contains(" * @author New Classic"));
        assertFalse(content.contains("Old Author"));
        assertFalse(content.contains("Classic Author"));
    }
}
