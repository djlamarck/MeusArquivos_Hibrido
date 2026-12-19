package com.mod.meusarquivos;

import android.content.ContentProvider;
import android.content.ContentValues;
import android.content.Context;
import android.database.Cursor;
import android.database.MatrixCursor;
import android.net.Uri;
import android.os.Environment;
import android.os.ParcelFileDescriptor;
import android.provider.OpenableColumns;
import android.util.Base64;

import java.io.File;
import java.io.FileNotFoundException;
import java.nio.charset.StandardCharsets;

public class LocalFileProvider extends ContentProvider {

    public static final String AUTHORITY = "com.mod.meusarquivos.files";

    public static Uri getUriForFile(Context context, File file) {
        try {
            String encoded = Base64.encodeToString(
                    file.getAbsolutePath().getBytes(StandardCharsets.UTF_8),
                    Base64.URL_SAFE | Base64.NO_WRAP | Base64.NO_PADDING);
            return Uri.parse("content://" + AUTHORITY + "/f/" + encoded);
        } catch (Throwable t) {
            return Uri.fromFile(file);
        }
    }

    private static File fileForUri(Uri uri) throws FileNotFoundException {
        String encoded = uri.getLastPathSegment();
        if (encoded == null) {
            throw new FileNotFoundException("URI invalida");
        }
        try {
            byte[] bytes = Base64.decode(encoded, Base64.URL_SAFE | Base64.NO_WRAP | Base64.NO_PADDING);
            String path = new String(bytes, StandardCharsets.UTF_8);
            File file = new File(path);
            String canonical = file.getCanonicalPath();
            String root = Environment.getExternalStorageDirectory().getCanonicalPath();
            if (!canonical.startsWith(root + File.separator) && !canonical.startsWith(root + "/")) {
                throw new SecurityException("Acesso negado");
            }
            if (!file.exists() || !file.isFile()) {
                throw new FileNotFoundException("Arquivo nao encontrado");
            }
            return file;
        } catch (FileNotFoundException e) {
            throw e;
        } catch (Exception e) {
            throw new FileNotFoundException("Arquivo invalido");
        }
    }

    @Override
    public boolean onCreate() {
        return true;
    }

    @Override
    public String getType(Uri uri) {
        try {
            return FileUtils.mime(fileForUri(uri));
        } catch (Exception e) {
            return "application/octet-stream";
        }
    }

    @Override
    public Cursor query(Uri uri, String[] projection, String selection,
                        String[] selectionArgs, String sortOrder) {
        try {
            File file = fileForUri(uri);
            String[] cols = projection != null ? projection
                    : new String[]{OpenableColumns.DISPLAY_NAME, OpenableColumns.SIZE};
            MatrixCursor cursor = new MatrixCursor(cols, 1);
            Object[] row = new Object[cols.length];
            for (int i = 0; i < cols.length; i++) {
                if (OpenableColumns.DISPLAY_NAME.equals(cols[i])) {
                    row[i] = file.getName();
                } else if (OpenableColumns.SIZE.equals(cols[i])) {
                    row[i] = file.length();
                } else {
                    row[i] = null;
                }
            }
            cursor.addRow(row);
            return cursor;
        } catch (Exception e) {
            return null;
        }
    }

    @Override
    public ParcelFileDescriptor openFile(Uri uri, String mode) throws FileNotFoundException {
        if (mode == null || !mode.equals("r")) {
            throw new SecurityException("Somente leitura");
        }
        File file = fileForUri(uri);
        return ParcelFileDescriptor.open(file, ParcelFileDescriptor.MODE_READ_ONLY);
    }

    @Override
    public Uri insert(Uri uri, ContentValues values) {
        return null;
    }

    @Override
    public int delete(Uri uri, String selection, String[] selectionArgs) {
        return 0;
    }

    @Override
    public int update(Uri uri, ContentValues values, String selection, String[] selectionArgs) {
        return 0;
    }
}
