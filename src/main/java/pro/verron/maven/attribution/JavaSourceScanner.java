package pro.verron.maven.attribution;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Deque;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Lightweight scanner for Javadoc attribution blocks in Java sources. */
final class JavaSourceScanner {

    private static final Pattern PACKAGE = Pattern.compile("^\\s*package\\s+([\\w.]+)\\s*;");
    private static final Pattern TYPE = Pattern.compile("(?:@interface|class|interface|enum|record)\\s+([A-Za-z_$][\\w$]*)");
    private static final Pattern AUTHOR = Pattern.compile("^@author\\s+(.+?)\\s*$");
    private static final Pattern SINCE = Pattern.compile("^@since\\s+(\\S+)");
    private static final Pattern TAG = Pattern.compile("^@(?:author|since)\\b");

    private JavaSourceScanner() {
    }

    static List<ParsedType> scan(Path file) throws IOException {
        List<String> lines = Files.readAllLines(file, StandardCharsets.UTF_8);
        String packageName = packageName(lines);
        List<ParsedType> result = new ArrayList<>();
        Deque<Frame> stack = new ArrayDeque<>();
        int depth = 0;
        int i = 0;

        while (i < lines.size()) {
            String line = lines.get(i);
            if (isJavadocStart(line)) {
                int end = blockEnd(lines, i);
                int declaration = declarationAfter(lines, end + 1);
                String typeName = declaration >= 0 ? typeName(lines.get(declaration)) : null;
                if (typeName != null) {
                    List<String> block = new ArrayList<>(lines.subList(i, end + 1));
                    String key = qualify(packageName, stack, typeName);
                    result.add(new ParsedType(
                            key,
                            file.toAbsolutePath().normalize(),
                            i,
                            end,
                            authors(block),
                            since(block),
                            line.trim().startsWith("///"),
                            leadingWhitespace(line),
                            block
                    ));

                    for (int j = end + 1; j <= declaration; j++) {
                        String code = lines.get(j);
                        String nested = typeName(code);
                        depth = updateDepth(depth, code);
                        popFrames(stack, depth);
                        if (nested != null) {
                            pushFrame(stack, nested, depth, code);
                        }
                    }
                    i = declaration + 1;
                    continue;
                }
                i = end + 1;
                continue;
            }

            String typeName = typeName(line);
            depth = updateDepth(depth, line);
            popFrames(stack, depth);
            if (typeName != null) {
                pushFrame(stack, typeName, depth, line);
            }
            i++;
        }
        return result;
    }

    static List<String> rewrite(List<String> block, List<String> authors, String since) {
        List<String> result = new ArrayList<>();
        for (String line : block) {
            String rewritten = withoutTag(line);
            if (rewritten != null) {
                result.add(rewritten);
            }
        }

        String indent = block.isEmpty() ? "" : leadingWhitespace(block.getFirst());
        boolean markdown = !block.isEmpty() && block.getFirst().trim().startsWith("///");
        List<String> additions = new ArrayList<>();
        authors.forEach(author -> additions.add(markdown
                ? indent + "/// @author " + author
                : indent + " * @author " + author));
        if (since != null && !since.isBlank()) {
            additions.add(markdown
                    ? indent + "/// @since " + since
                    : indent + " * @since " + since);
        }

        if (additions.isEmpty()) {
            return result;
        }
        if (markdown) {
            result.addAll(additions);
            return result;
        }

        int insertAt = result.size();
        for (int i = result.size() - 1; i >= 0; i--) {
            if (result.get(i).trim().startsWith("*/")) {
                insertAt = i;
                break;
            }
        }
        result.addAll(insertAt, additions);
        return result;
    }

    private static String withoutTag(String line) {
        String stripped = strip(line);
        if (!TAG.matcher(stripped).find()) {
            return line;
        }
        return line.trim().startsWith("/**") ? leadingWhitespace(line) + "/**" : null;
    }

    private static String packageName(List<String> lines) {
        for (String line : lines) {
            Matcher matcher = PACKAGE.matcher(line);
            if (matcher.find()) {
                return matcher.group(1);
            }
        }
        return "";
    }

    private static boolean isJavadocStart(String line) {
        String trimmed = line.trim();
        return trimmed.startsWith("///") || trimmed.startsWith("/**");
    }

    private static int blockEnd(List<String> lines, int start) {
        if (lines.get(start).trim().startsWith("///")) {
            int end = start;
            while (end + 1 < lines.size() && lines.get(end + 1).trim().startsWith("///")) {
                end++;
            }
            return end;
        }
        for (int i = start; i < lines.size(); i++) {
            if (lines.get(i).contains("*/")) {
                return i;
            }
        }
        return lines.size() - 1;
    }

    private static int declarationAfter(List<String> lines, int start) {
        for (int i = start; i < Math.min(lines.size(), start + 12); i++) {
            String trimmed = lines.get(i).trim();
            if (trimmed.isEmpty()) {
                continue;
            }
            if (typeName(lines.get(i)) != null) {
                return i;
            }
            if (trimmed.startsWith("@") && !trimmed.startsWith("@interface")) {
                continue;
            }
            return -1;
        }
        return -1;
    }

    private static String typeName(String line) {
        Matcher matcher = TYPE.matcher(line);
        return matcher.find() ? matcher.group(1) : null;
    }

    private static String qualify(String packageName, Deque<Frame> stack, String typeName) {
        List<String> names = new ArrayList<>();
        stack.forEach(frame -> names.add(frame.name()));
        Collections.reverse(names);
        names.add(typeName);
        String binaryName = String.join("$", names);
        return packageName.isEmpty() ? binaryName : packageName + "." + binaryName;
    }

    private static List<String> authors(List<String> block) {
        List<String> authors = new ArrayList<>();
        for (String line : block) {
            Matcher matcher = AUTHOR.matcher(strip(line));
            if (matcher.find()) {
                authors.add(matcher.group(1).trim());
            }
        }
        return authors;
    }

    private static String since(List<String> block) {
        for (String line : block) {
            Matcher matcher = SINCE.matcher(strip(line));
            if (matcher.find()) {
                return matcher.group(1);
            }
        }
        return null;
    }

    private static String strip(String line) {
        String trimmed = line.trim();
        if (trimmed.startsWith("///")) {
            return trimmed.substring(3).trim();
        }
        if (trimmed.startsWith("/**")) {
            return trimmed.substring(3).trim();
        }
        if (trimmed.startsWith("*/")) {
            return trimmed.substring(2).trim();
        }
        if (trimmed.startsWith("*")) {
            return trimmed.substring(1).trim();
        }
        return trimmed;
    }

    private static String leadingWhitespace(String line) {
        int i = 0;
        while (i < line.length() && Character.isWhitespace(line.charAt(i))) {
            i++;
        }
        return line.substring(0, i);
    }

    private static int updateDepth(int depth, String line) {
        int[] braces = countBraces(line);
        return Math.max(0, depth + braces[0] - braces[1]);
    }

    private static int[] countBraces(String line) {
        int open = 0;
        int close = 0;
        char quote = 0;
        for (int i = 0; i < line.length(); i++) {
            char c = line.charAt(i);
            if (quote != 0) {
                if (c == '\\') {
                    i++;
                } else if (c == quote) {
                    quote = 0;
                }
                continue;
            }
            if (c == '"' || c == '\'') {
                quote = c;
            } else if (c == '{') {
                open++;
            } else if (c == '}') {
                close++;
            }
        }
        return new int[]{open, close};
    }

    private static void popFrames(Deque<Frame> stack, int depth) {
        while (!stack.isEmpty() && depth < stack.peek().bodyDepth()) {
            stack.pop();
        }
    }

    private static void pushFrame(Deque<Frame> stack, String typeName, int depth, String line) {
        int bodyDepth = line.contains("{") ? depth : depth + 1;
        stack.push(new Frame(typeName, bodyDepth));
    }

    private record Frame(String name, int bodyDepth) {
    }
}
