package pro.verron.maven.attribution;

import java.nio.file.Path;

/** One detected drift between Javadoc and the registry. */
public record Difference(String key, Kind kind, String expected, String actual, Path source) {

    public enum Kind {
        MISSING_SOURCE,
        MISSING_REGISTRY,
        MISMATCH
    }

    @Override
    public String toString() {
        return kind + " " + key + ": expected " + expected + ", found " + actual;
    }
}
