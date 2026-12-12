package pro.verron.maven.attribution;

import javax.xml.XMLConstants;
import javax.xml.parsers.DocumentBuilder;
import javax.xml.parsers.DocumentBuilderFactory;
import javax.xml.transform.OutputKeys;
import javax.xml.transform.Transformer;
import javax.xml.transform.TransformerFactory;
import javax.xml.transform.dom.DOMSource;
import javax.xml.transform.stream.StreamResult;
import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Stream;
import org.w3c.dom.Document;
import org.w3c.dom.Element;
import org.w3c.dom.Node;
import org.w3c.dom.NodeList;
import org.xml.sax.SAXException;

/** Reads and writes the attribution registry XML file. */
public final class AttributionRegistry {

    private final Map<String, AttributionEntry> entries = new LinkedHashMap<>();

    public Map<String, AttributionEntry> entries() {
        return Map.copyOf(entries);
    }

    public AttributionEntry get(String key) {
        return entries.get(key);
    }

    public AttributionEntry put(String key, AttributionEntry entry) {
        return entries.put(key, entry);
    }

    public int size() {
        return entries.size();
    }

    public static AttributionRegistry read(Path path) throws IOException {
        if (!Files.exists(path)) {
            return new AttributionRegistry();
        }
        try (InputStream stream = Files.newInputStream(path)) {
            DocumentBuilderFactory factory = DocumentBuilderFactory.newInstance();
            factory.setFeature(XMLConstants.FEATURE_SECURE_PROCESSING, true);
            factory.setExpandEntityReferences(false);
            factory.setFeature("http://apache.org/xml/features/disallow-doctype-decl", true);
            DocumentBuilder builder = factory.newDocumentBuilder();
            Document document = builder.parse(stream);
            document.getDocumentElement().normalize();

            AttributionRegistry registry = new AttributionRegistry();
            NodeList nodes = document.getElementsByTagName("entry");
            for (int i = 0; i < nodes.getLength(); i++) {
                Element element = (Element) nodes.item(i);
                String key = element.getAttribute("key").trim();
                if (key.isEmpty()) {
                    throw new IOException("Attribution entry without key in " + path);
                }
                List<String> authors = children(element, "author");
                List<String> lineage = children(element, "lineage");
                String since = firstChild(element, "since");
                registry.put(key, new AttributionEntry(authors, since, lineage));
            }
            return registry;
        } catch (SAXException | javax.xml.parsers.ParserConfigurationException e) {
            throw new IOException("Cannot parse attribution registry " + path, e);
        }
    }

    public void write(Path path) throws IOException {
        Path parent = path.toAbsolutePath().getParent();
        if (parent != null) {
            Files.createDirectories(parent);
        }
        try {
            DocumentBuilderFactory factory = DocumentBuilderFactory.newInstance();
            factory.setFeature(XMLConstants.FEATURE_SECURE_PROCESSING, true);
            DocumentBuilder builder = factory.newDocumentBuilder();
            Document document = builder.newDocument();
            Element root = document.createElement("attribution");
            document.appendChild(root);

            entries.forEach((key, entry) -> {
                Element element = document.createElement("entry");
                element.setAttribute("key", key);
                entry.authors().forEach(author -> append(document, element, "author", author));
                if (entry.since() != null && !entry.since().isBlank()) {
                    append(document, element, "since", entry.since());
                }
                entry.lineage().forEach(pathValue -> append(document, element, "lineage", pathValue));
                root.appendChild(element);
            });

            TransformerFactory transformerFactory = TransformerFactory.newInstance();
            transformerFactory.setFeature(XMLConstants.FEATURE_SECURE_PROCESSING, true);
            Transformer transformer = transformerFactory.newTransformer();
            transformer.setOutputProperty(OutputKeys.INDENT, "yes");
            transformer.setOutputProperty(OutputKeys.ENCODING, "UTF-8");
            transformer.setOutputProperty("{http://xml.apache.org/xslt}indent-amount", "2");
            try (var output = Files.newOutputStream(path)) {
                transformer.transform(new DOMSource(document), new StreamResult(output));
            }
        } catch (javax.xml.parsers.ParserConfigurationException | javax.xml.transform.TransformerException e) {
            throw new IOException("Cannot write attribution registry " + path, e);
        }
    }

    private static void append(Document document, Element parent, String tag, String value) {
        Element element = document.createElement(tag);
        element.setTextContent(value);
        parent.appendChild(element);
    }

    private static List<String> children(Element parent, String tag) {
        NodeList nodes = parent.getElementsByTagName(tag);
        List<String> values = new ArrayList<>();
        for (int i = 0; i < nodes.getLength(); i++) {
            Node node = nodes.item(i);
            if (node.getParentNode() == parent) {
                values.add(node.getTextContent().trim());
            }
        }
        return values;
    }

    private static String firstChild(Element parent, String tag) {
        return children(parent, tag).stream().findFirst().orElse(null);
    }

    /** Convenience stream over all source files below a root. */
    public static Stream<Path> javaFiles(Path root) throws IOException {
        if (!Files.exists(root)) {
            return Stream.empty();
        }
        return Files.walk(root).filter(path -> path.toString().endsWith(".java"));
    }
}
