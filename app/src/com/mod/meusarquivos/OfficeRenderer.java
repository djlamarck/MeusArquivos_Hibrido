package com.mod.meusarquivos;

import android.util.Xml;

import org.xmlpull.v1.XmlPullParser;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.StringReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.zip.ZipEntry;
import java.util.zip.ZipFile;

public final class OfficeRenderer {

    private OfficeRenderer() {
    }

    private static final String CSS =
            "@page{margin:14px}"
            + "body{margin:0;padding:16px;background:#fff;color:#212121;"
            + "font-family:-apple-system,Roboto,'Noto Sans',sans-serif;font-size:15px;"
            + "line-height:1.55;word-wrap:break-word;overflow-wrap:anywhere}"
            + "h1{font-size:24px;margin:0 0 12px;line-height:1.25}"
            + "h2{font-size:20px;margin:18px 0 10px;line-height:1.3}"
            + "h3{font-size:17px;margin:16px 0 8px;line-height:1.3}"
            + "p{margin:0 0 10px}"
            + ".li{margin:0 0 6px 4px}"
            + "table{border-collapse:collapse;width:100%;margin:10px 0 16px;font-size:13px}"
            + "td,th{border:1px solid #D5D9DE;padding:6px 8px;vertical-align:top;"
            + "white-space:pre-wrap;word-break:break-word}"
            + "tr:first-child td{background:#F5F7FA;font-weight:600}"
            + "pre{background:#F5F5F5;padding:12px;border-radius:8px;overflow:auto;"
            + "white-space:pre-wrap;font-size:13px;font-family:monospace}"
            + "code{background:#F1F3F4;padding:1px 4px;border-radius:4px;font-size:13px;font-family:monospace}"
            + "blockquote{border-left:4px solid #1565C0;margin:10px 0;padding:6px 12px;"
            + "color:#555;background:#F5F7FA;border-radius:0 8px 8px 0}"
            + ".sheet-title{font-size:18px;font-weight:bold;margin:20px 0 6px}"
            + ".slide{border:1px solid #E0E0E0;border-radius:12px;padding:14px 16px;margin:0 0 16px}"
            + ".slide-num{font-size:12px;color:#757575;margin-bottom:8px;text-transform:uppercase;letter-spacing:.5px}"
            + ".svgwrap{text-align:center}"
            + ".svgwrap svg{max-width:100%;height:auto}"
            + ".note{font-size:12px;color:#757575;margin:4px 0 14px}"
            + "hr{border:0;border-top:1px solid #E0E0E0;margin:14px 0}";

    public static String render(File file) {
        String ext = FileUtils.extension(file);
        try {
            if ("docx".equals(ext)) return renderDocx(file);
            if ("xlsx".equals(ext)) return renderXlsx(file);
            if ("pptx".equals(ext)) return renderPptx(file);
            if ("odt".equals(ext)) return renderOdf(file, "text");
            if ("odp".equals(ext)) return renderOdf(file, "presentation");
            if ("ods".equals(ext)) return renderOds(file);
            if ("rtf".equals(ext)) return wrapHtml(rtfToParagraphs(readText(file, 8 * 1024 * 1024)));
            if ("csv".equals(ext) || "tsv".equals(ext)) return renderCsv(file, ext);
            if ("md".equals(ext) || "markdown".equals(ext)) {
                return wrapHtml(renderMarkdown(readText(file, 4 * 1024 * 1024)));
            }
            if ("html".equals(ext) || "htm".equals(ext)) {
                String content = readText(file, 8 * 1024 * 1024);
                String lower = content.toLowerCase(Locale.US);
                if (lower.contains("<html") || lower.contains("<body")) return content;
                return wrapHtml(content);
            }
            if ("svg".equals(ext)) return renderSvg(readText(file, 4 * 1024 * 1024));
            return wrapHtml("<p>" + escape(readText(file, 4 * 1024 * 1024)) + "</p>");
        } catch (Throwable t) {
            String msg = t.getMessage() == null ? t.getClass().getSimpleName() : t.getMessage();
            return wrapHtml("<p>Não foi possível ler este arquivo.</p><p class=\"note\">"
                    + escape(msg) + "</p>");
        }
    }

    public static String wrapHtml(String body) {
        return "<!DOCTYPE html><html><head><meta charset=\"utf-8\">"
                + "<meta name=\"viewport\" content=\"width=device-width,initial-scale=1\">"
                + "<style>" + CSS + "</style></head><body>" + body + "</body></html>";
    }

    private static String escape(String text) {
        if (text == null) return "";
        StringBuilder sb = new StringBuilder(text.length() + 16);
        for (int i = 0; i < text.length(); i++) {
            char c = text.charAt(i);
            if (c == '&') sb.append("&amp;");
            else if (c == '<') sb.append("&lt;");
            else if (c == '>') sb.append("&gt;");
            else if (c == '"') sb.append("&quot;");
            else if (c == '\u00a0') sb.append("&nbsp;");
            else if (c < 32 && c != '\n' && c != '\t' && c != '\r') sb.append(' ');
            else sb.append(c);
        }
        return sb.toString();
    }

    private static String readText(File file, int maxBytes) {
        FileInputStream in = null;
        try {
            in = new FileInputStream(file);
            ByteArrayOutputStream out = new ByteArrayOutputStream();
            byte[] buf = new byte[8192];
            int total = 0;
            while (total < maxBytes) {
                int want = Math.min(buf.length, maxBytes - total);
                int read = in.read(buf, 0, want);
                if (read <= 0) break;
                out.write(buf, 0, read);
                total += read;
            }
            return new String(out.toByteArray(), StandardCharsets.UTF_8);
        } catch (Throwable t) {
            return "";
        } finally {
            if (in != null) {
                try {
                    in.close();
                } catch (Throwable ignored) {
                }
            }
        }
    }

    private static String local(XmlPullParser parser) {
        String n = parser.getName();
        if (n == null) return "";
        int colon = n.indexOf(':');
        return colon >= 0 ? n.substring(colon + 1) : n;
    }

    private static String attr(XmlPullParser parser, String wanted) {
        int count = parser.getAttributeCount();
        for (int i = 0; i < count; i++) {
            String name = parser.getAttributeName(i);
            if (name == null) continue;
            int colon = name.indexOf(':');
            String local = colon >= 0 ? name.substring(colon + 1) : name;
            if (local.equals(wanted)) {
                return parser.getAttributeValue(i);
            }
        }
        return null;
    }

    private static int attrInt(XmlPullParser parser, String wanted, int fallback) {
        String value = attr(parser, wanted);
        if (value == null) return fallback;
        try {
            return Integer.parseInt(value.trim());
        } catch (Throwable t) {
            return fallback;
        }
    }

    private static XmlPullParser openXml(InputStream in) throws Exception {
        XmlPullParser parser = Xml.newPullParser();
        try {
            parser.setFeature(XmlPullParser.FEATURE_PROCESS_NAMESPACES, false);
        } catch (Throwable ignored) {
        }
        parser.setInput(new InputStreamReader(in, StandardCharsets.UTF_8));
        return parser;
    }

    private static ZipFile openZip(File file) throws Exception {
        return new ZipFile(file);
    }

    // ---------------------------------------------------------------- DOCX

    private static String renderDocx(File file) throws Exception {
        ZipFile zf = openZip(file);
        try {
            ZipEntry entry = zf.getEntry("word/document.xml");
            if (entry == null) {
                return wrapHtml("<p>Documento DOCX sem conteúdo legível.</p>");
            }
            XmlPullParser p = openXml(zf.getInputStream(entry));
            StringBuilder out = new StringBuilder();
            StringBuilder pBuf = new StringBuilder();
            StringBuilder runBuf = new StringBuilder();
            String pStyle = "";
            boolean inP = false;
            boolean inRun = false;
            boolean bold = false;
            boolean italic = false;
            boolean underline = false;
            boolean listItem = false;
            boolean inRPr = false;
            int ev = p.getEventType();
            while (ev != XmlPullParser.END_DOCUMENT) {
                if (ev == XmlPullParser.START_TAG) {
                    String n = local(p);
                    if ("p".equals(n)) {
                        if (!inP) {
                            inP = true;
                            pBuf.setLength(0);
                            pStyle = "";
                            listItem = false;
                        }
                    } else if ("pStyle".equals(n)) {
                        String v = attr(p, "val");
                        if (v != null) pStyle = v.toLowerCase(Locale.US);
                    } else if ("numPr".equals(n)) {
                        listItem = true;
                    } else if ("r".equals(n)) {
                        inRun = true;
                        runBuf.setLength(0);
                        bold = false;
                        italic = false;
                        underline = false;
                        inRPr = false;
                    } else if ("rPr".equals(n)) {
                        inRPr = true;
                    } else if (inRPr && "b".equals(n)) {
                        bold = true;
                    } else if (inRPr && "i".equals(n)) {
                        italic = true;
                    } else if (inRPr && "u".equals(n)) {
                        underline = true;
                    } else if (inRun && "t".equals(n)) {
                        String t = p.nextText();
                        if (t != null) runBuf.append(escape(t));
                    } else if (inRun && "tab".equals(n)) {
                        runBuf.append("&nbsp;&nbsp;");
                    } else if (inRun && ("br".equals(n) || "cr".equals(n))) {
                        runBuf.append("<br>");
                    } else if ("tbl".equals(n)) {
                        out.append("<table>");
                    } else if ("tr".equals(n)) {
                        out.append("<tr>");
                    } else if ("tc".equals(n)) {
                        out.append("<td>");
                    }
                } else if (ev == XmlPullParser.END_TAG) {
                    String n = local(p);
                    if ("rPr".equals(n)) {
                        inRPr = false;
                    } else if ("r".equals(n)) {
                        if (inRun && runBuf.length() > 0) {
                            String run = runBuf.toString();
                            if (!bold && !italic && !underline && run.contains("<br>")) {
                                run = run.replace("<br>", "<br>");
                            }
                            if (italic) run = "<em>" + run + "</em>";
                            if (bold) run = "<strong>" + run + "</strong>";
                            if (underline) run = "<u>" + run + "</u>";
                            if (inP) pBuf.append(run);
                            else out.append(run);
                        }
                        inRun = false;
                        runBuf.setLength(0);
                    } else if ("p".equals(n)) {
                        if (inP) {
                            String tag = "p";
                            String cls = "";
                            if (pStyle.contains("title")) {
                                tag = "h1";
                            } else if (pStyle.contains("heading") || pStyle.contains("subtitulo")
                                    || pStyle.contains("subtitle")) {
                                if (pStyle.contains("1") && !pStyle.contains("heading2")
                                        && !pStyle.contains("heading3")) {
                                    tag = "h1";
                                } else if (pStyle.contains("2")) {
                                    tag = "h2";
                                } else if (pStyle.contains("3")) {
                                    tag = "h3";
                                } else {
                                    tag = "h2";
                                }
                            } else if (listItem) {
                                cls = " class=\"li\"";
                            }
                            String content = pBuf.toString().trim();
                            if (content.length() > 0) {
                                if (listItem && "p".equals(tag)) {
                                    content = "&#8226; " + content;
                                }
                                out.append('<').append(tag).append(cls).append('>')
                                        .append(content).append("</").append(tag).append('>');
                            } else if ("p".equals(tag)) {
                                out.append("<p>&nbsp;</p>");
                            }
                            inP = false;
                        }
                    } else if ("tc".equals(n)) {
                        out.append("</td>");
                    } else if ("tr".equals(n)) {
                        out.append("</tr>");
                    } else if ("tbl".equals(n)) {
                        out.append("</table>");
                    }
                }
                ev = p.next();
            }
            if (out.length() == 0) {
                return wrapHtml("<p>Documento vazio.</p>");
            }
            return wrapHtml(out.toString());
        } finally {
            zf.close();
        }
    }

    // ---------------------------------------------------------------- XLSX

    private static List<String> readSharedStrings(ZipFile zf) {
        List<String> list = new ArrayList<String>();
        ZipEntry entry = zf.getEntry("xl/sharedStrings.xml");
        if (entry == null) return list;
        InputStream in = null;
        try {
            in = zf.getInputStream(entry);
            XmlPullParser p = openXml(in);
            StringBuilder sb = new StringBuilder();
            boolean inSi = false;
            int ev = p.getEventType();
            while (ev != XmlPullParser.END_DOCUMENT) {
                if (ev == XmlPullParser.START_TAG) {
                    String n = local(p);
                    if ("si".equals(n)) {
                        inSi = true;
                        sb.setLength(0);
                    } else if (inSi && "t".equals(n)) {
                        String t = p.nextText();
                        if (t != null) sb.append(t);
                    }
                } else if (ev == XmlPullParser.END_TAG && "si".equals(local(p))) {
                    list.add(sb.toString());
                    inSi = false;
                }
                ev = p.next();
            }
        } catch (Throwable ignored) {
        } finally {
            if (in != null) {
                try {
                    in.close();
                } catch (Throwable ignored) {
                }
            }
        }
        return list;
    }

    private static List<String> readSheetNames(ZipFile zf) {
        List<String> names = new ArrayList<String>();
        ZipEntry entry = zf.getEntry("xl/workbook.xml");
        if (entry == null) return names;
        InputStream in = null;
        try {
            in = zf.getInputStream(entry);
            XmlPullParser p = openXml(in);
            int ev = p.getEventType();
            while (ev != XmlPullParser.END_DOCUMENT) {
                if (ev == XmlPullParser.START_TAG && "sheet".equals(local(p))) {
                    String name = attr(p, "name");
                    if (name != null) names.add(name);
                }
                ev = p.next();
            }
        } catch (Throwable ignored) {
        } finally {
            if (in != null) {
                try {
                    in.close();
                } catch (Throwable ignored) {
                }
            }
        }
        return names;
    }

    private static int columnIndex(String ref) {
        if (ref == null) return 0;
        int result = 0;
        int letters = 0;
        for (int i = 0; i < ref.length(); i++) {
            char c = Character.toUpperCase(ref.charAt(i));
            if (c >= 'A' && c <= 'Z') {
                result = result * 26 + (c - 'A' + 1);
                letters++;
            } else {
                break;
            }
        }
        return letters == 0 ? 0 : result - 1;
    }

    private static String renderXlsx(File file) throws Exception {
        ZipFile zf = openZip(file);
        try {
            List<String> shared = readSharedStrings(zf);
            List<String> names = readSheetNames(zf);
            List<String> sheetEntries = new ArrayList<String>();
            java.util.Enumeration<? extends ZipEntry> en = zf.entries();
            while (en.hasMoreElements()) {
                ZipEntry e = en.nextElement();
                String name = e.getName();
                if (name.startsWith("xl/worksheets/sheet") && name.endsWith(".xml")) {
                    String mid = name.substring("xl/worksheets/".length(), name.length() - 4);
                    String digits = mid.substring("sheet".length());
                    boolean numeric = digits.length() > 0;
                    for (int i = 0; i < digits.length(); i++) {
                        if (!Character.isDigit(digits.charAt(i))) {
                            numeric = false;
                            break;
                        }
                    }
                    if (numeric) sheetEntries.add(name);
                }
            }
            Collections.sort(sheetEntries, new Comparator<String>() {
                @Override
                public int compare(String a, String b) {
                    return sheetNumber(a) - sheetNumber(b);
                }
            });
            if (sheetEntries.isEmpty()) {
                return wrapHtml("<p>Planilha sem dados legíveis.</p>");
            }
            StringBuilder out = new StringBuilder();
            for (int s = 0; s < sheetEntries.size(); s++) {
                String entryName = sheetEntries.get(s);
                String title = s < names.size() ? names.get(s) : "Planilha " + (s + 1);
                out.append("<div class=\"sheet-title\">").append(escape(title)).append("</div>");
                renderSheet(zf, entryName, shared, out);
            }
            return wrapHtml(out.toString());
        } finally {
            zf.close();
        }
    }

    private static int sheetNumber(String path) {
        try {
            String base = path.substring(path.lastIndexOf('/') + 1);
            String digits = base.replaceAll("[^0-9]", "");
            return digits.length() == 0 ? 0 : Integer.parseInt(digits);
        } catch (Throwable t) {
            return 0;
        }
    }

    private static void renderSheet(ZipFile zf, String entryName, List<String> shared,
                                    StringBuilder out) {
        InputStream in = null;
        try {
            ZipEntry entry = zf.getEntry(entryName);
            if (entry == null) return;
            in = zf.getInputStream(entry);
            XmlPullParser p = openXml(in);
            List<List<String>> rows = new ArrayList<List<String>>();
            List<String> row = null;
            boolean inRow = false;
            String cellType = "";
            String cellRef = "";
            String cellText = "";
            String cellValue = "";
            int maxRows = 200;
            int maxCols = 60;
            boolean truncated = false;
            int ev = p.getEventType();
            while (ev != XmlPullParser.END_DOCUMENT) {
                if (ev == XmlPullParser.START_TAG) {
                    String n = local(p);
                    if ("row".equals(n)) {
                        inRow = true;
                        row = new ArrayList<String>();
                        cellType = "";
                        cellRef = "";
                        cellText = "";
                        cellValue = "";
                    } else if ("c".equals(n) && inRow) {
                        cellType = attr(p, "t");
                        if (cellType == null) cellType = "";
                        cellRef = attr(p, "r");
                        if (cellRef == null) cellRef = "";
                        cellText = "";
                        cellValue = "";
                    } else if ("v".equals(n) && inRow) {
                        String v = p.nextText();
                        if (v != null) cellValue = v;
                    } else if ("t".equals(n) && inRow) {
                        String t = p.nextText();
                        if (t != null) cellText = cellText + t;
                    }
                } else if (ev == XmlPullParser.END_TAG) {
                    String n = local(p);
                    if ("c".equals(n) && inRow) {
                        String value = cellText;
                        if ("s".equals(cellType)) {
                            try {
                                int idx = (int) Double.parseDouble(cellValue.trim());
                                value = (idx >= 0 && idx < shared.size()) ? shared.get(idx) : "";
                            } catch (Throwable t) {
                                value = "";
                            }
                        } else if ("b".equals(cellType)) {
                            value = "1".equals(cellValue.trim()) ? "VERDADEIRO" : "FALSO";
                        } else if (value.length() == 0) {
                            value = cellValue;
                        }
                        int col = cellRef.length() > 0 ? columnIndex(cellRef) : row.size();
                        if (col < maxCols) {
                            while (row.size() <= col) row.add("");
                            row.set(col, value);
                        }
                        cellType = "";
                        cellRef = "";
                        cellText = "";
                        cellValue = "";
                    } else if ("row".equals(n) && inRow) {
                        if (rows.size() < maxRows) {
                            rows.add(row);
                        } else {
                            truncated = true;
                        }
                        inRow = false;
                    }
                }
                ev = p.next();
            }
            if (rows.isEmpty()) {
                out.append("<p class=\"note\">Planilha vazia.</p>");
                return;
            }
            int cols = 0;
            for (List<String> r : rows) cols = Math.max(cols, r.size());
            cols = Math.min(cols, 60);
            out.append("<table>");
            for (List<String> r : rows) {
                out.append("<tr>");
                for (int c = 0; c < cols; c++) {
                    String val = c < r.size() ? r.get(c) : "";
                    out.append("<td>").append(escape(val)).append("</td>");
                }
                out.append("</tr>");
            }
            out.append("</table>");
            if (truncated || cols >= 60) {
                out.append("<p class=\"note\">Tabela limitada às primeiras 200 linhas e 60 colunas.</p>");
            }
        } catch (Throwable t) {
            out.append("<p class=\"note\">Não foi possível ler uma das planilhas.</p>");
        } finally {
            if (in != null) {
                try {
                    in.close();
                } catch (Throwable ignored) {
                }
            }
        }
    }

    // ---------------------------------------------------------------- PPTX

    private static String renderPptx(File file) throws Exception {
        ZipFile zf = openZip(file);
        try {
            List<String> slides = new ArrayList<String>();
            java.util.Enumeration<? extends ZipEntry> en = zf.entries();
            Pattern pat = Pattern.compile("ppt/slides/slide(\\d+)\\.xml$");
            while (en.hasMoreElements()) {
                ZipEntry e = en.nextElement();
                if (pat.matcher(e.getName()).matches()) slides.add(e.getName());
            }
            Collections.sort(slides, new Comparator<String>() {
                @Override
                public int compare(String a, String b) {
                    return slideNum(a) - slideNum(b);
                }
            });
            if (slides.isEmpty()) {
                return wrapHtml("<p>Apresentação sem slides legíveis.</p>");
            }
            StringBuilder out = new StringBuilder();
            for (int i = 0; i < slides.size(); i++) {
                out.append("<div class=\"slide\"><div class=\"slide-num\">Slide ")
                        .append(i + 1).append("</div>");
                InputStream in = zf.getInputStream(zf.getEntry(slides.get(i)));
                try {
                    XmlPullParser p = openXml(in);
                    StringBuilder pBuf = new StringBuilder();
                    boolean inP = false;
                    boolean first = true;
                    int ev = p.getEventType();
                    while (ev != XmlPullParser.END_DOCUMENT) {
                        if (ev == XmlPullParser.START_TAG) {
                            String n = local(p);
                            if ("p".equals(n)) {
                                inP = true;
                                pBuf.setLength(0);
                            } else if (inP && "t".equals(n)) {
                                String t = p.nextText();
                                if (t != null) pBuf.append(escape(t));
                            } else if (inP && "br".equals(n)) {
                                pBuf.append("<br>");
                            }
                        } else if (ev == XmlPullParser.END_TAG && "p".equals(local(p))) {
                            if (inP) {
                                String content = pBuf.toString().trim();
                                if (content.length() > 0) {
                                    if (first) {
                                        out.append("<h3>").append(content).append("</h3>");
                                        first = false;
                                    } else {
                                        out.append("<p>").append(content).append("</p>");
                                    }
                                }
                                inP = false;
                            }
                        }
                        ev = p.next();
                    }
                } finally {
                    try {
                        in.close();
                    } catch (Throwable ignored) {
                    }
                }
                out.append("</div>");
            }
            return wrapHtml(out.toString());
        } finally {
            zf.close();
        }
    }

    private static int slideNum(String path) {
        try {
            String base = path.substring(path.lastIndexOf('/') + 1);
            String digits = base.replaceAll("[^0-9]", "");
            return digits.length() == 0 ? 0 : Integer.parseInt(digits);
        } catch (Throwable t) {
            return 0;
        }
    }

    // ---------------------------------------------------------------- ODF

    private static String renderOdf(File file, String mode) throws Exception {
        ZipFile zf = openZip(file);
        try {
            ZipEntry entry = zf.getEntry("content.xml");
            if (entry == null) return wrapHtml("<p>Documento ODF sem conteúdo legível.</p>");
            InputStream in = zf.getInputStream(entry);
            try {
                XmlPullParser p = openXml(in);
                StringBuilder out = new StringBuilder();
                StringBuilder pBuf = new StringBuilder();
                String pTag = "";
                int headingLevel = 1;
                boolean inP = false;
                int listDepth = 0;
                int tableDepth = 0;
                int slideNum = 0;
                ArrayDeque<Integer> cellStack = new ArrayDeque<Integer>();
                int ev = p.getEventType();
                while (ev != XmlPullParser.END_DOCUMENT) {
                    if (ev == XmlPullParser.START_TAG) {
                        String n = local(p);
                        if ("h".equals(n)) {
                            inP = true;
                            pBuf.setLength(0);
                            pTag = "h";
                            headingLevel = Math.max(1, Math.min(4, attrInt(p, "outline-level", 1)));
                        } else if ("p".equals(n)) {
                            if (!inP) {
                                inP = true;
                                pBuf.setLength(0);
                                pTag = "p";
                            }
                        } else if ("s".equals(n)) {
                            int count = Math.min(50, Math.max(1, attrInt(p, "c", 1)));
                            for (int k = 0; k < count; k++) pBuf.append(' ');
                        } else if ("tab".equals(n)) {
                            pBuf.append("&nbsp;&nbsp;");
                        } else if ("line-break".equals(n)) {
                            pBuf.append("<br>");
                        } else if ("list-item".equals(n)) {
                            listDepth++;
                        } else if ("table".equals(n)) {
                            out.append("<table>");
                            tableDepth++;
                        } else if ("table-row".equals(n)) {
                            out.append("<tr>");
                        } else if ("table-cell".equals(n) || "covered-table-cell".equals(n)) {
                            int rep = Math.min(40, Math.max(1, attrInt(p, "number-columns-repeated", 1)));
                            for (int k = 0; k < rep; k++) out.append("<td>");
                            cellStack.push(rep);
                        } else if ("page".equals(n)) {
                            slideNum++;
                            out.append("<div class=\"slide\"><div class=\"slide-num\">Slide ")
                                    .append(slideNum).append("</div>");
                        }
                    } else if (ev == XmlPullParser.TEXT) {
                        if (inP) {
                            pBuf.append(escape(sanitizeXmlText(p.getText())));
                        }
                    } else if (ev == XmlPullParser.END_TAG) {
                        String n = local(p);
                        if ("h".equals(n) || "p".equals(n)) {
                            if (inP) {
                                String content = pBuf.toString().trim();
                                boolean isList = listDepth > 0 && "p".equals(pTag);
                                if ("h".equals(pTag)) {
                                    String tag = "h" + headingLevel;
                                    if (content.length() > 0) {
                                        out.append('<').append(tag).append('>').append(content)
                                                .append("</").append(tag).append('>');
                                    }
                                } else if (content.length() > 0) {
                                    if (isList) {
                                        out.append("<p class=\"li\">&#8226; ").append(content).append("</p>");
                                    } else {
                                        out.append("<p>").append(content).append("</p>");
                                    }
                                } else if (!"h".equals(pTag) && !isList) {
                                    out.append("<p>&nbsp;</p>");
                                }
                                inP = false;
                                pBuf.setLength(0);
                            }
                        } else if ("list-item".equals(n)) {
                            if (listDepth > 0) listDepth--;
                        } else if ("table-cell".equals(n) || "covered-table-cell".equals(n)) {
                            Integer rep = cellStack.isEmpty() ? null : cellStack.pop();
                            int count = rep == null ? 1 : rep;
                            for (int k = 0; k < count; k++) out.append("</td>");
                        } else if ("table-row".equals(n)) {
                            out.append("</tr>");
                        } else if ("table".equals(n)) {
                            out.append("</table>");
                            if (tableDepth > 0) tableDepth--;
                        } else if ("page".equals(n)) {
                            out.append("</div>");
                        }
                    }
                    ev = p.next();
                }
                if (out.length() == 0) return wrapHtml("<p>Documento vazio.</p>");
                return wrapHtml(out.toString());
            } finally {
                try {
                    in.close();
                } catch (Throwable ignored) {
                }
            }
        } finally {
            zf.close();
        }
    }

    private static String renderOds(File file) throws Exception {
        ZipFile zf = openZip(file);
        try {
            ZipEntry entry = zf.getEntry("content.xml");
            if (entry == null) return wrapHtml("<p>Planilha ODF sem conteúdo legível.</p>");
            InputStream in = zf.getInputStream(entry);
            try {
                XmlPullParser p = openXml(in);
                StringBuilder out = new StringBuilder();
                StringBuilder pBuf = new StringBuilder();
                StringBuilder cellBuf = new StringBuilder();
                boolean inP = false;
                boolean inCell = false;
                int tableDepth = 0;
                int cellRepeated = 1;
                String cellValue = "";
                boolean headerCell = false;
                int ev = p.getEventType();
                while (ev != XmlPullParser.END_DOCUMENT) {
                    if (ev == XmlPullParser.START_TAG) {
                        String n = local(p);
                        if ("table".equals(n)) {
                            if (tableDepth == 0) {
                                String name = attr(p, "name");
                                out.append("<div class=\"sheet-title\">")
                                        .append(escape(name == null || name.length() == 0
                                                ? "Planilha" : name))
                                        .append("</div>");
                            }
                            out.append("<table>");
                            tableDepth++;
                        } else if ("table-row".equals(n)) {
                            out.append("<tr>");
                        } else if ("table-cell".equals(n) || "covered-table-cell".equals(n)) {
                            inCell = true;
                            cellBuf.setLength(0);
                            cellRepeated = Math.min(60,
                                    Math.max(1, attrInt(p, "number-columns-repeated", 1)));
                            String val = attr(p, "value");
                            cellValue = val == null ? "" : val;
                            headerCell = "true".equals(attr(p, "covered-table-cell"));
                        } else if ("p".equals(n) && inCell) {
                            inP = true;
                            pBuf.setLength(0);
                        } else if ("s".equals(n) && inCell) {
                            int count = Math.min(30, Math.max(1, attrInt(p, "c", 1)));
                            for (int k = 0; k < count; k++) pBuf.append(' ');
                        } else if ("tab".equals(n) && inCell) {
                            pBuf.append("&nbsp;&nbsp;");
                        } else if ("line-break".equals(n) && inCell) {
                            pBuf.append("<br>");
                        }
                    } else if (ev == XmlPullParser.TEXT) {
                        if (inCell && inP) {
                            pBuf.append(escape(sanitizeXmlText(p.getText())));
                        }
                    } else if (ev == XmlPullParser.END_TAG) {
                        String n = local(p);
                        if ("p".equals(n) && inCell && inP) {
                            String content = pBuf.toString().trim();
                            if (content.length() > 0) {
                                if (cellBuf.length() > 0) cellBuf.append("<br>");
                                cellBuf.append(content);
                            }
                            inP = false;
                            pBuf.setLength(0);
                        } else if ("table-cell".equals(n) || "covered-table-cell".equals(n)) {
                            if (inCell) {
                                String content = cellBuf.length() > 0 ? cellBuf.toString() : "";
                                if (content.length() == 0 && cellValue.length() > 0) {
                                    content = escape(cellValue);
                                }
                                StringBuilder td = new StringBuilder();
                                if (headerCell) td.append("<th>");
                                else td.append("<td>");
                                td.append(content);
                                td.append(headerCell ? "</th>" : "</td>");
                                for (int k = 0; k < cellRepeated; k++) out.append(td);
                                inCell = false;
                                inP = false;
                                cellBuf.setLength(0);
                                pBuf.setLength(0);
                            }
                        } else if ("table-row".equals(n)) {
                            out.append("</tr>");
                        } else if ("table".equals(n)) {
                            out.append("</table>");
                            if (tableDepth > 0) tableDepth--;
                        }
                    }
                    ev = p.next();
                }
                if (out.length() == 0) return wrapHtml("<p>Planilha vazia.</p>");
                return wrapHtml(out.toString());
            } finally {
                try {
                    in.close();
                } catch (Throwable ignored) {
                }
            }
        } finally {
            zf.close();
        }
    }

    private static String sanitizeXmlText(String text) {
        if (text == null) return "";
        if (text.indexOf('\n') < 0 && text.indexOf('\r') < 0 && text.indexOf('\t') < 0) {
            return text;
        }
        String cleaned = text.replace("\r\n", " ").replace('\n', ' ').replace('\r', ' ').replace('\t', ' ');
        if (cleaned.trim().length() == 0) return " ";
        return cleaned;
    }

    // ---------------------------------------------------------------- CSV / TSV

    private static char detectDelimiter(String content, String ext) {
        if ("tsv".equals(ext)) return '\t';
        int comma = 0;
        int semi = 0;
        int lines = 0;
        int i = 0;
        while (i < content.length() && lines < 5) {
            char c = content.charAt(i);
            if (c == '\n') lines++;
            else if (c == ',') comma++;
            else if (c == ';') semi++;
            i++;
        }
        return semi > comma ? ';' : ',';
    }

    private static String renderCsv(File file, String ext) {
        String content = readText(file, 8 * 1024 * 1024);
        char delim = detectDelimiter(content, ext);
        List<List<String>> rows = new ArrayList<List<String>>();
        List<String> row = new ArrayList<String>();
        StringBuilder field = new StringBuilder();
        boolean inQuotes = false;
        int maxRows = 500;
        int maxCols = 50;
        boolean truncated = false;
        int i = 0;
        int len = content.length();
        while (i < len) {
            char c = content.charAt(i);
            if (inQuotes) {
                if (c == '"') {
                    if (i + 1 < len && content.charAt(i + 1) == '"') {
                        field.append('"');
                        i += 2;
                        continue;
                    }
                    inQuotes = false;
                } else {
                    field.append(c);
                }
                i++;
                continue;
            }
            if (c == '"' && field.length() == 0) {
                inQuotes = true;
            } else if (c == delim) {
                if (row.size() < maxCols) row.add(field.toString());
                else truncated = true;
                field.setLength(0);
            } else if (c == '\n') {
                if (row.size() < maxCols) row.add(field.toString());
                else truncated = true;
                field.setLength(0);
                if (rows.size() < maxRows) rows.add(row);
                else truncated = true;
                row = new ArrayList<String>();
            } else if (c != '\r') {
                field.append(c);
            }
            i++;
        }
        if (field.length() > 0 || !row.isEmpty()) {
            if (row.size() < maxCols) row.add(field.toString());
            if (rows.size() < maxRows) rows.add(row);
            else truncated = true;
        }
        if (rows.isEmpty()) return wrapHtml("<p>Arquivo vazio.</p>");
        int cols = 0;
        for (List<String> r : rows) cols = Math.max(cols, r.size());
        StringBuilder out = new StringBuilder("<table>");
        for (List<String> r : rows) {
            out.append("<tr>");
            for (int c = 0; c < cols; c++) {
                String val = c < r.size() ? r.get(c) : "";
                out.append("<td>").append(escape(val)).append("</td>");
            }
            out.append("</tr>");
        }
        out.append("</table>");
        if (truncated) {
            out.append("<p class=\"note\">Tabela limitada às primeiras 500 linhas e 50 colunas.</p>");
        }
        return wrapHtml(out.toString());
    }

    // ---------------------------------------------------------------- RTF

    private static final Set<String> RTF_SKIP = new HashSet<String>(java.util.Arrays.asList(
            "fonttbl", "colortbl", "stylesheet", "info", "pict", "object", "header", "footer",
            "headerl", "headerr", "headerf", "footerl", "footerr", "footerf", "listtable",
            "listoverridetable", "rsidtbl", "generator", "xmlnstbl", "themedata",
            "colorschememapping", "latentstyles", "datastore", "filetbl", "revtbl", "fldinst",
            "panose", "fchars", "lchars", "mmathPr", "wgrffmtfilter", "blipuid", "nonshppict",
            "shpinst", "nextgraphic"));

    private static char cp1252(int b) {
        switch (b) {
            case 0x80: return '\u20AC';
            case 0x82: return '\u201A';
            case 0x83: return '\u0192';
            case 0x84: return '\u201E';
            case 0x85: return '\u2026';
            case 0x86: return '\u2020';
            case 0x87: return '\u2021';
            case 0x88: return '\u02C6';
            case 0x89: return '\u2030';
            case 0x8A: return '\u0160';
            case 0x8B: return '\u2039';
            case 0x8C: return '\u0152';
            case 0x8E: return '\u017D';
            case 0x91: return '\u2018';
            case 0x92: return '\u2019';
            case 0x93: return '\u201C';
            case 0x94: return '\u201D';
            case 0x95: return '\u2022';
            case 0x96: return '\u2013';
            case 0x97: return '\u2014';
            case 0x98: return '\u02DC';
            case 0x99: return '\u2122';
            case 0x9A: return '\u0161';
            case 0x9B: return '\u203A';
            case 0x9C: return '\u0153';
            case 0x9E: return '\u017E';
            case 0x9F: return '\u0178';
            default: return (char) b;
        }
    }

    private static String rtfToText(String rtf) {
        StringBuilder out = new StringBuilder();
        ArrayDeque<Boolean> stack = new ArrayDeque<Boolean>();
        boolean skip = false;
        int i = 0;
        int len = rtf.length();
        while (i < len) {
            char c = rtf.charAt(i);
            if (c == '{') {
                stack.push(skip);
                i++;
            } else if (c == '}') {
                if (!stack.isEmpty()) skip = stack.pop();
                i++;
            } else if (c == '\\') {
                i++;
                if (i >= len) break;
                char n = rtf.charAt(i);
                if (n == '\\' || n == '{' || n == '}') {
                    if (!skip) out.append(n);
                    i++;
                } else if (n == '\'') {
                    if (i + 2 < len) {
                        try {
                            int val = Integer.parseInt(rtf.substring(i + 1, i + 3), 16);
                            if (!skip) out.append(cp1252(val));
                        } catch (Throwable ignored) {
                        }
                        i += 3;
                    } else {
                        i++;
                    }
                } else if (n == '*') {
                    skip = true;
                    i++;
                } else if (n == '~') {
                    if (!skip) out.append(' ');
                    i++;
                } else if (n == '-') {
                    i++;
                } else if (n == '_') {
                    if (!skip) out.append('-');
                    i++;
                } else if (n == '\r' || n == '\n') {
                    if (!skip) out.append(' ');
                    i++;
                } else {
                    int start = i;
                    while (i < len && Character.isLetter(rtf.charAt(i))) i++;
                    String word = rtf.substring(start, i).toLowerCase(Locale.US);
                    boolean hasParam = false;
                    int param = 0;
                    if (i < len && (rtf.charAt(i) == '-' || Character.isDigit(rtf.charAt(i)))) {
                        hasParam = true;
                        int sign = 1;
                        if (rtf.charAt(i) == '-') {
                            sign = -1;
                            i++;
                        }
                        int pstart = i;
                        while (i < len && Character.isDigit(rtf.charAt(i))) i++;
                        try {
                            param = sign * Integer.parseInt(rtf.substring(pstart, i));
                        } catch (Throwable ignored) {
                        }
                    }
                    if (i < len && rtf.charAt(i) == ' ') i++;
                    if (RTF_SKIP.contains(word)) {
                        skip = true;
                    } else if (!skip) {
                        if ("par".equals(word) || "line".equals(word)) {
                            out.append('\n');
                        } else if ("tab".equals(word)) {
                            out.append(' ');
                        } else if ("u".equals(word)) {
                            if (hasParam) {
                                int cp = param < 0 ? param + 65536 : param;
                                out.append((char) cp);
                                if (i < len) {
                                    char next = rtf.charAt(i);
                                    if (next != '\\' && next != '{' && next != '}' && next != '\n'
                                            && next != '\r') {
                                        i++;
                                    }
                                }
                            }
                        } else if ("emdash".equals(word)) {
                            out.append('\u2014');
                        } else if ("endash".equals(word)) {
                            out.append('\u2013');
                        } else if ("bullet".equals(word)) {
                            out.append('\u2022');
                        } else if ("lquote".equals(word)) {
                            out.append('\u2018');
                        } else if ("rquote".equals(word)) {
                            out.append('\u2019');
                        } else if ("ldblquote".equals(word)) {
                            out.append('\u201C');
                        } else if ("rdblquote".equals(word)) {
                            out.append('\u201D');
                        }
                    }
                }
            } else if (c == '\r' || c == '\n') {
                i++;
            } else {
                if (!skip) out.append(c);
                i++;
            }
        }
        return out.toString();
    }

    private static String rtfToParagraphs(String rtf) {
        String text = rtfToText(rtf);
        StringBuilder body = new StringBuilder();
        String[] lines = text.split("\n", -1);
        for (String line : lines) {
            String trimmed = line.trim();
            if (trimmed.length() == 0) continue;
            body.append("<p>").append(escape(trimmed)).append("</p>");
        }
        if (body.length() == 0) body.append("<p>Documento vazio.</p>");
        return body.toString();
    }

    // ---------------------------------------------------------------- Markdown

    private static String renderInlineMarkdown(String text) {
        String s = escape(text);
        s = s.replaceAll("`([^`]+)`", "<code>$1</code>");
        s = s.replaceAll("\\*\\*(.+?)\\*\\*", "<strong>$1</strong>");
        s = s.replaceAll("__(.+?)__", "<strong>$1</strong>");
        s = s.replaceAll("~~(.+?)~~", "<del>$1</del>");
        s = s.replaceAll("(?<!\\*)\\*([^*]+?)\\*(?!\\*)", "<em>$1</em>");
        Pattern link = Pattern.compile("\\[([^\\]]+)\\]\\(([^)]+)\\)");
        try {
            Matcher m = link.matcher(s);
            StringBuffer sb = new StringBuffer();
            while (m.find()) {
                m.appendReplacement(sb, Matcher.quoteReplacement(m.group(1)));
            }
            m.appendTail(sb);
            s = sb.toString();
        } catch (Throwable ignored) {
        }
        return s;
    }

    private static String renderMarkdown(String md) {
        StringBuilder out = new StringBuilder();
        String[] lines = md.replace("\r\n", "\n").replace('\r', '\n').split("\n", -1);
        boolean inCode = false;
        StringBuilder codeBuf = new StringBuilder();
        StringBuilder paraBuf = new StringBuilder();
        for (String raw : lines) {
            String line = raw;
            String trimmed = line.trim();
            if (trimmed.startsWith("```")) {
                if (inCode) {
                    out.append("<pre>").append(escape(codeBuf.toString())).append("</pre>");
                    codeBuf.setLength(0);
                    inCode = false;
                } else {
                    if (paraBuf.length() > 0) {
                        out.append("<p>").append(renderInlineMarkdown(paraBuf.toString().trim()))
                                .append("</p>");
                        paraBuf.setLength(0);
                    }
                    inCode = true;
                }
                continue;
            }
            if (inCode) {
                codeBuf.append(line).append('\n');
                continue;
            }
            if (trimmed.length() == 0) {
                if (paraBuf.length() > 0) {
                    out.append("<p>").append(renderInlineMarkdown(paraBuf.toString().trim()))
                            .append("</p>");
                    paraBuf.setLength(0);
                }
                continue;
            }
            if (trimmed.startsWith("#")) {
                int level = 0;
                while (level < trimmed.length() && trimmed.charAt(level) == '#' && level < 4) level++;
                if (level > 0 && level < trimmed.length() && trimmed.charAt(level) == ' ') {
                    if (paraBuf.length() > 0) {
                        out.append("<p>").append(renderInlineMarkdown(paraBuf.toString().trim()))
                                .append("</p>");
                        paraBuf.setLength(0);
                    }
                    String heading = trimmed.substring(level + 1).trim();
                    out.append("<h").append(level).append('>')
                            .append(renderInlineMarkdown(heading))
                            .append("</h").append(level).append('>');
                    continue;
                }
            }
            if (trimmed.startsWith(">")) {
                if (paraBuf.length() > 0) {
                    out.append("<p>").append(renderInlineMarkdown(paraBuf.toString().trim()))
                            .append("</p>");
                    paraBuf.setLength(0);
                }
                StringBuilder quote = new StringBuilder();
                String q = trimmed;
                while (q.startsWith(">")) q = q.substring(1).trim();
                quote.append(q);
                out.append("<blockquote>").append(renderInlineMarkdown(quote.toString()))
                        .append("</blockquote>");
                continue;
            }
            if (trimmed.startsWith("- ") || trimmed.startsWith("* ") || trimmed.startsWith("+ ")) {
                if (paraBuf.length() > 0) {
                    out.append("<p>").append(renderInlineMarkdown(paraBuf.toString().trim()))
                            .append("</p>");
                    paraBuf.setLength(0);
                }
                out.append("<p class=\"li\">&#8226; ")
                        .append(renderInlineMarkdown(trimmed.substring(2).trim())).append("</p>");
                continue;
            }
            if (trimmed.matches("^\\d+\\.\\s+.*")) {
                if (paraBuf.length() > 0) {
                    out.append("<p>").append(renderInlineMarkdown(paraBuf.toString().trim()))
                            .append("</p>");
                    paraBuf.setLength(0);
                }
                int dot = trimmed.indexOf('.');
                String num = trimmed.substring(0, dot);
                String rest = trimmed.substring(dot + 1).trim();
                out.append("<p class=\"li\">").append(num).append(". ")
                        .append(renderInlineMarkdown(rest)).append("</p>");
                continue;
            }
            if (trimmed.equals("---") || trimmed.equals("***") || trimmed.equals("___")) {
                if (paraBuf.length() > 0) {
                    out.append("<p>").append(renderInlineMarkdown(paraBuf.toString().trim()))
                            .append("</p>");
                    paraBuf.setLength(0);
                }
                out.append("<hr>");
                continue;
            }
            if (paraBuf.length() > 0) paraBuf.append(' ');
            paraBuf.append(line);
        }
        if (inCode) {
            out.append("<pre>").append(escape(codeBuf.toString())).append("</pre>");
        }
        if (paraBuf.length() > 0) {
            out.append("<p>").append(renderInlineMarkdown(paraBuf.toString().trim())).append("</p>");
        }
        if (out.length() == 0) out.append("<p>Documento vazio.</p>");
        return out.toString();
    }

    // ---------------------------------------------------------------- SVG

    private static String renderSvg(String svg) {
        String cleaned = svg.replaceAll("(?s)^\\s*<\\?xml[^>]*\\?>", "")
                .replaceAll("(?is)^\\s*<!DOCTYPE[^>]*>", "").trim();
        if (!cleaned.toLowerCase(Locale.US).contains("<svg")) {
            return wrapHtml("<p>" + escape(svg) + "</p>");
        }
        return wrapHtml("<div class=\"svgwrap\">" + cleaned + "</div>");
    }
}
