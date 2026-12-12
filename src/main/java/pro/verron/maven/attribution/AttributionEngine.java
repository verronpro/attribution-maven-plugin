package pro.verron.maven.attribution;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

/** Core operations shared by the Maven goals. */
public final class AttributionEngine {

    private AttributionEngine() {
    }

    /** Creates a registry from the attributions currently present in Javadoc. */
    public static int bootstrap(List<Path> roots, Path registryFile) throws IOException {
        AttributionRegistry previous = AttributionRegistry.read(registryFile);
        AttributionRegistry registry = new AttributionRegistry();
        for (ParsedType type : parsedTypes(roots)) {
            if (type.hasAttribution()) {
                AttributionEntry old = previous.get(type.key());
                List<String> lineage = old == null ? List.of() : old.lineage();
                registry.put(type.key(), new AttributionEntry(type.authors(), type.since(), lineage));
            }
        }
        registry.write(registryFile);
        return registry.size();
    }

    /** Compares Javadoc with the registry. */
    public static List<Difference> check(List<Path> roots, AttributionRegistry registry) throws IOException {
        List<Difference> differences = new ArrayList<>();
        Map<String, ParsedType> byKey = new LinkedHashMap<>();
        for (ParsedType type : parsedTypes(roots)) {
            byKey.put(type.key(), type);
        }

        registry.entries().forEach((key, entry) -> {
            ParsedType type = byKey.get(key);
            if (type == null) {
                differences.add(new Difference(
                        key,
                        Difference.Kind.MISSING_SOURCE,
                        describe(entry),
                        "no Javadoc block for this type",
                        null
                ));
            } else if (!type.authors().equals(entry.authors()) || !Objects.equals(type.since(), entry.since())) {
                differences.add(new Difference(
                        key,
                        Difference.Kind.MISMATCH,
                        describe(entry),
                        describe(type.authors(), type.since()),
                        type.source()
                ));
            }
        });

        byKey.values().stream()
                .filter(ParsedType::hasAttribution)
                .filter(type -> registry.get(type.key()) == null)
                .forEach(type -> differences.add(new Difference(
                        type.key(),
                        Difference.Kind.MISSING_REGISTRY,
                        "an entry in the registry",
                        describe(type.authors(), type.since()),
                        type.source()
                )));

        return differences;
    }

    /** Rewrites Javadoc attributions to match the registry. */
    public static List<Path> apply(List<Path> roots, AttributionRegistry registry) throws IOException {
        Map<Path, List<ParsedType>> byFile = new LinkedHashMap<>();
        for (ParsedType type : parsedTypes(roots)) {
            AttributionEntry entry = registry.get(type.key());
            if (entry != null) {
                byFile.computeIfAbsent(type.source(), ignored -> new ArrayList<>()).add(type);
            }
        }

        List<Path> changed = new ArrayList<>();
        for (Map.Entry<Path, List<ParsedType>> fileEntry : byFile.entrySet()) {
            Path file = fileEntry.getKey();
            List<String> lines = new ArrayList<>(Files.readAllLines(file, StandardCharsets.UTF_8));
            List<Edit> edits = fileEntry.getValue().stream()
                    .map(type -> new Edit(
                            type.blockStart(),
                            type.blockEnd(),
                            JavaSourceScanner.rewrite(type.block(), registry.get(type.key()).authors(), registry.get(type.key()).since())
                    ))
                    .sorted(Comparator.comparingInt(Edit::start).reversed())
                    .toList();

            boolean fileChanged = false;
            for (Edit edit : edits) {
                List<String> current = lines.subList(edit.start(), edit.end() + 1);
                if (!current.equals(edit.replacement())) {
                    current.clear();
                    current.addAll(edit.replacement());
                    fileChanged = true;
                }
            }
            if (fileChanged) {
                Files.write(file, lines, StandardCharsets.UTF_8);
                changed.add(file);
            }
        }
        return changed;
    }

    private static List<ParsedType> parsedTypes(List<Path> roots) throws IOException {
        List<ParsedType> types = new ArrayList<>();
        for (Path root : roots) {
            try (var stream = AttributionRegistry.javaFiles(root)) {
                for (Path file : stream.toList()) {
                    types.addAll(JavaSourceScanner.scan(file));
                }
            }
        }
        return types;
    }

    private static String describe(AttributionEntry entry) {
        return describe(entry.authors(), entry.since());
    }

    private static String describe(List<String> authors, String since) {
        return "authors=" + authors + ", since=" + since;
    }

    private record Edit(int start, int end, List<String> replacement) {
    }
}
