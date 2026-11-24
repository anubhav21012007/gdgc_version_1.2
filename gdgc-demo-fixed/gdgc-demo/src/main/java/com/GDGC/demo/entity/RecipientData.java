package com.GDGC.demo.service;

import java.lang.reflect.Method;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;

/**
 * The data that fills the {{placeholders}} of an email for ONE receiver, taken from the user table.
 *
 *   {{name}}        first name            {{fullName}}   full name
 *   {{email}}       e-mail address        {{department}} department name
 *   {{role}}        Admin / Head / ...    {{branch}}     branch
 *   {{studyYear}}   year of study         {{section}}    section
 *   {{today}}       date of sending       {{senderName}} who pressed Send     {{year}}  current year   {{siteUrl}}
 *
 * Values are read with reflection (getFullName(), getBranch(), ...), so a field your User class does not have is
 * simply empty instead of breaking the build. Passwords, usernames and OTPs are NEVER available as placeholders.
 */
public final class RecipientData {

    private RecipientData() {
    }

    public static Map<String, String> of(Object user, String departmentName, String senderName) {
        Map<String, String> m = new LinkedHashMap<>();
        String full = first(get(user, "getFullName"), get(user, "getName"), get(user, "getDisplayName"));
        if (full.isBlank()) full = "there";
        full = full.trim();
        int sp = full.indexOf(' ');
        m.put("name", sp > 0 ? full.substring(0, sp) : full);
        m.put("fullName", full);
        m.put("email", get(user, "getEmail"));
        m.put("department", departmentName == null ? "" : departmentName);
        m.put("role", pretty(first(get(user, "getRole"), get(user, "getRoles"))));
        m.put("branch", get(user, "getBranch"));
        m.put("studyYear", first(get(user, "getStudyYear"), get(user, "getYear")));
        m.put("section", get(user, "getSection"));
        m.put("today", LocalDate.now().format(DateTimeFormatter.ofPattern("d MMM yyyy", Locale.ENGLISH)));
        m.put("senderName", senderName == null ? "" : senderName);
        return m;
    }

    // ------------------------------------------------------------ helpers

    private static String get(Object o, String getter) {
        if (o == null) return "";
        try {
            Method g = o.getClass().getMethod(getter);
            Object v = g.invoke(o);
            if (v == null) return "";
            if (v instanceof Collection<?> c) {
                StringBuilder sb = new StringBuilder();
                for (Object x : c) sb.append(sb.length() == 0 ? "" : ", ").append(x);
                return sb.toString();
            }
            return String.valueOf(v).trim();
        } catch (ReflectiveOperationException | RuntimeException e) {
            return "";
        }
    }

    private static String first(String... values) {
        for (String v : values) if (v != null && !v.isBlank()) return v;
        return "";
    }

    /** CO_HEAD -> "Co Head", ADMIN -> "Admin" */
    private static String pretty(String s) {
        if (s == null || s.isBlank()) return "";
        StringBuilder sb = new StringBuilder();
        for (String part : s.replace('_', ' ').toLowerCase(Locale.ENGLISH).split("\\s+")) {
            if (part.isEmpty()) continue;
            if (sb.length() > 0) sb.append(' ');
            sb.append(Character.toUpperCase(part.charAt(0))).append(part.substring(1));
        }
        return sb.toString();
    }
}
