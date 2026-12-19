package com.mod.meusarquivos;

import android.content.Context;
import android.content.Intent;
import android.net.Uri;
import android.webkit.MimeTypeMap;

import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.nio.charset.StandardCharsets;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Date;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;

public final class FileUtils {

    public static final String CAT_IMAGE = "image";
    public static final String CAT_VIDEO = "video";
    public static final String CAT_AUDIO = "audio";
    public static final String CAT_TEXT = "text";
    public static final String CAT_DOCUMENT = "document";
    public static final String CAT_PDF = "pdf";
    public static final String CAT_APK = "apk";
    public static final String CAT_ARCHIVE = "archive";
    public static final String CAT_OTHER = "other";

    private static final Set<String> IMAGE = new HashSet<String>(Arrays.asList(
            "jpg", "jpeg", "png", "gif", "webp", "bmp", "heic", "heif"));
    private static final Set<String> VIDEO = new HashSet<String>(Arrays.asList(
            "mp4", "mkv", "webm", "3gp", "3g2", "avi", "mov", "m4v", "ts", "flv", "mpg", "mpeg"));
    private static final Set<String> AUDIO = new HashSet<String>(Arrays.asList(
            "mp3", "wav", "ogg", "oga", "m4a", "aac", "flac", "opus", "mid", "midi", "amr"));
    private static final Set<String> TEXT = new HashSet<String>(Arrays.asList(
            "txt", "json", "xml", "log", "ini", "cfg", "conf", "yml", "yaml",
            "css", "js", "java", "kt", "kts", "py", "sh", "bash", "smali", "srt", "vtt",
            "properties", "gradle", "sql", "bat", "c", "h", "cpp", "hpp", "m", "swift"));
    private static final Set<String> DOCUMENT = new HashSet<String>(Arrays.asList(
            "docx", "xlsx", "pptx", "odt", "ods", "odp", "rtf", "epub", "fb2",
            "xps", "oxps", "html", "htm", "svg", "csv", "tsv", "md", "markdown"));
    private static final Set<String> OFFICE = new HashSet<String>(Arrays.asList(
            "docx", "xlsx", "pptx", "odt", "ods", "odp", "rtf"));
    private static final Set<String> WEB = new HashSet<String>(Arrays.asList(
            "html", "htm", "svg"));
    private static final Set<String> MUPDF = new HashSet<String>(Arrays.asList(
            "pdf", "epub", "fb2", "xps", "oxps", "cbz"));
    private static final Set<String> ARCHIVE = new HashSet<String>(Arrays.asList(
            "zip", "rar", "7z", "tar", "gz", "bz2", "xz", "cbz", "cbr"));

    private FileUtils() {
    }

    public static String extension(File f) {
        String name = f.getName();
        int dot = name.lastIndexOf('.');
        if (dot <= 0 || dot == name.length() - 1) {
            return "";
        }
        return name.substring(dot + 1).toLowerCase(Locale.US);
    }

    public static String category(File f) {
        if (f.isDirectory()) {
            return "dir";
        }
        String ext = extension(f);
        if (IMAGE.contains(ext)) return CAT_IMAGE;
        if (VIDEO.contains(ext)) return CAT_VIDEO;
        if (AUDIO.contains(ext)) return CAT_AUDIO;
        if ("pdf".equals(ext)) return CAT_PDF;
        if ("apk".equals(ext)) return CAT_APK;
        if (DOCUMENT.contains(ext)) return CAT_DOCUMENT;
        if (TEXT.contains(ext)) return CAT_TEXT;
        if (ARCHIVE.contains(ext)) return CAT_ARCHIVE;
        return CAT_OTHER;
    }

    public static boolean isMupdf(File f) {
        return MUPDF.contains(extension(f));
    }

    public static boolean isOffice(File f) {
        return OFFICE.contains(extension(f));
    }

    public static boolean isWeb(File f) {
        return WEB.contains(extension(f));
    }

    public static boolean isCsv(File f) {
        String ext = extension(f);
        return "csv".equals(ext) || "tsv".equals(ext);
    }

    public static boolean isMarkdown(File f) {
        String ext = extension(f);
        return "md".equals(ext) || "markdown".equals(ext);
    }

    public static boolean isTextFile(File f) {
        return TEXT.contains(extension(f));
    }

    public static boolean isDocumentFile(File f) {
        String cat = category(f);
        return CAT_PDF.equals(cat) || CAT_DOCUMENT.equals(cat) || CAT_TEXT.equals(cat);
    }

    public static String mime(File f) {
        String ext = extension(f);
        if ("apk".equals(ext)) return "application/vnd.android.package-archive";
        if ("pdf".equals(ext)) return "application/pdf";
        if ("docx".equals(ext)) return "application/vnd.openxmlformats-officedocument.wordprocessingml.document";
        if ("xlsx".equals(ext)) return "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet";
        if ("pptx".equals(ext)) return "application/vnd.openxmlformats-officedocument.presentationml.presentation";
        if ("odt".equals(ext)) return "application/vnd.oasis.opendocument.text";
        if ("ods".equals(ext)) return "application/vnd.oasis.opendocument.spreadsheet";
        if ("odp".equals(ext)) return "application/vnd.oasis.opendocument.presentation";
        if ("rtf".equals(ext)) return "application/rtf";
        if ("epub".equals(ext)) return "application/epub+zip";
        if ("fb2".equals(ext)) return "application/x-fictionbook+xml";
        if ("svg".equals(ext)) return "image/svg+xml";
        if ("md".equals(ext) || "markdown".equals(ext)) return "text/markdown";
        if ("tsv".equals(ext)) return "text/tab-separated-values";
        if ("mkv".equals(ext)) return "video/x-matroska";
        if ("ts".equals(ext)) return "video/mp2t";
        if ("flv".equals(ext)) return "video/x-flv";
        if ("heic".equals(ext)) return "image/heic";
        if ("heif".equals(ext)) return "image/heif";
        if ("opus".equals(ext)) return "audio/opus";
        if ("flac".equals(ext)) return "audio/flac";
        if ("7z".equals(ext)) return "application/x-7z-compressed";
        if ("rar".equals(ext)) return "application/vnd.rar";
        if ("cbz".equals(ext)) return "application/vnd.comicbook+zip";
        if ("cbr".equals(ext)) return "application/vnd.comicbook-rar";
        if ("xps".equals(ext)) return "application/vnd.ms-xpsdocument";
        if ("oxps".equals(ext)) return "application/oxps";
        if ("html".equals(ext) || "htm".equals(ext)) return "text/html";
        if (TEXT.contains(ext) || DOCUMENT.contains(ext) || IMAGE.contains(ext)
                || VIDEO.contains(ext) || AUDIO.contains(ext)) {
            if ("json".equals(ext)) return "application/json";
            if ("xml".equals(ext)) return "text/xml";
            if ("csv".equals(ext)) return "text/csv";
            String fromMap = MimeTypeMap.getSingleton().getMimeTypeFromExtension(ext);
            if (fromMap != null) return fromMap;
            return "text/plain";
        }
        String fromMap = ext.length() > 0
                ? MimeTypeMap.getSingleton().getMimeTypeFromExtension(ext) : null;
        return fromMap != null ? fromMap : "application/octet-stream";
    }

    public static String formatSize(long bytes) {
        if (bytes < 1024) return bytes + " B";
        double v = bytes / 1024.0;
        if (v < 1024) return String.format(Locale.US, "%.1f KB", v);
        v /= 1024.0;
        if (v < 1024) return String.format(Locale.US, "%.1f MB", v);
        v /= 1024.0;
        return String.format(Locale.US, "%.2f GB", v);
    }

    public static String formatDate(long millis) {
        return new SimpleDateFormat("dd/MM/yyyy HH:mm", Locale.getDefault()).format(new Date(millis));
    }

    public static String iconLabel(File f) {
        if (f.isDirectory()) return "DIR";
        String ext = extension(f);
        if (ext.isEmpty()) return "ARQ";
        if ("jpg".equals(ext) || "jpeg".equals(ext)) return "JPG";
        if ("png".equals(ext)) return "PNG";
        if ("docx".equals(ext)) return "DOC";
        if ("xlsx".equals(ext)) return "XLS";
        if ("pptx".equals(ext)) return "PPT";
        if ("md".equals(ext) || "markdown".equals(ext)) return "MD";
        if (ext.length() > 4) ext = ext.substring(0, 4);
        return ext.toUpperCase(Locale.US);
    }

    public static int iconColor(File f) {
        if (f.isDirectory()) return 0xFFF9A825;
        String cat = category(f);
        if (CAT_IMAGE.equals(cat)) return 0xFF2E7D32;
        if (CAT_VIDEO.equals(cat)) return 0xFFC62828;
        if (CAT_AUDIO.equals(cat)) return 0xFF6A1B9A;
        if (CAT_PDF.equals(cat)) return 0xFFD84315;
        if (CAT_APK.equals(cat)) return 0xFF00838F;
        if (CAT_ARCHIVE.equals(cat)) return 0xFF5D4037;
        if (CAT_DOCUMENT.equals(cat) || CAT_TEXT.equals(cat)) return 0xFF1565C0;
        return 0xFF546E7A;
    }

    public static boolean openWith(Context context, File file) {
        try {
            Uri uri = LocalFileProvider.getUriForFile(context, file);
            Intent intent = new Intent(Intent.ACTION_VIEW);
            intent.setDataAndType(uri, mime(file));
            intent.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
            Intent chooser = Intent.createChooser(intent, "Abrir com");
            if (!(context instanceof android.app.Activity)) {
                chooser.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            }
            context.startActivity(chooser);
            return true;
        } catch (Throwable t) {
            return false;
        }
    }

    public static boolean share(Context context, File file) {
        try {
            Uri uri = LocalFileProvider.getUriForFile(context, file);
            Intent intent = new Intent(Intent.ACTION_SEND);
            intent.setType(mime(file));
            intent.putExtra(Intent.EXTRA_STREAM, uri);
            intent.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
            Intent chooser = Intent.createChooser(intent, "Compartilhar");
            if (!(context instanceof android.app.Activity)) {
                chooser.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            }
            context.startActivity(chooser);
            return true;
        } catch (Throwable t) {
            return false;
        }
    }

    public static void recordOpen(Context context, File file) {
        if (file == null) return;
        try {
            List<String> lines = new ArrayList<String>();
            lines.add(file.getAbsolutePath());
            File store = new File(context.getFilesDir(), "recents.txt");
            if (store.exists()) {
                String old = readSmall(store, 64 * 1024);
                if (old != null) {
                    for (String line : old.split("\n")) {
                        if (line.length() > 0 && !line.equals(file.getAbsolutePath())
                                && lines.size() < 30) {
                            lines.add(line);
                        }
                    }
                }
            }
            StringBuilder out = new StringBuilder();
            for (String line : lines) {
                out.append(line).append('\n');
            }
            FileOutputStream fos = new FileOutputStream(store);
            fos.write(out.toString().getBytes(StandardCharsets.UTF_8));
            fos.close();
        } catch (Throwable ignored) {
        }
    }

    public static List<File> getRecents(Context context) {
        List<File> result = new ArrayList<File>();
        try {
            File store = new File(context.getFilesDir(), "recents.txt");
            if (!store.exists()) return result;
            String data = readSmall(store, 64 * 1024);
            if (data == null) return result;
            for (String line : data.split("\n")) {
                if (line.length() == 0) continue;
                File f = new File(line);
                if (f.exists() && f.isFile()) result.add(f);
                if (result.size() >= 30) break;
            }
        } catch (Throwable ignored) {
        }
        return result;
    }

    public static String readSmall(File file, int maxBytes) {
        FileInputStream in = null;
        try {
            in = new FileInputStream(file);
            byte[] buf = new byte[Math.min(maxBytes, 64 * 1024)];
            java.io.ByteArrayOutputStream out = new java.io.ByteArrayOutputStream();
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
            return null;
        } finally {
            if (in != null) {
                try {
                    in.close();
                } catch (Throwable ignored) {
                }
            }
        }
    }
}
