package pro.verron.maven.attribution;

import java.util.List;

/**
 * Curated attribution data for one type.
 *
 * @param authors the authors, in the order they should appear in Javadoc
 * @param since   the introduction version
 * @param lineage reconstructed predecessor source paths, informational only
 */
public record AttributionEntry(List<String> authors, String since, List<String> lineage) {

    public AttributionEntry {
        authors = authors == null ? List.of() : List.copyOf(authors);
        lineage = lineage == null ? List.of() : List.copyOf(lineage);
    }

    public static AttributionEntry of(List<String> authors, String since) {
        return new AttributionEntry(authors, since, List.of());
    }

    public boolean hasAttribution() {
        return !authors.isEmpty() || since != null && !since.isBlank();
    }
}
