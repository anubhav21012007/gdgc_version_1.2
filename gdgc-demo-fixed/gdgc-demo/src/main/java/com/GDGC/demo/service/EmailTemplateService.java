package com.GDGC.demo.service;

import jakarta.annotation.PostConstruct;
import org.springframework.core.io.Resource;
import org.springframework.core.io.support.PathMatchingResourcePatternResolver;
import org.springframework.stereotype.Service;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.time.Year;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Email templates live in src/main/resources/email-templates/*.html.
 * Each file starts with a comment that describes it:
 *
 *   id: welcome
 *   name: Welcome
 *   description: ...
 *   order: 1
 *   subject: Welcome to GDGC, {{name}}!
 *   field: key | Label | type | default text      (type = text, textarea, url, list, otp)
 *
 * In the HTML body:
 *   {{key}}            the value, HTML-escaped
 *   {{{keyHtml}}}      for textarea / list / otp fields: safe pre-built HTML (line breaks, bullets, OTP boxes)
 *   {{#key}} ... {{/key}}   shown only when the value is not empty (e.g. the hero image, the button)
 *   {{name}}           first name of the person receiving the email, {{siteUrl}}, {{year}}
 *   {{fullName}} {{email}} {{department}} {{role}} {{branch}} {{studyYear}} {{section}} {{today}} {{senderName}}
 *                      are taken from the receiver's row in the user table (see RecipientData)
 * Anything typed by a user is escaped, so it cannot inject HTML.
 */
@Service
public class EmailTemplateService {

    public record Field(String key, String label, String type, String def) {
    }

    public record Template(String id, String name, String description, int order,
                           String subject, List<Field> fields, String html) {
    }

    private static final Pattern HEADER = Pattern.compile("^\\s*<!--(.*?)-->\\s*", Pattern.DOTALL);
    private static final Pattern SECTION = Pattern.compile("\\{\\{#(\\w+)}}(.*?)\\{\\{/\\1}}", Pattern.DOTALL);
    private static final Pattern VAR = Pattern.compile("\\{\\{\\{(\\w+)}}}|\\{\\{(\\w+)}}");

    private final Map<String, Template> templates = new LinkedHashMap<>();

    @PostConstruct
    void load() throws IOException {
        Resource[] files = new PathMatchingResourcePatternResolver().getResources("classpath:email-templates/*.html");
        List<Template> list = new ArrayList<>();
        for (Resource r : files) {
            String raw = new String(r.getInputStream().readAllBytes(), StandardCharsets.UTF_8);
            Template t = parse(raw, r.getFilename());
            if (t != null) list.add(t);
        }
        list.sort(Comparator.comparingInt(Template::order));
        for (Template t : list) templates.put(t.id(), t);
    }

    private static Template parse(String raw, String filename) {
        Matcher m = HEADER.matcher(raw);
        if (!m.find()) return null;
        String id = null, name = null, desc = "", subject = "";
        int order = 99;
        List<Field> fields = new ArrayList<>();
        for (String line : m.group(1).split("\n")) {
            int i = line.indexOf(':');
            if (i < 0) continue;
            String k = line.substring(0, i).trim();
            String v = line.substring(i + 1).trim();
            switch (k) {
                case "id" -> id = v;
                case "name" -> name = v;
                case "description" -> desc = v;
                case "subject" -> subject = v;
                case "order" -> {
                    try {
                        order = Integer.parseInt(v);
                    } catch (NumberFormatException ignored) {
                    }
                }
                case "field" -> {
                    String[] p = v.split("\\s*\\|\\s*", 4);
                    if (p.length >= 3) {
                        fields.add(new Field(p[0], p[1], p[2], p.length > 3 ? p[3].replace("\\n", "\n") : ""));
                    }
                }
                default -> {
                }
            }
        }
        if (id == null || name == null) {
            throw new IllegalStateException("Email template " + filename + " is missing id or name");
        }
        return new Template(id, name, desc, order, subject, fields, raw.substring(m.end()));
    }

    // ------------------------------------------------------------------ public API

    /** What the dashboard needs to draw the template picker and the edit form. */
    public List<Map<String, Object>> catalog() {
        List<Map<String, Object>> out = new ArrayList<>();
        for (Template t : templates.values()) {
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("id", t.id());
            m.put("name", t.name());
            m.put("description", t.description());
            m.put("subject", t.subject());
            List<Map<String, Object>> fs = new ArrayList<>();
            for (Field f : t.fields()) {
                Map<String, Object> fm = new LinkedHashMap<>();
                fm.put("key", f.key());
                fm.put("label", f.label());
                fm.put("type", f.type());
                fm.put("default", f.def());
                fs.add(fm);
            }
            m.put("fields", fs);
            out.add(m);
        }
        return out;
    }

    public Template get(String id) {
        Template t = id == null ? null : templates.get(id);
        if (t == null) throw new IllegalArgumentException("Unknown email template");
        return t;
    }

    /** Checks the values that become links, so a template can never carry a javascript: URL. */
    public void validate(Template t, Map<String, String> values) {
        if (values == null) return;
        for (Field f : t.fields()) {
            if (!f.type().equals("url")) continue;
            String v = values.get(f.key());
            if (v == null || v.isBlank()) continue;
            String low = v.trim().toLowerCase();
            if (!low.startsWith("http://") && !low.startsWith("https://")) {
                throw new IllegalArgumentException(f.label() + " must start with http:// or https://");
            }
        }
    }

    /** Old signature, still works: only {{name}} and {{siteUrl}} are filled. */
    public String subjectFor(Template t, String override, String firstName, String siteUrl) {
        return subjectFor(t, override, Map.of("name", firstName == null ? "there" : firstName), siteUrl);
    }

    /** Same, and {{eventName}}-style template fields typed by the sender can be used in the subject too. */
    public String subjectFor(Template t, String override, Map<String, String> person, String siteUrl,
                             Map<String, String> given) {
        String s = override == null || override.isBlank() ? t.subject() : override;
        for (Field f : t.fields()) {
            String val = given != null && given.get(f.key()) != null ? given.get(f.key()) : f.def();
            s = s.replace("{{" + f.key() + "}}", personalize(val == null ? "" : val, person, siteUrl).trim());
        }
        return clean(personalize(s, person, siteUrl)).replace("\r", " ").replace("\n", " ");
    }

    /** {{name}}, {{department}}, ... are filled from {@code person} (see RecipientData). */
    public String subjectFor(Template t, String override, Map<String, String> person, String siteUrl) {
        String s = override == null || override.isBlank() ? t.subject() : override;
        return clean(personalize(s, person, siteUrl)).replace("\r", " ").replace("\n", " ");
    }

    /** Old signature, still works: only {{name}} and {{siteUrl}} are filled. */
    public String render(Template t, Map<String, String> given, String firstName, String siteUrl) {
        return render(t, given, Map.of("name", firstName == null ? "there" : firstName), siteUrl);
    }

    public String render(Template t, Map<String, String> given, Map<String, String> person, String siteUrl) {
        // 1. defaults, overridden by what the sender typed
        Map<String, String> v = new LinkedHashMap<>();
        for (Field f : t.fields()) {
            String val = given != null && given.containsKey(f.key()) && given.get(f.key()) != null
                    ? given.get(f.key()) : f.def();
            if (f.type().equals("url") && (val == null || val.isBlank()) && f.key().endsWith("Url") && !f.key().equals("imageUrl")) {
                val = siteUrl;
            }
            v.put(f.key(), personalize(val == null ? "" : val, person, siteUrl).trim());
        }
        // a field may mention another field, e.g. preheader "{{eventName}} on {{date}}"
        Map<String, String> typed = new LinkedHashMap<>(v);
        for (Field f : t.fields()) {
            String val = v.get(f.key());
            for (Field g : t.fields()) {
                if (g != f) val = val.replace("{{" + g.key() + "}}", typed.get(g.key()));
            }
            v.put(f.key(), val);
        }
        if (person != null) person.forEach((k, val) -> v.putIfAbsent(k, val == null ? "" : val));
        v.put("name", person == null || person.get("name") == null ? "there" : person.get("name"));
        v.put("siteUrl", siteUrl == null ? "" : siteUrl);
        v.put("year", String.valueOf(Year.now().getValue()));

        // 2. safe HTML for the multi-line / list / otp fields
        Map<String, String> raw = new LinkedHashMap<>();
        for (Field f : t.fields()) {
            String val = v.get(f.key());
            switch (f.type()) {
                case "textarea" -> raw.put(f.key() + "Html", esc(val).replace("\r", "").replace("\n", "<br>"));
                case "list" -> raw.put(f.key() + "Html", listHtml(val));
                case "otp" -> raw.put(f.key() + "Html", otpHtml(val));
                default -> {
                }
            }
        }

        // 3. {{#key}}...{{/key}} sections
        String html = t.html();
        Matcher sm = SECTION.matcher(html);
        StringBuilder sb = new StringBuilder();
        while (sm.find()) {
            String val = v.get(sm.group(1));
            sm.appendReplacement(sb, Matcher.quoteReplacement(val != null && !val.isBlank() ? sm.group(2) : ""));
        }
        sm.appendTail(sb);

        // 4. variables, in ONE pass so typed text is never searched for placeholders again
        Matcher vm = VAR.matcher(sb.toString());
        StringBuilder out = new StringBuilder();
        while (vm.find()) {
            String rep;
            if (vm.group(1) != null) rep = raw.getOrDefault(vm.group(1), "");
            else rep = esc(v.getOrDefault(vm.group(2), ""));
            vm.appendReplacement(out, Matcher.quoteReplacement(rep));
        }
        vm.appendTail(out);
        return out.toString();
    }

    // ------------------------------------------------------------------ helpers

    /** Replaces {{name}}, {{department}}, {{siteUrl}} ... inside typed text and subjects. Unknown ones stay as typed. */
    private static String personalize(String s, Map<String, String> person, String siteUrl) {
        String out = s;
        if (person != null) {
            for (Map.Entry<String, String> e : person.entrySet()) {
                out = out.replace("{{" + e.getKey() + "}}", e.getValue() == null ? "" : e.getValue());
            }
        }
        if (person == null || !person.containsKey("name")) out = out.replace("{{name}}", "there");
        out = out.replace("{{siteUrl}}", siteUrl == null ? "" : siteUrl);
        return out.replace("{{year}}", String.valueOf(Year.now().getValue()));
    }

    private static String clean(String s) {
        return s == null ? "" : s.trim();
    }

    static String esc(String s) {
        if (s == null) return "";
        return s.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;")
                .replace("\"", "&quot;").replace("'", "&#39;");
    }

    private static String listHtml(String val) {
        StringBuilder sb = new StringBuilder();
        for (String line : val.split("\n")) {
            String l = line.trim();
            if (l.isEmpty()) continue;
            sb.append("<tr><td width=\"26\" valign=\"top\" style=\"color:#e11d2e;font-size:16px;line-height:24px;font-weight:bold;\">&#9656;</td>")
                    .append("<td style=\"font-size:15px;line-height:24px;padding-bottom:6px;\">")
                    .append(esc(l)).append("</td></tr>");
        }
        return sb.toString();
    }

    private static String otpHtml(String val) {
        StringBuilder sb = new StringBuilder();
        for (char c : val.replaceAll("\\s", "").toCharArray()) {
            sb.append("<td width=\"44\" height=\"52\" align=\"center\" style=\"background:#eef0f8;border:1px solid #d5d9ea;border-radius:10px;")
                    .append("font-size:26px;font-weight:bold;color:#0b1020;font-family:Arial,sans-serif;\">")
                    .append(esc(String.valueOf(c))).append("</td><td width=\"8\"></td>");
        }
        return sb.toString();
    }
}
