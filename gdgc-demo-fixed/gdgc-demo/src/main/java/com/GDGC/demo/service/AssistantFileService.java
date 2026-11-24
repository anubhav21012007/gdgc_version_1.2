package com.GDGC.demo.service;

import com.GDGC.demo.entity.AssistantFile;
import com.GDGC.demo.repo.AssistantFileRepository;
import org.springframework.stereotype.Service;

import javax.xml.XMLConstants;
import javax.xml.parsers.DocumentBuilderFactory;
import java.io.ByteArrayInputStream;
import java.nio.charset.StandardCharsets;
import java.util.Optional;

/**
 * Stores and validates the two training files of the dashboard assistant.
 * Who may call this is decided in the controller (admin only for writes).
 */
@Service
public class AssistantFileService {

    public static final int MAX_CHARS = 2_000_000;

    private final AssistantFileRepository repo;

    public AssistantFileService(AssistantFileRepository repo) { this.repo = repo; }

    /** "intents" -> root element &lt;assistant&gt;, "knowledge" -> root element &lt;knowledge&gt;, anything else -> null. */
    public static String rootFor(String name) {
        if ("intents".equals(name)) return "assistant";
        if ("knowledge".equals(name)) return "knowledge";
        return null;
    }

    public Optional<String> read(String name) {
        if (rootFor(name) == null) return Optional.empty();
        return repo.findById(name).map(AssistantFile::getContent);
    }

    /**
     * Validates and saves a file.
     * @return null when saved, otherwise the reason it was rejected (shown to the admin).
     */
    public String save(String name, String xml, String user) {
        String root = rootFor(name);
        if (root == null) return "name must be intents or knowledge";
        if (xml == null || xml.isBlank()) return "file is empty";
        if (xml.length() > MAX_CHARS) return "file too large (max 2 MB)";
        String problem = validate(xml, root);
        if (problem != null) return problem;
        AssistantFile row = repo.findById(name).orElse(null);
        if (row == null) repo.save(new AssistantFile(name, xml, user));
        else { row.update(xml, user); repo.save(row); }
        return null;
    }

    public boolean delete(String name) {
        if (rootFor(name) == null || !repo.existsById(name)) return false;
        repo.deleteById(name);
        return true;
    }

    /** Safe XML check: no DOCTYPE / external entities, and the root element must match. */
    public static String validate(String xml, String expectedRoot) {
        try {
            DocumentBuilderFactory f = DocumentBuilderFactory.newInstance();
            f.setFeature(XMLConstants.FEATURE_SECURE_PROCESSING, true);
            f.setFeature("http://apache.org/xml/features/disallow-doctype-decl", true);
            f.setXIncludeAware(false);
            f.setExpandEntityReferences(false);
            String root = f.newDocumentBuilder()
                    .parse(new ByteArrayInputStream(xml.getBytes(StandardCharsets.UTF_8)))
                    .getDocumentElement().getTagName();
            return root.equals(expectedRoot) ? null : "root element must be <" + expectedRoot + ">";
        } catch (Exception e) {
            return "not valid XML";
        }
    }
}
