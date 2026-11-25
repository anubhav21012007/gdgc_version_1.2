package com.GDGC.demo.service;

import jakarta.mail.MessagingException;
import jakarta.mail.internet.MimeMessage;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.mail.javamail.JavaMailSenderImpl;
import org.springframework.mail.javamail.MimeMessageHelper;
import org.springframework.stereotype.Service;

import java.io.UnsupportedEncodingException;
import java.nio.charset.StandardCharsets;
import java.util.Properties;

/**
 * Builds and sends one HTML email.
 *
 * It does NOT need any spring.mail.* setting to start. MailService passes in a sender built from the Gmail
 * address + app password the admin saved in the dashboard (PostgreSQL). Only if nothing is saved there are the
 * optional properties spring.mail.username / spring.mail.password used as a fallback.
 */
@Service
public class EmailService {

    private final String defaultUsername;
    private final String defaultPassword;

    public EmailService(@Value("${spring.mail.username:}") String username,
                        @Value("${spring.mail.password:}") String password) {
        this.defaultUsername = username == null ? "" : username.trim();
        this.defaultPassword = password == null ? "" : password.trim();
    }

    /** True when spring.mail.username and spring.mail.password are both filled in (fallback login). */
    public boolean isConfigured() {
        return !defaultUsername.isBlank() && !defaultPassword.isBlank();
    }

    public String address() {
        return defaultUsername;
    }

    /** A Gmail SMTP sender for the given address + app password. */
    public static JavaMailSenderImpl gmailSender(String address, String appPassword) {
        JavaMailSenderImpl m = new JavaMailSenderImpl();
        m.setHost("smtp.gmail.com");
        m.setPort(587);
        m.setUsername(address);
        m.setPassword(appPassword);
        m.setDefaultEncoding(StandardCharsets.UTF_8.name());
        Properties p = m.getJavaMailProperties();
        p.put("mail.transport.protocol", "smtp");
        p.put("mail.smtp.auth", "true");
        p.put("mail.smtp.starttls.enable", "true");
        p.put("mail.smtp.starttls.required", "true");
        p.put("mail.smtp.connectiontimeout", "10000");
        p.put("mail.smtp.timeout", "20000");
        p.put("mail.smtp.writetimeout", "20000");
        return m;
    }

    /** Sends with the fallback login from application.properties. */
    public void sendHtmlEmail(String toEmail, String subject, String htmlContent) throws MessagingException {
        sendWithDefault(null, toEmail, subject, htmlContent);
    }

    /** Fallback: sends with spring.mail.username / spring.mail.password. */
    public void sendWithDefault(String fromName, String toEmail, String subject, String htmlContent)
            throws MessagingException {
        sendHtmlEmail(gmailSender(defaultUsername, defaultPassword), defaultUsername, fromName,
                toEmail, subject, htmlContent);
    }

    /** Sends with any sender (e.g. the one built from the admin's saved Gmail login). */
    public void sendHtmlEmail(JavaMailSender sender, String fromAddress, String fromName,
                              String toEmail, String subject, String htmlContent) throws MessagingException {
        MimeMessage message = sender.createMimeMessage();
        MimeMessageHelper helper = new MimeMessageHelper(message, true, "UTF-8");
        try {
            if (fromName == null || fromName.isBlank()) helper.setFrom(fromAddress);
            else helper.setFrom(fromAddress, fromName);
        } catch (UnsupportedEncodingException e) {
            helper.setFrom(fromAddress);
        }
        helper.setTo(toEmail);
        helper.setSubject(subject);
        helper.setText(htmlContent, true);   // true = HTML
        sender.send(message);
    }
}