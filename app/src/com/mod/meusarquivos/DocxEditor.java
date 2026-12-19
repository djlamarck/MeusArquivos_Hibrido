package com.mod.meusarquivos;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.Enumeration;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.zip.ZipEntry;
import java.util.zip.ZipFile;
import java.util.zip.ZipOutputStream;

public class DocxEditor {

    private static final String DOCUMENT_XML = "word/document.xml";
    private static final Pattern PARAGRAPH = Pattern.compile(
            "<w:p(?:\\s[^>]*)?>.*?</w:p>|<w:p(?:\\s[^>]*)?/>",
            Pattern.DOTALL);
    private static final Pattern TEXT_NODE = Pattern.compile(
            "(<w:t(?:\\s[^>]*)?>)(.*?)(</w:t>)",
            Pattern.DOTALL);

    public static String readText(File file) throws Exception {
        byte[] xml = readEntry(file, DOCUMENT_XML);
        if (xml == null) throw new Exception("DOCX sem document.xml");
        String source = new String(xml, StandardCharsets.UTF_8);
        StringBuilder out = new StringBuilder();
        Matcher paragraphs = PARAGRAPH.matcher(source);
        while (paragraphs.find()) {
            String text = extractText(paragraphs.group());
            if (!text.trim().isEmpty()) {
                out.append(text).append('\n');
            }
        }
        if (out.length() > 0) out.deleteCharAt(out.length() - 1);
        return out.toString();
    }

    public static void writeText(File file, String newText) throws Exception {
        byte[] originalXml = readEntry(file, DOCUMENT_XML);
        if (originalXml == null) throw new Exception("DOCX sem document.xml");
        String xml = new String(originalXml, StandardCharsets.UTF_8);
        String[] lines = newText.split("\\r?\\n", -1);

        Matcher paragraphs = PARAGRAPH.matcher(xml);
        StringBuffer rebuilt = new StringBuffer();
        int line = 0;
        while (paragraphs.find()) {
            String paragraph = paragraphs.group();
            String current = extractText(paragraph);
            String replacement = paragraph;
            if (!current.trim().isEmpty()) {
                String value = line < lines.length ? lines[line] : "";
                line++;
                replacement = replaceParagraphText(paragraph, value);
            }
            paragraphs.appendReplacement(rebuilt, Matcher.quoteReplacement(replacement));
        }
        paragraphs.appendTail(rebuilt);
        String result = rebuilt.toString();

        if (line < lines.length) {
            StringBuilder extra = new StringBuilder();
            for (int i = line; i < lines.length; i++) {
                extra.append("<w:p><w:r><w:t xml:space=\"preserve\">")
                        .append(escapeXml(lines[i]))
                        .append("</w:t></w:r></w:p>");
            }
            int before = result.lastIndexOf("</w:body>");
            if (before >= 0) {
                result = result.substring(0, before) + extra + result.substring(before);
            } else {
                result = result + extra;
            }
        }

        byte[] newXml = result.getBytes(StandardCharsets.UTF_8);
        rewriteZip(file, DOCUMENT_XML, newXml);
    }

    private static String extractText(String paragraph) {
        StringBuilder text = new StringBuilder();
        Matcher matcher = TEXT_NODE.matcher(paragraph);
        while (matcher.find()) {
            text.append(unescapeXml(matcher.group(2)));
        }
        return text.toString();
    }

    private static String replaceParagraphText(String paragraph, String value) {
        Matcher matcher = TEXT_NODE.matcher(paragraph);
        StringBuffer out = new StringBuffer();
        boolean first = true;
        while (matcher.find()) {
            String content = first ? escapeXml(value) : "";
            first = false;
            matcher.appendReplacement(out, Matcher.quoteReplacement(
                    matcher.group(1) + content + matcher.group(3)));
        }
        matcher.appendTail(out);
        return out.toString();
    }

    private static byte[] readEntry(File file, String name) throws Exception {
        ZipFile zip = new ZipFile(file);
        try {
            ZipEntry entry = zip.getEntry(name);
            if (entry == null) return null;
            InputStream in = zip.getInputStream(entry);
            try {
                ByteArrayOutputStream out = new ByteArrayOutputStream();
                byte[] buffer = new byte[8192];
                int read;
                while ((read = in.read(buffer)) > 0) {
                    out.write(buffer, 0, read);
                }
                return out.toByteArray();
            } finally {
                try { in.close(); } catch (Throwable ignored) {}
            }
        } finally {
            try { zip.close(); } catch (Throwable ignored) {}
        }
    }

    private static void rewriteZip(File file, String replaceName, byte[] replacement) throws Exception {
        File tmp = new File(file.getAbsolutePath() + ".tmp");
        ZipFile source = new ZipFile(file);
        ZipOutputStream out = new ZipOutputStream(new FileOutputStream(tmp));
        try {
            Enumeration<? extends ZipEntry> entries = source.entries();
            while (entries.hasMoreElements()) {
                ZipEntry entry = entries.nextElement();
                ZipEntry copy = new ZipEntry(entry.getName());
                if (entry.getTime() > 0) copy.setTime(entry.getTime());
                out.putNextEntry(copy);
                if (!entry.isDirectory()) {
                    byte[] data;
                    if (replaceName.equals(entry.getName())) {
                        data = replacement;
                    } else {
                        InputStream in = source.getInputStream(entry);
                        try {
                            ByteArrayOutputStream buffer = new ByteArrayOutputStream();
                            byte[] chunk = new byte[8192];
                            int read;
                            while ((read = in.read(chunk)) > 0) {
                                buffer.write(chunk, 0, read);
                            }
                            data = buffer.toByteArray();
                        } finally {
                            try { in.close(); } catch (Throwable ignored) {}
                        }
                    }
                    out.write(data);
                }
                out.closeEntry();
            }
        } finally {
            try { out.close(); } catch (Throwable ignored) {}
            try { source.close(); } catch (Throwable ignored) {}
        }
        Files.move(tmp.toPath(), file.toPath(), StandardCopyOption.REPLACE_EXISTING);
    }

    private static String unescapeXml(String value) {
        return value.replace("&lt;", "<")
                .replace("&gt;", ">")
                .replace("&quot;", "\"")
                .replace("&apos;", "'")
                .replace("&amp;", "&");
    }

    private static String escapeXml(String value) {
        return value.replace("&", "&amp;")
                .replace("<", "&lt;")
                .replace(">", "&gt;")
                .replace("\"", "&quot;")
                .replace("'", "&apos;");
    }
}
