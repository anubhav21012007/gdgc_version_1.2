package com.GDGC.demo.controller;

import com.GDGC.demo.service.AccessService;
import com.GDGC.demo.service.RegistrationService;
import org.apache.poi.ss.usermodel.BorderStyle;
import org.apache.poi.ss.usermodel.Cell;
import org.apache.poi.ss.usermodel.CellStyle;
import org.apache.poi.ss.usermodel.FillPatternType;
import org.apache.poi.ss.usermodel.Font;
import org.apache.poi.ss.usermodel.HorizontalAlignment;
import org.apache.poi.ss.usermodel.IndexedColors;
import org.apache.poi.ss.usermodel.Row;
import org.apache.poi.ss.usermodel.Sheet;
import org.apache.poi.ss.util.CellRangeAddress;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.time.Instant;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * Excel (.xlsx) export of event registrations, built with Apache POI.
 *
 *   GET /api/registrations/export-xlsx            all registrations the caller may see
 *   GET /api/registrations/export-xlsx?eventId=X  only that event
 *
 * It uses the same RegistrationService.list(...) as the registrations page, so each role
 * (Admin / Head / Co-Head / Lead) only gets the rows it is already allowed to see.
 * The old CSV endpoint in RegistrationController is left as it is.
 *
 * pom.xml:  org.apache.poi:poi-ooxml:5.3.0
 */
@RestController
public class RegistrationExcelController {

    private static final String[] HEADERS =
            {"No.", "Event", "Type", "Team Name", "Name / Leader", "Email", "Phone", "Roll no", "Branch", "Year", "Section", "Team Members", "Registered at"};
    private static final String[] KEYS =
            {null, "eventTitle", "registrationType", "teamName", "fullName", "email", "phone", "rollNo", "branch", "year", "section", "members", "createdAt"};
    private static final DateTimeFormatter WHEN =
            DateTimeFormatter.ofPattern("dd MMM yyyy, HH:mm", Locale.ENGLISH).withZone(ZoneId.systemDefault());

    private final RegistrationService service;
    private final AccessService access;

    public RegistrationExcelController(RegistrationService service, AccessService access) {
        this.service = service;
        this.access = access;
    }

    @GetMapping("/api/registrations/export-xlsx")
    public ResponseEntity<byte[]> export(@RequestParam(required = false) String eventId, Authentication auth)
            throws IOException {
        List<Map<String, Object>> rows = service.list(access.current(auth), eventId);

        try (XSSFWorkbook wb = new XSSFWorkbook(); ByteArrayOutputStream out = new ByteArrayOutputStream()) {
            Sheet sheet = wb.createSheet("Registrations");

            Font bold = wb.createFont();
            bold.setBold(true);
            bold.setColor(IndexedColors.WHITE.getIndex());
            CellStyle head = wb.createCellStyle();
            head.setFont(bold);
            head.setFillForegroundColor(IndexedColors.DARK_BLUE.getIndex());
            head.setFillPattern(FillPatternType.SOLID_FOREGROUND);
            head.setAlignment(HorizontalAlignment.LEFT);

            CellStyle body = wb.createCellStyle();
            body.setBorderBottom(BorderStyle.HAIR);

            int[] width = new int[HEADERS.length];
            Row h = sheet.createRow(0);
            for (int c = 0; c < HEADERS.length; c++) {
                Cell cell = h.createCell(c);
                cell.setCellValue(HEADERS[c]);
                cell.setCellStyle(head);
                width[c] = HEADERS[c].length();
            }

            int r = 1;
            for (Map<String, Object> reg : rows) {
                Row row = sheet.createRow(r);
                for (int c = 0; c < KEYS.length; c++) {
                    // Everything is written as text, so roll numbers and phone numbers keep their zeros
                    // and nothing a student typed can be turned into a formula.
                    String v = c == 0 ? String.valueOf(r) : format(KEYS[c], reg.get(KEYS[c]));
                    Cell cell = row.createCell(c);
                    cell.setCellValue(v);
                    cell.setCellStyle(body);
                    width[c] = Math.max(width[c], Math.min(v.length(), 45));
                }
                r++;
            }

            // Fixed widths: autoSizeColumn needs AWT fonts, which many servers do not have.
            for (int c = 0; c < width.length; c++) sheet.setColumnWidth(c, (width[c] + 3) * 256);
            sheet.createFreezePane(0, 1);
            if (!rows.isEmpty()) sheet.setAutoFilter(new CellRangeAddress(0, rows.size(), 0, HEADERS.length - 1));

            wb.write(out);

            String name = "event-registrations";
            if (eventId != null && !eventId.isBlank() && !rows.isEmpty() && rows.get(0).get("eventTitle") != null) {
                name = "registrations-" + rows.get(0).get("eventTitle").toString()
                        .toLowerCase(Locale.ROOT).replaceAll("[^a-z0-9]+", "-").replaceAll("^-|-$", "");
            }
            return ResponseEntity.ok()
                    .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=\"" + name + ".xlsx\"")
                    .contentType(MediaType.parseMediaType(
                            "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet"))
                    .body(out.toByteArray());
        }
    }

    private static String format(String key, Object value) {
        if (value == null) return "";
        if ("members".equals(key) && value instanceof List<?> list) {
            StringBuilder sb = new StringBuilder();
            for (Object item : list) {
                if (item instanceof com.GDGC.demo.entity.EventRegistration.TeamMember m) {
                    if (sb.length() > 0) sb.append(" ; ");
                    sb.append(m.getRollNo() == null ? "" : m.getRollNo())
                      .append(" | ")
                      .append(m.getEmail() == null ? "" : m.getEmail());
                    if (m.getName() != null && !m.getName().isBlank()) sb.append(" | ").append(m.getName());
                }
            }
            return sb.toString();
        }
        String s = value.toString();
        if ("createdAt".equals(key)) {
            try {
                return WHEN.format(Instant.parse(s));
            } catch (Exception ignored) {
                // not an ISO instant: show it as it is
            }
        }
        return s;
    }
}
