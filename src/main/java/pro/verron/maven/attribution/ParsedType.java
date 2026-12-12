package pro.verron.maven.attribution;

import java.nio.file.Path;
import java.util.List;

/** A Javadoc block immediately preceding a Java type declaration. */
record ParsedType(
        String key,
        Path source,
        int blockStart,
        int blockEnd,
        List<String> authors,
        String since,
        boolean markdown,
        String indent,
        List<String> block
) {
    ParsedType {
        authors = List.copyOf(authors);
        block = List.copyOf(block);
    }

    boolean hasAttribution() {
        return !authors.isEmpty() || since != null && !since.isBlank();
    }
}
