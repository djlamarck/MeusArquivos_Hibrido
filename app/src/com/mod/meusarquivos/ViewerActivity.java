package com.mod.meusarquivos;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.DialogInterface;
import android.content.Intent;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Color;
import android.graphics.Matrix;
import android.graphics.RectF;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.media.AudioAttributes;
import android.media.ExifInterface;
import android.media.MediaPlayer;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.provider.Settings;
import android.text.InputType;
import android.text.TextUtils;
import android.util.SparseArray;
import android.view.GestureDetector;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewGroup;
import android.view.ViewTreeObserver;
import android.webkit.WebResourceRequest;
import android.webkit.WebSettings;
import android.webkit.WebView;
import android.webkit.WebViewClient;
import android.widget.Button;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.SeekBar;
import android.widget.TextView;
import android.widget.Toast;
import android.widget.VideoView;

import com.artifex.mupdf.fitz.Context;
import com.artifex.mupdf.fitz.Document;
import com.artifex.mupdf.fitz.Page;
import com.artifex.mupdf.fitz.Quad;
import com.artifex.mupdf.fitz.android.AndroidDrawDevice;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileInputStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public class ViewerActivity extends Activity {

    public static final String EXTRA_PATH = "path";

    private File file;
    private final List<File> playlist = new ArrayList<File>();
    private int playlistIndex = -1;
    private LinearLayout content;
    private Handler handler;
    private volatile boolean destroyed = false;

    private VideoView videoView;
    private int videoPosition = 0;
    private boolean videoPlaying = false;

    private MediaPlayer mediaPlayer;
    private GlyphView audioPlayGlyph;
    private SeekBar audioSeek;
    private TextView audioTime;
    private int audioDuration = 0;
    private boolean audioUpdating = false;

    private ExecutorService mupdfExecutor;
    private Document mupdfDoc;
    private int mupdfPageCount = 0;
    private int mupdfRenderSeq = 0;
    private int mupdfSearchSeq = 0;
    private boolean mupdfContextReady = false;
    private int mupdfScreenW = 0;

    private PdfZoomView mupdfZoomView;
    private boolean viewportRenderScheduled = false;
    private LinearLayout mupdfPages;
    private final SparseArray<PdfSlot> mupdfSlots = new SparseArray<>();

    private final List<SearchHit> mupdfSearchHits = new ArrayList<SearchHit>();
    private int mupdfHitIndex = -1;
    private LinearLayout mupdfHitBar;
    private TextView mupdfHitInfo;

    private WebView webView;
    private int webSeq = 0;
    private int webLoadSeq = 0;
    private boolean pagedDocument = false;
    private int docPageCount = 1;
    private int docCurrentPage = 1;
    private TextView docPageLabel;

    private GlyphView videoPlayGlyph;
    private View videoBottomControls;
    private Runnable videoAutoHide;
    private GlyphView pdfSearchBtn;
    private GlyphView editBtn;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        ThemeUtils.applyTheme(this);
        super.onCreate(savedInstanceState);
        ThemeUtils.applyBars(this);
        handler = new Handler(Looper.getMainLooper());
        mupdfScreenW = getResources().getDisplayMetrics().widthPixels;

        String path = getIntent() != null ? getIntent().getStringExtra(EXTRA_PATH) : null;
        if (path == null) {
            finish();
            return;
        }
        file = new File(path);
        buildPlaylist();

        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundColor(c(ThemeUtils.COLOR_BG));
        root.addView(buildTopBar(), new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, dp(48)));

        content = new LinearLayout(this);
        content.setOrientation(LinearLayout.VERTICAL);
        content.setBackgroundColor(c(ThemeUtils.COLOR_SURFACE));
        root.addView(content, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));
        setContentView(root);

        if (!file.exists() || !file.isFile()) {
            showMessage("Arquivo não encontrado.", false);
            return;
        }

        try {
            if (FileUtils.isMupdf(file)) {
                showMupdf();
                return;
            }
            if (FileUtils.isOffice(file) || FileUtils.isWeb(file)
                    || FileUtils.isCsv(file) || FileUtils.isMarkdown(file)) {
                showWebPreview();
                return;
            }
            String category = FileUtils.category(file);
            if (FileUtils.CAT_IMAGE.equals(category)) {
                showImage();
            } else if (FileUtils.CAT_TEXT.equals(category)) {
                showText();
            } else if (FileUtils.CAT_VIDEO.equals(category)) {
                showVideo();
            } else if (FileUtils.CAT_AUDIO.equals(category)) {
                showAudio();
            } else if (FileUtils.CAT_PDF.equals(category)) {
                showPdfUnsupported();
            } else if (FileUtils.CAT_APK.equals(category)) {
                showApk();
            } else {
                showUnsupported();
            }
        } catch (Throwable t) {
            showMessage("Não foi possível abrir este arquivo.\nUse \"Abrir com\".", true);
        }
    }

    private int c(int which) {
        return ThemeUtils.get(this, which);
    }

    private int dp(int value) {
        return Math.round(value * getResources().getDisplayMetrics().density);
    }

    private GradientDrawable rounded(int color, float radiusDp) {
        GradientDrawable d = new GradientDrawable();
        d.setColor(color);
        d.setCornerRadius(Math.round(radiusDp * getResources().getDisplayMetrics().density));
        return d;
    }

    private View buildTopBar() {
        LinearLayout bar = new LinearLayout(this);
        bar.setOrientation(LinearLayout.HORIZONTAL);
        bar.setGravity(Gravity.CENTER_VERTICAL);
        bar.setBackground(ThemeUtils.glass(this, 0));
        bar.setPadding(dp(4), 0, dp(4), 0);

        GlyphView back = new GlyphView(this);
        back.setGlyph(GlyphView.BACK, c(ThemeUtils.COLOR_TEXT_DARK));
        back.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                finish();
            }
        });
        bar.addView(back, new LinearLayout.LayoutParams(dp(36), dp(36)));

        TextView title = new TextView(this);
        title.setText(file != null ? file.getName() : "");
        title.setTextColor(c(ThemeUtils.COLOR_TEXT_DARK));
        title.setTextSize(16);
        title.setTypeface(Typeface.DEFAULT_BOLD);
        title.setSingleLine(true);
        title.setEllipsize(TextUtils.TruncateAt.MIDDLE);
        LinearLayout.LayoutParams titleLp = new LinearLayout.LayoutParams(
                0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        titleLp.leftMargin = dp(6);
        bar.addView(title, titleLp);

        TextView openWith = new TextView(this);
        openWith.setText("Abrir com");
        openWith.setTextColor(c(ThemeUtils.COLOR_ACCENT));
        openWith.setTextSize(13);
        openWith.setPadding(dp(8), dp(8), dp(8), dp(8));
        openWith.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                openWithExternal();
            }
        });
        bar.addView(openWith);

        GlyphView pdfSearch = new GlyphView(this);
        pdfSearch.setGlyph(GlyphView.SEARCH, c(ThemeUtils.COLOR_TEXT_DARK));
        pdfSearch.setVisibility(View.GONE);
        pdfSearch.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                showPdfSearch();
            }
        });
        bar.addView(pdfSearch, new LinearLayout.LayoutParams(dp(36), dp(36)));
        pdfSearchBtn = pdfSearch;

        editBtn = new GlyphView(this);
        editBtn.setGlyph(GlyphView.PENCIL, c(ThemeUtils.COLOR_TEXT_DARK));
        editBtn.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                openEditor();
            }
        });
        editBtn.setVisibility(canEdit(file) ? View.VISIBLE : View.GONE);
        bar.addView(editBtn, new LinearLayout.LayoutParams(dp(36), dp(36)));
        return bar;
    }

    private void openWithExternal() {
        if (file == null) return;
        if (!FileUtils.openWith(this, file)) {
            toast("Nenhum aplicativo disponível para abrir este arquivo");
        }
    }

    private boolean canEdit(File f) {
        if (f == null || !f.isFile()) return false;
        if ("docx".equals(FileUtils.extension(f))) return true;
        return FileUtils.isTextFile(f) || FileUtils.isCsv(f)
                || FileUtils.isMarkdown(f) || FileUtils.isWeb(f);
    }

    private String readFileText(File f) throws Exception {
        FileInputStream in = new FileInputStream(f);
        try {
            ByteArrayOutputStream out = new ByteArrayOutputStream();
            byte[] buffer = new byte[8192];
            int read;
            while ((read = in.read(buffer)) > 0) {
                out.write(buffer, 0, read);
            }
            return new String(out.toByteArray(), StandardCharsets.UTF_8);
        } finally {
            try { in.close(); } catch (Throwable ignored) {}
        }
    }

    private void writeFileText(File f, String text) throws Exception {
        java.io.FileOutputStream out = new java.io.FileOutputStream(f);
        try {
            out.write(text.getBytes(StandardCharsets.UTF_8));
        } finally {
            try { out.close(); } catch (Throwable ignored) {}
        }
    }

    private void openEditor() {
        if (!canEdit(file)) return;
        final String ext = FileUtils.extension(file);
        String text;
        try {
            if ("docx".equals(ext)) {
                text = DocxEditor.readText(file);
            } else {
                text = readFileText(file);
            }
        } catch (Throwable t) {
            toast("Não foi possível abrir para edição");
            return;
        }

        LinearLayout panel = new LinearLayout(this);
        panel.setOrientation(LinearLayout.VERTICAL);
        panel.setPadding(dp(16), dp(4), dp(16), 0);

        TextView hint = new TextView(this);
        hint.setText(file.getName());
        hint.setTextColor(c(ThemeUtils.COLOR_TEXT_GRAY));
        hint.setTextSize(12);
        hint.setPadding(dp(4), 0, 0, dp(6));
        panel.addView(hint);

        final EditText editor = new EditText(this);
        editor.setText(text);
        editor.setTextColor(c(ThemeUtils.COLOR_TEXT_DARK));
        editor.setHintTextColor(c(ThemeUtils.COLOR_TEXT_GRAY));
        editor.setBackgroundColor(Color.TRANSPARENT);
        editor.setGravity(Gravity.TOP | Gravity.START);
        editor.setInputType(InputType.TYPE_CLASS_TEXT
                | InputType.TYPE_TEXT_FLAG_MULTI_LINE
                | InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS);
        editor.setHorizontallyScrolling(false);
        editor.setTextSize(14);
        editor.setTypeface(Typeface.MONOSPACE);
        int editorHeight = Math.max(dp(220),
                (int) (getResources().getDisplayMetrics().heightPixels * 0.55f));
        panel.addView(editor, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, editorHeight));

        new AlertDialog.Builder(this)
                .setTitle("Editar documento")
                .setView(panel)
                .setNegativeButton("Cancelar", null)
                .setPositiveButton("Salvar", new DialogInterface.OnClickListener() {
                    @Override
                    public void onClick(DialogInterface dialog, int which) {
                        String edited = editor.getText() != null ? editor.getText().toString() : "";
                        try {
                            if ("docx".equals(ext)) {
                                DocxEditor.writeText(file, edited);
                            } else {
                                writeFileText(file, edited);
                            }
                            toast("Arquivo salvo");
                            recreate();
                        } catch (Throwable t) {
                            toast("Não foi possível salvar o arquivo");
                        }
                    }
                })
                .show();
    }

    private void toast(String message) {
        Toast.makeText(this, message, Toast.LENGTH_SHORT).show();
    }

    private void buildPlaylist() {
        playlist.clear();
        File parent = file.getParentFile();
        if (parent != null && parent.isDirectory()) {
            File[] raw = parent.listFiles();
            if (raw != null) {
                for (File f : raw) {
                    if (f != null && f.isFile() && !f.getName().startsWith(".")) {
                        playlist.add(f);
                    }
                }
            }
        }
        sortPlaylist();
        playlistIndex = indexOfFile(file);
        if (playlistIndex < 0) {
            playlist.add(file);
            sortPlaylist();
            playlistIndex = indexOfFile(file);
        }
    }

    private void sortPlaylist() {
        Collections.sort(playlist, new Comparator<File>() {
            @Override
            public int compare(File a, File b) {
                int c = Long.compare(b.lastModified(), a.lastModified());
                if (c != 0) return c;
                return a.getName().compareToIgnoreCase(b.getName());
            }
        });
    }

    private int indexOfFile(File target) {
        if (target == null) return -1;
        String path = target.getAbsolutePath();
        for (int i = 0; i < playlist.size(); i++) {
            if (playlist.get(i).getAbsolutePath().equals(path)) return i;
        }
        return -1;
    }

    private void openSibling(int direction) {
        if (playlist.isEmpty()) buildPlaylist();
        int next = playlistIndex + direction;
        if (next < 0 || next >= playlist.size()) {
            toast(direction < 0 ? "Este é o primeiro arquivo" : "Este é o último arquivo");
            return;
        }
        Intent intent = new Intent(this, ViewerActivity.class);
        intent.putExtra(EXTRA_PATH, playlist.get(next).getAbsolutePath());
        startActivity(intent);
        finish();
    }

    private void showLoading(String message) {
        content.removeAllViews();
        LinearLayout panel = new LinearLayout(this);
        panel.setOrientation(LinearLayout.VERTICAL);
        panel.setGravity(Gravity.CENTER);
        panel.setBackgroundColor(c(ThemeUtils.COLOR_SURFACE));
        panel.setPadding(dp(24), dp(24), dp(24), dp(24));

        TextView text = new TextView(this);
        text.setText(message);
        text.setTextColor(c(ThemeUtils.COLOR_TEXT_GRAY));
        text.setTextSize(15);
        text.setGravity(Gravity.CENTER);
        panel.addView(text, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        content.addView(panel, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
    }

    private void showMessage(String message, boolean withOpenButton) {
        content.removeAllViews();
        LinearLayout panel = new LinearLayout(this);
        panel.setOrientation(LinearLayout.VERTICAL);
        panel.setGravity(Gravity.CENTER);
        panel.setPadding(dp(24), dp(24), dp(24), dp(24));
        panel.setBackgroundColor(c(ThemeUtils.COLOR_SURFACE));

        TextView text = new TextView(this);
        text.setText(message);
        text.setTextColor(c(ThemeUtils.COLOR_TEXT_GRAY));
        text.setTextSize(15);
        text.setGravity(Gravity.CENTER);
        text.setLineSpacing(dp(3), 1f);
        panel.addView(text, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        if (withOpenButton) {
            Button button = new Button(this);
            button.setText("Abrir com");
            button.setTextColor(c(ThemeUtils.COLOR_ICON_HEADER));
            button.setBackground(rounded(c(ThemeUtils.COLOR_ACCENT), 18));
            button.setPadding(dp(16), dp(8), dp(16), dp(8));
            button.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    openWithExternal();
                }
            });
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            lp.topMargin = dp(16);
            panel.addView(button, lp);
        }
        content.addView(panel, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
    }

    private void showUnsupported() {
        content.removeAllViews();
        LinearLayout panel = new LinearLayout(this);
        panel.setOrientation(LinearLayout.VERTICAL);
        panel.setGravity(Gravity.CENTER);
        panel.setPadding(dp(24), dp(24), dp(24), dp(24));
        panel.setBackgroundColor(c(ThemeUtils.COLOR_SURFACE));

        TextView text = new TextView(this);
        text.setText("Pré-visualização não disponível para este arquivo.\n\n"
                + FileUtils.mime(file) + "\n" + FileUtils.formatSize(file.length())
                + "\n\nUse \"Abrir com\" para abrir em outro aplicativo.");
        text.setTextColor(c(ThemeUtils.COLOR_TEXT_GRAY));
        text.setTextSize(15);
        text.setGravity(Gravity.CENTER);
        text.setLineSpacing(dp(3), 1f);
        panel.addView(text, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        Button open = new Button(this);
        open.setText("Abrir com");
        open.setTextColor(c(ThemeUtils.COLOR_ICON_HEADER));
        open.setBackground(rounded(c(ThemeUtils.COLOR_ACCENT), 18));
        open.setPadding(dp(16), dp(8), dp(16), dp(8));
        open.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                openWithExternal();
            }
        });
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.topMargin = dp(16);
        panel.addView(open, lp);

        content.addView(panel, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
    }

    private void showPdfUnsupported() {
        showMessage("Não foi possível abrir este PDF.\nUse \"Abrir com\".", true);
    }

    // ------------------------------------------------------------ MuPDF (continuous)

    private void showMupdf() {
        if (pdfSearchBtn != null) pdfSearchBtn.setVisibility(View.VISIBLE);
        showLoading("Abrindo documento...");
        if (mupdfExecutor == null) {
            mupdfExecutor = Executors.newSingleThreadExecutor();
        }
        mupdfExecutor.execute(new Runnable() {
            @Override
            public void run() {
                openMupdfOnWorker(null);
            }
        });
    }

    private void openMupdfOnWorker(String password) {
        if (destroyed) return;
        try {
            if (!mupdfContextReady) {
                Context.init();
                mupdfContextReady = true;
            }
            if (mupdfDoc == null) {
                mupdfDoc = Document.openDocument(file.getAbsolutePath());
                if (destroyed) {
                    try {
                        mupdfDoc.destroy();
                    } catch (Throwable ignored) {
                    }
                    mupdfDoc = null;
                    return;
                }
            }
            if (mupdfDoc.needsPassword()) {
                if (password == null) {
                    handler.post(new Runnable() {
                        @Override
                        public void run() {
                            promptPassword(false);
                        }
                    });
                    return;
                }
                if (!mupdfDoc.authenticatePassword(password)) {
                    try {
                        mupdfDoc.destroy();
                    } catch (Throwable ignored) {
                    }
                    mupdfDoc = null;
                    handler.post(new Runnable() {
                        @Override
                        public void run() {
                            promptPassword(true);
                        }
                    });
                    return;
                }
            }
            final boolean reflowable = mupdfDoc.isReflowable();
            if (reflowable) {
                mupdfDoc.layout(360f, 640f, 12f);
            }
            final int pages = Math.max(0, mupdfDoc.countPages());
            if (destroyed) {
                try {
                    mupdfDoc.destroy();
                } catch (Throwable ignored) {
                }
                mupdfDoc = null;
                return;
            }
            handler.post(new Runnable() {
                @Override
                public void run() {
                    if (destroyed || isFinishing()) return;
                    setupMupdfContinuous(pages, reflowable);
                }
            });
        } catch (Throwable t) {
            if (mupdfDoc != null) {
                try {
                    mupdfDoc.destroy();
                } catch (Throwable ignored) {
                }
                mupdfDoc = null;
            }
            if (destroyed) return;
            handler.post(new Runnable() {
                @Override
                public void run() {
                    if (destroyed || isFinishing()) return;
                    showMessage("Não foi possível abrir este documento.\nUse \"Abrir com\".", true);
                }
            });
        }
    }

    private void promptPassword(final boolean wrong) {
        if (destroyed || isFinishing()) return;
        final EditText input = new EditText(this);
        input.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_PASSWORD);
        input.setHint("Senha do documento");
        input.setSingleLine(true);
        input.setTextColor(c(ThemeUtils.COLOR_TEXT_DARK));
        input.setHintTextColor(c(ThemeUtils.COLOR_TEXT_GRAY));
        LinearLayout wrapper = new LinearLayout(this);
        wrapper.setPadding(dp(24), dp(8), dp(24), 0);
        wrapper.addView(input, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        new AlertDialog.Builder(this)
                .setTitle(wrong ? "Senha incorreta" : "Documento protegido")
                .setMessage(wrong ? "Tente novamente. Digite a senha do documento."
                        : "Digite a senha para abrir este documento.")
                .setView(wrapper)
                .setNegativeButton("Cancelar", new DialogInterface.OnClickListener() {
                    @Override
                    public void onClick(DialogInterface dialog, int which) {
                        showMessage("Documento protegido por senha.\nUse \"Abrir com\".", true);
                    }
                })
                .setPositiveButton("Abrir", new DialogInterface.OnClickListener() {
                    @Override
                    public void onClick(DialogInterface dialog, int which) {
                        final String password = input.getText() != null
                                ? input.getText().toString() : "";
                        if (mupdfExecutor == null) {
                            mupdfExecutor = Executors.newSingleThreadExecutor();
                        }
                        mupdfExecutor.execute(new Runnable() {
                            @Override
                            public void run() {
                                openMupdfOnWorker(password);
                            }
                        });
                    }
                })
                .show();
    }

    private static class PdfSlot {
        int index;
        FrameLayout frame;
        PdfPageView page;
        TextView loading;
        Bitmap bitmap;
        boolean rendered;
        boolean rendering;
    }

    private static class SearchHit {
        final int page;
        final RectF rect;

        SearchHit(int page, RectF rect) {
            this.page = page;
            this.rect = rect;
        }
    }

    private PdfSlot getSlot(int index) {
        PdfSlot slot = mupdfSlots.get(index);
        if (slot == null) {
            slot = new PdfSlot();
            slot.index = index;
            mupdfSlots.put(index, slot);

            slot.frame = new FrameLayout(ViewerActivity.this);
            slot.frame.setBackgroundColor(c(ThemeUtils.COLOR_SURFACE));
            LinearLayout.LayoutParams frameLp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, dp(520));
            slot.frame.setLayoutParams(frameLp);

            slot.frame.setTag(index);
            mupdfPages.addView(slot.frame);
        }
        return slot;
    }

    private void setupMupdfContinuous(int pages, boolean reflowable) {
        mupdfPageCount = pages;
        mupdfSearchHits.clear();
        mupdfHitIndex = -1;

        if (pages <= 0) {
            showMessage("Este documento não possui páginas.", false);
            return;
        }

        mupdfZoomView = new PdfZoomView(this);
        mupdfZoomView.setBackgroundColor(c(ThemeUtils.COLOR_SURFACE));
        mupdfZoomView.setOnViewportChangeListener(new PdfZoomView.OnViewportChangeListener() {
            @Override
            public void onViewportChanged() {
                if (viewportRenderScheduled || mupdfZoomView == null) return;
                viewportRenderScheduled = true;
                mupdfZoomView.post(new Runnable() {
                    @Override
                    public void run() {
                        viewportRenderScheduled = false;
                        renderVisiblePages();
                    }
                });
            }
        });

        mupdfPages = new LinearLayout(this);
        mupdfPages.setOrientation(LinearLayout.VERTICAL);
        mupdfZoomView.addView(mupdfPages, new ViewGroup.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        for (int i = 0; i < pages; i++) {
            getSlot(i);
        }

        content.removeAllViews();
        LinearLayout holder = new LinearLayout(this);
        holder.setOrientation(LinearLayout.VERTICAL);
        holder.addView(mupdfZoomView, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));
        holder.addView(buildHitBar(), new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        content.addView(holder, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));

        mupdfZoomView.post(new Runnable() {
            @Override
            public void run() {
                renderPage(0);
            }
        });
    }

    private View buildHitBar() {
        mupdfHitBar = new LinearLayout(this);
        mupdfHitBar.setOrientation(LinearLayout.HORIZONTAL);
        mupdfHitBar.setGravity(Gravity.CENTER_VERTICAL);
        mupdfHitBar.setBackground(ThemeUtils.glassTop(ViewerActivity.this, 18));
        mupdfHitBar.setPadding(dp(10), dp(6), dp(10), dp(6));
        mupdfHitBar.setVisibility(View.GONE);

        TextView prev = new TextView(this);
        prev.setText("‹");
        prev.setTextColor(c(ThemeUtils.COLOR_ACCENT));
        prev.setTextSize(26);
        prev.setGravity(Gravity.CENTER);
        prev.setPadding(dp(10), 0, dp(10), 0);
        prev.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                if (mupdfSearchHits.isEmpty()) return;
                int next = (mupdfHitIndex - 1 + mupdfSearchHits.size()) % mupdfSearchHits.size();
                goToHit(next);
            }
        });
        mupdfHitBar.addView(prev, new LinearLayout.LayoutParams(dp(44), dp(44)));

        mupdfHitInfo = new TextView(this);
        mupdfHitInfo.setTextColor(c(ThemeUtils.COLOR_TEXT_GRAY));
        mupdfHitInfo.setTextSize(12);
        mupdfHitInfo.setGravity(Gravity.CENTER);
        mupdfHitInfo.setSingleLine(true);
        mupdfHitInfo.setEllipsize(TextUtils.TruncateAt.END);
        mupdfHitBar.addView(mupdfHitInfo, new LinearLayout.LayoutParams(
                0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

        TextView next = new TextView(this);
        next.setText("›");
        next.setTextColor(c(ThemeUtils.COLOR_ACCENT));
        next.setTextSize(26);
        next.setGravity(Gravity.CENTER);
        next.setPadding(dp(10), 0, dp(10), 0);
        next.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                if (mupdfSearchHits.isEmpty()) return;
                int next = (mupdfHitIndex + 1) % mupdfSearchHits.size();
                goToHit(next);
            }
        });
        mupdfHitBar.addView(next, new LinearLayout.LayoutParams(dp(44), dp(44)));
        return mupdfHitBar;
    }

    private void renderVisiblePages() {
        if (mupdfZoomView == null || mupdfDoc == null || destroyed) return;
        float viewportTop = mupdfZoomView.getVisibleTop();
        float viewportBottom = mupdfZoomView.getVisibleBottom();
        if (viewportBottom <= viewportTop) viewportBottom = viewportTop + mupdfScreenW;
        int budget = 2;
        for (int i = 0; i < mupdfPageCount && budget > 0; i++) {
            PdfSlot slot = mupdfSlots.get(i);
            if (slot == null || slot.frame == null) continue;
            if (slot.rendered || slot.rendering) continue;
            int top = slot.frame.getTop();
            int bottom = top + slot.frame.getHeight();
            if (bottom > viewportTop && top < viewportBottom) {
                renderPage(i);
                budget--;
            }
        }
    }

    private void renderPage(final int index) {
        if (destroyed || mupdfDoc == null || index < 0 || index >= mupdfPageCount) return;
        final PdfSlot slot = getSlot(index);
        if (slot.rendered || slot.rendering) return;
        slot.rendering = true;
        final int targetW = mupdfScreenW > 0 ? mupdfScreenW : 720;

        if (slot.page == null) {
            slot.page = new PdfPageView(this);
            slot.page.setVisibility(View.GONE);
            slot.frame.addView(slot.page, new FrameLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        }
        if (slot.loading == null) {
            slot.loading = new TextView(this);
            slot.loading.setTextSize(13);
            slot.loading.setGravity(Gravity.CENTER);
            slot.loading.setPadding(dp(14), dp(8), dp(14), dp(8));
            slot.frame.addView(slot.loading, new FrameLayout.LayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT,
                    Gravity.CENTER));
        }
        slot.loading.setText("Carregando página...");
        slot.loading.setTextColor(c(ThemeUtils.COLOR_TEXT_GRAY));
        slot.loading.setBackground(rounded(ThemeUtils.getThemeMode(this) == ThemeUtils.THEME_DARK
                ? 0x991E1E1E : 0x99FFFFFF, 14));
        slot.loading.setVisibility(View.VISIBLE);
        if (slot.page != null) slot.page.setVisibility(View.GONE);

        if (mupdfExecutor == null) {
            mupdfExecutor = Executors.newSingleThreadExecutor();
        }
        mupdfExecutor.execute(new Runnable() {
            @Override
            public void run() {
                if (destroyed) return;
                Page page = null;
                try {
                    if (mupdfDoc == null) return;
                    page = mupdfDoc.loadPage(index);
                    if (page == null) throw new RuntimeException("Página indisponível");
                    final Bitmap bitmap = AndroidDrawDevice.drawPageFitWidth(page, targetW);
                    if (bitmap == null) throw new RuntimeException("Falha ao renderizar");
                    if (destroyed) return;
                    slot.bitmap = bitmap;
                    slot.rendered = true;
                    slot.rendering = false;
                    handler.post(new Runnable() {
                        @Override
                        public void run() {
                            if (destroyed || slot.frame == null) return;
                            slot.loading.setVisibility(View.GONE);
                            if (slot.page != null) {
                                slot.page.setPage(bitmap);
                                slot.page.setVisibility(View.VISIBLE);
                                applyHighlights(index, slot);
                            }
                            LinearLayout.LayoutParams fl = (LinearLayout.LayoutParams) slot.frame.getLayoutParams();
                            fl.height = bitmap.getHeight();
                            slot.frame.setLayoutParams(fl);
                            trimCache(index);
                            renderVisiblePages();
                        }
                    });
                } catch (Throwable t) {
                    slot.rendering = false;
                    if (destroyed) return;
                    handler.post(new Runnable() {
                        @Override
                        public void run() {
                            if (slot.loading != null) {
                                slot.loading.setText("Não foi possível exibir esta página.\nUse \"Abrir com\".");
                                slot.loading.setVisibility(View.VISIBLE);
                            }
                        }
                    });
                } finally {
                    if (page != null) {
                        try {
                            page.destroy();
                        } catch (Throwable ignored) {
                        }
                    }
                }
            }
        });
    }

    private void applyHighlights(int pageIndex, PdfSlot slot) {
        if (slot == null || slot.page == null) return;
        List<RectF> rects = new ArrayList<RectF>();
        RectF current = null;
        for (int i = 0; i < mupdfSearchHits.size(); i++) {
            SearchHit hit = mupdfSearchHits.get(i);
            if (hit.page != pageIndex) continue;
            rects.add(hit.rect);
            if (i == mupdfHitIndex) current = hit.rect;
        }
        slot.page.setHighlights(rects, current);
    }

    private void refreshHighlights() {
        for (int i = 0; i < mupdfSlots.size(); i++) {
            PdfSlot slot = mupdfSlots.valueAt(i);
            if (slot != null && slot.rendered) applyHighlights(slot.index, slot);
        }
    }

    private static final int MAX_CACHED_PAGES = 6;

    private void trimCache(int keepIndex) {
        int renderedCount = 0;
        for (int i = 0; i < mupdfSlots.size(); i++) {
            PdfSlot s = mupdfSlots.valueAt(i);
            if (s != null && s.rendered) renderedCount++;
        }
        while (renderedCount > MAX_CACHED_PAGES) {
            PdfSlot victim = null;
            int bestDistance = -1;
            for (int i = 0; i < mupdfSlots.size(); i++) {
                PdfSlot s = mupdfSlots.valueAt(i);
                if (s == null || !s.rendered || s.index == keepIndex) continue;
                int distance = Math.abs(s.index - keepIndex);
                if (distance > bestDistance) {
                    bestDistance = distance;
                    victim = s;
                }
            }
            if (victim == null) break;
            if (victim.page != null) {
                victim.page.setPage(null);
                victim.page.setVisibility(View.GONE);
            }
            victim.bitmap = null;
            victim.rendered = false;
            renderedCount--;
        }
    }

    // ------------------------------------------------------------ PDF search

    private void showPdfSearch() {
        if (mupdfDoc == null || mupdfPageCount <= 0) return;
        final EditText input = new EditText(this);
        input.setHint("Buscar palavra no documento");
        input.setSingleLine(true);
        input.setTextColor(c(ThemeUtils.COLOR_TEXT_DARK));
        input.setHintTextColor(c(ThemeUtils.COLOR_TEXT_GRAY));
        LinearLayout wrapper = new LinearLayout(this);
        wrapper.setPadding(dp(20), dp(8), dp(20), 0);
        wrapper.addView(input, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        new AlertDialog.Builder(this)
                .setTitle("Buscar no PDF")
                .setView(wrapper)
                .setNegativeButton("Fechar", null)
                .setPositiveButton("Buscar", new DialogInterface.OnClickListener() {
                    @Override
                    public void onClick(DialogInterface dialog, int which) {
                        final String query = input.getText() != null
                                ? input.getText().toString().trim() : "";
                        if (query.isEmpty()) return;
                        runPdfSearch(query);
                    }
                })
                .show();
    }

    private void runPdfSearch(final String query) {
        if (mupdfDoc == null) return;
        final int seq = ++mupdfSearchSeq;
        mupdfSearchHits.clear();
        mupdfHitIndex = -1;
        setHitInfo("Buscando...");
        if (mupdfExecutor == null) {
            mupdfExecutor = Executors.newSingleThreadExecutor();
        }
        final int targetW = mupdfScreenW > 0 ? mupdfScreenW : 720;
        mupdfExecutor.execute(new Runnable() {
            @Override
            public void run() {
                final List<SearchHit> found = new ArrayList<SearchHit>();
                try {
                    for (int i = 0; i < mupdfPageCount; i++) {
                        if (destroyed || seq != mupdfSearchSeq || mupdfDoc == null) return;
                        Page page = mupdfDoc.loadPage(i);
                        if (page == null) continue;
                        try {
                            Quad[][] quads = page.search(query);
                            if (quads == null) continue;
                            com.artifex.mupdf.fitz.Matrix fit =
                                    AndroidDrawDevice.fitPageWidth(page, targetW);
                            for (Quad[] line : quads) {
                                if (line == null) continue;
                                for (Quad quad : line) {
                                    if (quad == null) continue;
                                    com.artifex.mupdf.fitz.Rect r = quad.toRect().transform(fit);
                                    found.add(new SearchHit(i, new RectF(r.x0, r.y0, r.x1, r.y1)));
                                }
                            }
                        } finally {
                            try {
                                page.destroy();
                            } catch (Throwable ignored) {
                            }
                        }
                    }
                } catch (Throwable ignored) {
                }
                if (destroyed || seq != mupdfSearchSeq) return;
                handler.post(new Runnable() {
                    @Override
                    public void run() {
                        if (destroyed) return;
                        mupdfSearchHits.clear();
                        mupdfSearchHits.addAll(found);
                        if (mupdfSearchHits.isEmpty()) {
                            setHitInfo("Nenhuma ocorrência de \"" + query + "\"");
                            if (mupdfHitBar != null) mupdfHitBar.setVisibility(View.GONE);
                            refreshHighlights();
                            return;
                        }
                        mupdfHitIndex = 0;
                        if (mupdfHitBar != null) mupdfHitBar.setVisibility(View.VISIBLE);
                        goToHit(0);
                    }
                });
            }
        });
    }

    private void setHitInfo(String text) {
        if (mupdfHitInfo != null) {
            mupdfHitInfo.setText(text);
        } else {
            toast(text);
        }
    }

    private void goToHit(int hitIndex) {
        if (hitIndex < 0 || hitIndex >= mupdfSearchHits.size()) return;
        mupdfHitIndex = hitIndex;
        SearchHit hit = mupdfSearchHits.get(hitIndex);
        final int page = hit.page;
        setHitInfo((hitIndex + 1) + "/" + mupdfSearchHits.size() + " · página " + (page + 1));
        if (mupdfHitBar != null) mupdfHitBar.setVisibility(View.VISIBLE);
        final PdfSlot slot = getSlot(page);
        if (mupdfZoomView != null && slot != null && slot.frame != null) {
            mupdfZoomView.post(new Runnable() {
                @Override
                public void run() {
                    if (destroyed) return;
                    mupdfZoomView.scrollToPage(slot.frame.getTop());
                    renderPage(page);
                    refreshHighlights();
                }
            });
        } else {
            renderPage(page);
            refreshHighlights();
        }
    }

    // ------------------------------------------------------------ Web preview

    private void showWebPreview() {
        final int seq = ++webSeq;
        final boolean paged = FileUtils.isOffice(file);
        pagedDocument = paged;
        docPageCount = 1;
        docCurrentPage = 1;
        if (webView != null) {
            try {
                webView.destroy();
            } catch (Throwable ignored) {
            }
            webView = null;
        }

        FrameLayout frame = new FrameLayout(this);
        frame.setBackgroundColor(c(ThemeUtils.COLOR_SURFACE));

        final PagedWebView wv = new PagedWebView(this);
        webView = wv;
        try {
            WebSettings settings = wv.getSettings();
            settings.setJavaScriptEnabled(paged);
            settings.setDomStorageEnabled(false);
            settings.setAllowFileAccess(false);
            settings.setAllowContentAccess(false);
            settings.setBlockNetworkLoads(true);
            settings.setLoadWithOverviewMode(!paged);
            settings.setUseWideViewPort(true);
            settings.setSupportZoom(!paged);
            settings.setBuiltInZoomControls(!paged);
            settings.setDisplayZoomControls(false);
        } catch (Throwable ignored) {
        }
        wv.setBackgroundColor(c(ThemeUtils.COLOR_SURFACE));
        wv.setHorizontalScrollBarEnabled(paged);
        wv.setOnScrollChangeListener(new View.OnScrollChangeListener() {
            @Override
            public void onScrollChange(View v, int scrollX, int scrollY, int oldScrollX, int oldScrollY) {
                updateDocPageLabel(wv);
            }
        });
        wv.setWebViewClient(new WebViewClient() {
            @Override
            public boolean shouldOverrideUrlLoading(WebView view, WebResourceRequest request) {
                return true;
            }

            @Override
            public void onPageFinished(WebView view, String url) {
                if (destroyed || webView != view) return;
                if (webLoadSeq == seq) {
                    View loading = frame.findViewWithTag("loading");
                    if (loading != null) loading.setVisibility(View.GONE);
                }
                updateDocPageLabel(view);
                view.postDelayed(new Runnable() {
                    @Override
                    public void run() {
                        updateDocPageLabel(webView);
                    }
                }, 400);
            }
        });
        frame.addView(wv, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));

        final TextView loading = new TextView(this);
        loading.setText("Preparando documento...");
        loading.setTextColor(c(ThemeUtils.COLOR_TEXT_GRAY));
        loading.setTextSize(14);
        loading.setGravity(Gravity.CENTER);
        loading.setTag("loading");
        frame.addView(loading, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT,
                Gravity.CENTER));

        content.removeAllViews();
        LinearLayout holder = new LinearLayout(this);
        holder.setOrientation(LinearLayout.VERTICAL);
        holder.addView(frame, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));
        if (paged) {
            holder.addView(buildDocPageBar(), new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        }
        content.addView(holder, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));

        final File target = file;
        new Thread(new Runnable() {
            @Override
            public void run() {
                String html;
                try {
                    html = OfficeRenderer.render(target);
                } catch (Throwable t) {
                    html = OfficeRenderer.wrapHtml(
                            "<p>Não foi possível ler este documento.</p><p class=\"note\">Use \"Abrir com\".</p>");
                }
                if (ThemeUtils.getThemeMode(ViewerActivity.this) == ThemeUtils.THEME_DARK) {
                    html = applyDarkCss(html);
                }
                if (paged) {
                    html = paginateHtml(html);
                }
                final String finalHtml = html;
                handler.post(new Runnable() {
                    @Override
                    public void run() {
                        if (destroyed || seq != webSeq || webView != wv) return;
                        try {
                            webLoadSeq = seq;
                            wv.loadDataWithBaseURL(null, finalHtml, "text/html", "utf-8", null);
                        } catch (Throwable t) {
                            loading.setText("Não foi possível exibir este documento.");
                            loading.setVisibility(View.VISIBLE);
                        }
                    }
                });
            }
        }, "office-render").start();
    }

    private View buildDocPageBar() {
        LinearLayout bar = new LinearLayout(this);
        bar.setOrientation(LinearLayout.HORIZONTAL);
        bar.setGravity(Gravity.CENTER_VERTICAL);
        bar.setBackground(ThemeUtils.glassTop(ViewerActivity.this, 18));
        bar.setPadding(dp(10), dp(4), dp(10), dp(6));

        TextView prev = new TextView(this);
        prev.setText("‹");
        prev.setTextColor(c(ThemeUtils.COLOR_ACCENT));
        prev.setTextSize(26);
        prev.setGravity(Gravity.CENTER);
        prev.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                scrollDocPage(-1);
            }
        });
        bar.addView(prev, new LinearLayout.LayoutParams(dp(44), dp(40)));

        docPageLabel = new TextView(this);
        docPageLabel.setText("1 / 1");
        docPageLabel.setTextColor(c(ThemeUtils.COLOR_TEXT_GRAY));
        docPageLabel.setTextSize(12);
        docPageLabel.setGravity(Gravity.CENTER);
        bar.addView(docPageLabel, new LinearLayout.LayoutParams(
                0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

        TextView next = new TextView(this);
        next.setText("›");
        next.setTextColor(c(ThemeUtils.COLOR_ACCENT));
        next.setTextSize(26);
        next.setGravity(Gravity.CENTER);
        next.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                scrollDocPage(1);
            }
        });
        bar.addView(next, new LinearLayout.LayoutParams(dp(44), dp(40)));
        return bar;
    }

    private void scrollDocPage(int direction) {
        if (webView == null) return;
        int target = docCurrentPage - 1 + direction;
        if (target < 0) target = 0;
        if (docPageCount > 0 && target >= docPageCount) target = docPageCount - 1;
        docCurrentPage = target + 1;
        if (docPageLabel != null) {
            docPageLabel.setText(docCurrentPage + " / " + docPageCount);
        }
        webView.evaluateJavascript(
                "var p=document.getElementById('mp-page-" + target
                        + "'); if(p){p.scrollIntoView();}",
                null);
    }

    private void updateDocPageLabel(WebView wv) {
        if (!pagedDocument || docPageLabel == null || wv == null) return;
        String title = wv.getTitle();
        if (title != null && title.startsWith("PAGES ")) {
            try {
                docPageCount = Math.max(1, Integer.parseInt(title.substring(6).trim()));
            } catch (Throwable ignored) {
            }
        }
        int height = wv.getHeight();
        if (height <= 0) return;
        int page = Math.min(docPageCount, wv.getScrollY() / height + 1);
        docCurrentPage = Math.max(1, page);
        docPageLabel.setText(docCurrentPage + " / " + docPageCount);
    }

    private String paginateHtml(String html) {
        if (html == null) return null;
        String css = "<style>"
                + "html,body{margin:0!important;padding:0!important;background:#fff}"
                + "#mp-src{display:none!important}"
                + ".mp-page{width:100vw;height:100vh;box-sizing:border-box;"
                + "padding:18px 16px 30px;overflow:hidden;position:relative;background:#fff;"
                + "box-shadow:inset 0 -1px 0 #E5E5EA;}"
                + ".mp-page img{max-width:100%!important;height:auto!important}"
                + ".mp-page table{max-width:100%!important}"
                + "</style>";
        String script = "<script>(function(){"
                + "function go(){"
                + "var src=document.getElementById('mp-src'); if(!src) return;"
                + "var pages=document.getElementById('mp-pages');"
                + "function np(){var d=document.createElement('div');d.className='mp-page';pages.appendChild(d);return d;}"
                + "var page=np();"
                + "var nodes=Array.prototype.slice.call(src.childNodes);"
                + "for(var i=0;i<nodes.length;i++){var n=nodes[i];"
                + "if(n.nodeType===1&&(n.tagName==='SCRIPT'||n.tagName==='STYLE')){continue;}"
                + "page.appendChild(n);"
                + "if(page.scrollHeight>page.clientHeight+4){"
                + "if(page.childNodes.length>1){page.removeChild(n);page=np();page.appendChild(n);"
                + "if(page.scrollHeight>page.clientHeight+4){page.style.height='auto';page=np();}}"
                + "else{page.style.height='auto';page=np();}"
                + "}}"
                + "if(page.childNodes.length===0){pages.removeChild(page);}"
                + "src.parentNode.removeChild(src);"
                + "var all=pages.querySelectorAll('.mp-page');"
                + "for(var j=0;j<all.length;j++){all[j].id='mp-page-'+j;}"
                + "document.title='PAGES '+all.length;"
                + "}"
                + "if(document.readyState==='complete'){go();}else{window.addEventListener('load',go);}"
                + "})();</script>";
        String out = html;
        if (out.contains("</head>")) {
            out = out.replace("</head>", css + "</head>");
        } else {
            out = css + out;
        }
        if (out.matches("(?s).*<body[^>]*>.*")) {
            out = out.replaceFirst("(?i)(<body[^>]*>)",
                    "$1<div id=\"mp-pages\"></div><div id=\"mp-src\">");
            out = out.replaceFirst("(?i)(</body>)", "</div>" + script + "$1");
        } else {
            out = "<html><head>" + css
                    + "</head><body><div id=\"mp-pages\"></div><div id=\"mp-src\">"
                    + html + "</div>" + script + "</body></html>";
        }
        return out;
    }

    private String applyDarkCss(String html) {
        if (html == null || !html.contains("</head>")) return html;
        String css = "<style>"
                + "html,body{background:#1C1C1E!important;color:#F2F2F2!important}"
                + "table,th,td{border-color:#3A3A3C!important;color:#F2F2F2!important}"
                + "th{background:#2C2C2E!important}"
                + "tr:nth-child(even){background:#242426!important}"
                + "a{color:#4DA3FF!important}"
                + "pre,code{background:#2C2C2E!important;color:#F2F2F2!important}"
                + ".note{color:#A8A8AD!important}"
                + "h1,h2,h3,h4,h5,p,li,span,div,td,th{color:#F2F2F2!important}"
                + "img{opacity:.92}"
                + ".mp-page{background:#1C1C1E!important;box-shadow:inset 0 -1px 0 #2C2C2E!important}"
                + "</style>";
        return html.replace("</head>", css + "</head>");
    }

    // ------------------------------------------------------------ Text

    private void showText() {
        final int maxBytes = 300 * 1024;
        byte[] data;
        boolean truncated = false;
        FileInputStream in = null;
        try {
            in = new FileInputStream(file);
            ByteArrayOutputStream out = new ByteArrayOutputStream();
            byte[] buffer = new byte[8192];
            int total = 0;
            while (true) {
                int read = in.read(buffer);
                if (read <= 0) break;
                if (total + read > maxBytes) {
                    int remaining = maxBytes - total;
                    if (remaining > 0) {
                        out.write(buffer, 0, remaining);
                        total += remaining;
                    }
                    truncated = true;
                    break;
                }
                out.write(buffer, 0, read);
                total += read;
            }
            data = out.toByteArray();
        } catch (Throwable t) {
            showMessage("Não foi possível ler o arquivo.", true);
            return;
        } finally {
            if (in != null) {
                try {
                    in.close();
                } catch (Throwable ignored) {
                }
            }
        }

        int nulCount = 0;
        for (int i = 0; i < data.length && i < 8192; i++) {
            if (data[i] == 0) nulCount++;
        }
        if (nulCount > 8) {
            showUnsupported();
            return;
        }

        String text = new String(data, StandardCharsets.UTF_8);
        int replacement = 0;
        for (int i = 0; i < text.length(); i++) {
            if (text.charAt(i) == '\uFFFD') replacement++;
        }
        if (text.length() > 20 && replacement > text.length() / 20) {
            text = new String(data, StandardCharsets.ISO_8859_1);
        }
        if (truncated) {
            text = "[Arquivo grande: exibindo o início do conteúdo]\n\n" + text;
        }

        ScrollView scroll = new ScrollView(this);
        scroll.setBackgroundColor(c(ThemeUtils.COLOR_SURFACE));
        scroll.setPadding(dp(14), dp(12), dp(14), dp(12));
        TextView view = new TextView(this);
        view.setText(text);
        view.setTextColor(c(ThemeUtils.COLOR_TEXT_DARK));
        view.setTextSize(14);
        view.setTypeface(Typeface.MONOSPACE);
        view.setTextIsSelectable(true);
        view.setLineSpacing(dp(2), 1f);
        scroll.addView(view, new ScrollView.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        content.removeAllViews();
        content.addView(scroll, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
    }

    // ------------------------------------------------------------ Image

    private void showImage() {
        BitmapFactory.Options bounds = new BitmapFactory.Options();
        bounds.inJustDecodeBounds = true;
        try {
            BitmapFactory.decodeFile(file.getAbsolutePath(), bounds);
        } catch (Throwable t) {
            showUnsupported();
            return;
        }
        if (bounds.outWidth <= 0 || bounds.outHeight <= 0) {
            showMessage("Não foi possível reconhecer esta imagem.", true);
            return;
        }
        int sample = 1;
        while (bounds.outWidth / sample > 2048 || bounds.outHeight / sample > 2048) {
            sample *= 2;
        }
        BitmapFactory.Options options = new BitmapFactory.Options();
        options.inSampleSize = sample;
        options.inPreferredConfig = Bitmap.Config.ARGB_8888;
        Bitmap bitmap = null;
        for (int attempt = 0; attempt < 3; attempt++) {
            try {
                bitmap = BitmapFactory.decodeFile(file.getAbsolutePath(), options);
                break;
            } catch (OutOfMemoryError e) {
                options.inSampleSize *= 2;
            } catch (Throwable t) {
                break;
            }
        }
        if (bitmap == null) {
            showMessage("Não foi possível abrir esta imagem.", true);
            return;
        }
        bitmap = rotateByExif(bitmap);

        FrameLayout container = new FrameLayout(this);
        container.setBackgroundColor(Color.BLACK);
        ZoomImageView imageView = new ZoomImageView(this);
        imageView.setImageBitmap(bitmap);
        container.addView(imageView, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        content.removeAllViews();
        content.addView(container, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
    }

    private Bitmap rotateByExif(Bitmap bitmap) {
        try {
            String ext = FileUtils.extension(file);
            if (!"jpg".equals(ext) && !"jpeg".equals(ext)) return bitmap;
            ExifInterface exif = new ExifInterface(file.getAbsolutePath());
            int orientation = exif.getAttributeInt(
                    ExifInterface.TAG_ORIENTATION, ExifInterface.ORIENTATION_NORMAL);
            Matrix matrix = new Matrix();
            switch (orientation) {
                case ExifInterface.ORIENTATION_FLIP_HORIZONTAL:
                    matrix.postScale(-1f, 1f);
                    break;
                case ExifInterface.ORIENTATION_ROTATE_180:
                    matrix.postRotate(180f);
                    break;
                case ExifInterface.ORIENTATION_FLIP_VERTICAL:
                    matrix.postScale(1f, -1f);
                    break;
                case ExifInterface.ORIENTATION_TRANSPOSE:
                    matrix.postRotate(90f);
                    matrix.postScale(-1f, 1f);
                    break;
                case ExifInterface.ORIENTATION_ROTATE_90:
                    matrix.postRotate(90f);
                    break;
                case ExifInterface.ORIENTATION_TRANSVERSE:
                    matrix.postRotate(270f);
                    matrix.postScale(-1f, 1f);
                    break;
                case ExifInterface.ORIENTATION_ROTATE_270:
                    matrix.postRotate(270f);
                    break;
                default:
                    return bitmap;
            }
            Bitmap rotated = Bitmap.createBitmap(bitmap, 0, 0,
                    bitmap.getWidth(), bitmap.getHeight(), matrix, true);
            if (rotated != bitmap) {
                bitmap.recycle();
            }
            return rotated;
        } catch (Throwable t) {
            return bitmap;
        }
    }

    // ------------------------------------------------------------ Video

    private void showVideo() {
        FrameLayout container = new FrameLayout(this);
        container.setBackgroundColor(Color.BLACK);

        videoView = new VideoView(this);
        container.addView(videoView, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT,
                Gravity.CENTER));

        final GlyphView centerPlay = new GlyphView(this);
        centerPlay.setGlyph(GlyphView.PLAY, Color.WHITE);
        centerPlay.setPadding(dp(12), dp(12), dp(12), dp(12));
        centerPlay.setBackground(rounded(0xCC000000, 28));
        videoPlayGlyph = centerPlay;
        container.addView(centerPlay, new FrameLayout.LayoutParams(
                dp(56), dp(56), Gravity.CENTER));

        LinearLayout bottom = new LinearLayout(this);
        bottom.setOrientation(LinearLayout.VERTICAL);
        bottom.setPadding(dp(14), dp(6), dp(14), dp(10));
        bottom.setBackground(rounded(0xCC000000, 18));

        final SeekBar seek = new SeekBar(this);
        seek.setMax(1000);
        bottom.addView(seek, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        LinearLayout timeRow = new LinearLayout(this);
        timeRow.setOrientation(LinearLayout.HORIZONTAL);
        timeRow.setGravity(Gravity.CENTER_VERTICAL);

        final TextView current = new TextView(this);
        current.setText("00:00");
        current.setTextColor(Color.WHITE);
        current.setTextSize(12);
        timeRow.addView(current, new LinearLayout.LayoutParams(
                0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

        final TextView duration = new TextView(this);
        duration.setText("00:00");
        duration.setTextColor(0xB3FFFFFF);
        duration.setTextSize(12);
        timeRow.addView(duration);

        bottom.addView(timeRow, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        FrameLayout.LayoutParams bottomLp = new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT,
                Gravity.BOTTOM);
        bottomLp.leftMargin = dp(12);
        bottomLp.rightMargin = dp(12);
        bottomLp.bottomMargin = dp(12);
        container.addView(bottom, bottomLp);
        videoBottomControls = bottom;
        videoAutoHide = new Runnable() {
            @Override
            public void run() {
                if (!videoPlaying) return;
                bottom.setVisibility(View.GONE);
                centerPlay.setVisibility(View.GONE);
            }
        };

        content.removeAllViews();
        content.addView(container, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));

        final Runnable updater = new Runnable() {
            @Override
            public void run() {
                try {
                    if (videoView != null && videoPlaying) {
                        int dur = videoView.getDuration();
                        int pos = videoView.getCurrentPosition();
                        if (dur > 0) {
                            current.setText(formatTime(pos));
                            duration.setText(formatTime(dur));
                            seek.setMax(dur);
                            seek.setProgress(pos);
                        }
                    }
                } catch (Throwable ignored) {
                }
                if (handler != null && !destroyed) {
                    handler.postDelayed(this, 500);
                }
            }
        };
        videoView.setOnPreparedListener(new MediaPlayer.OnPreparedListener() {
            @Override
            public void onPrepared(MediaPlayer mp) {
                videoPlaying = true;
                try { videoView.start(); } catch (Throwable ignored) {}
                centerPlay.setGlyph(GlyphView.PAUSE, Color.WHITE);
                handler.post(updater);
                if (videoAutoHide != null) {
                    handler.removeCallbacks(videoAutoHide);
                    handler.postDelayed(videoAutoHide, 3000);
                }
            }
        });
        videoView.setOnCompletionListener(new MediaPlayer.OnCompletionListener() {
            @Override
            public void onCompletion(MediaPlayer mp) {
                videoPlaying = false;
                centerPlay.setGlyph(GlyphView.PLAY, Color.WHITE);
                bottom.setVisibility(View.VISIBLE);
                centerPlay.setVisibility(View.VISIBLE);
                if (videoAutoHide != null) handler.removeCallbacks(videoAutoHide);
            }
        });
        videoView.setOnErrorListener(new MediaPlayer.OnErrorListener() {
            @Override
            public boolean onError(MediaPlayer mp, int what, int extra) {
                videoPlaying = false;
                toast("Não foi possível reproduzir este vídeo");
                showMessage("Não foi possível reproduzir este vídeo.\nUse \"Abrir com\".", true);
                return true;
            }
        });
        final GestureDetector videoGesture = new GestureDetector(this,
                new GestureDetector.SimpleOnGestureListener() {
                    @Override
                    public boolean onFling(MotionEvent e1, MotionEvent e2, float vx, float vy) {
                        if (e1 == null || e2 == null) return false;
                        float dx = e2.getX() - e1.getX();
                        float dy = e2.getY() - e1.getY();
                        if (Math.abs(dx) > dp(70) && Math.abs(dx) > Math.abs(dy)) {
                            if (dx < 0) {
                                openSibling(1);
                            } else {
                                openSibling(-1);
                            }
                            return true;
                        }
                        return false;
                    }

                    @Override
                    public boolean onSingleTapConfirmed(MotionEvent e) {
                        boolean visible = bottom.getVisibility() == View.VISIBLE;
                        bottom.setVisibility(visible ? View.GONE : View.VISIBLE);
                        centerPlay.setVisibility(visible ? View.GONE : View.VISIBLE);
                        if (videoAutoHide != null) {
                            handler.removeCallbacks(videoAutoHide);
                            if (!visible && videoPlaying) {
                                handler.postDelayed(videoAutoHide, 3000);
                            }
                        }
                        return true;
                    }
                });
        container.setOnTouchListener(new View.OnTouchListener() {
            @Override
            public boolean onTouch(View v, MotionEvent event) {
                videoGesture.onTouchEvent(event);
                return true;
            }
        });
        centerPlay.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                toggleVideo();
            }
        });
        seek.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            @Override
            public void onProgressChanged(SeekBar seekBar, int progress, boolean fromUser) {
                if (fromUser && videoView != null) {
                    videoView.seekTo(progress);
                }
            }
            @Override
            public void onStartTrackingTouch(SeekBar seekBar) {
                if (videoAutoHide != null) handler.removeCallbacks(videoAutoHide);
            }
            @Override
            public void onStopTrackingTouch(SeekBar seekBar) {
                if (videoAutoHide != null && videoPlaying) {
                    handler.postDelayed(videoAutoHide, 3000);
                }
            }
        });
        try {
            videoView.setVideoPath(file.getAbsolutePath());
        } catch (Throwable t) {
            showMessage("Não foi possível reproduzir este vídeo.\nUse \"Abrir com\".", true);
        }
    }

    private void toggleVideo() {
        if (videoView == null) return;
        try {
                if (videoPlaying) {
                    videoView.pause();
                    videoPlaying = false;
                    if (videoPlayGlyph != null) videoPlayGlyph.setGlyph(GlyphView.PLAY, Color.WHITE);
                } else {
                    videoView.start();
                    videoPlaying = true;
                    if (videoPlayGlyph != null) videoPlayGlyph.setGlyph(GlyphView.PAUSE, Color.WHITE);
                }
        } catch (Throwable ignored) {
        }
        if (videoAutoHide != null) {
            handler.removeCallbacks(videoAutoHide);
            if (videoPlaying) handler.postDelayed(videoAutoHide, 3000);
        }
        if (videoBottomControls != null) videoBottomControls.setVisibility(View.VISIBLE);
        if (videoPlayGlyph != null) videoPlayGlyph.setVisibility(View.VISIBLE);
    }

    // ------------------------------------------------------------ Audio

    private void showAudio() {
        try {
            mediaPlayer = new MediaPlayer();
            mediaPlayer.setAudioAttributes(new AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_MEDIA)
                    .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
                    .build());
            mediaPlayer.setDataSource(file.getAbsolutePath());
            mediaPlayer.prepare();
        } catch (Throwable t) {
            if (mediaPlayer != null) {
                try { mediaPlayer.release(); } catch (Throwable ignored) {}
                mediaPlayer = null;
            }
            showMessage("Não foi possível reproduzir este áudio.\nUse \"Abrir com\".", true);
            return;
        }
        audioDuration = mediaPlayer.getDuration();
        if (audioDuration < 0) audioDuration = 0;

        LinearLayout panel = new LinearLayout(this);
        panel.setOrientation(LinearLayout.VERTICAL);
        panel.setGravity(Gravity.CENTER);
        panel.setPadding(dp(32), dp(24), dp(32), dp(24));
        panel.setBackgroundColor(c(ThemeUtils.COLOR_SURFACE));

        FrameLayout art = new FrameLayout(this);
        art.setBackground(rounded(c(ThemeUtils.COLOR_ACCENT), 28));
        GlyphView icon = new GlyphView(this);
        icon.setGlyph(GlyphView.AUDIO, Color.WHITE);
        FrameLayout.LayoutParams iconLp = new FrameLayout.LayoutParams(
                dp(84), dp(84), Gravity.CENTER);
        art.addView(icon, iconLp);
        panel.addView(art, new LinearLayout.LayoutParams(dp(150), dp(150)));

        TextView name = new TextView(this);
        name.setText(file.getName());
        name.setTextColor(c(ThemeUtils.COLOR_TEXT_DARK));
        name.setTextSize(20);
        name.setTypeface(Typeface.DEFAULT_BOLD);
        name.setGravity(Gravity.CENTER);
        name.setMaxLines(2);
        name.setEllipsize(TextUtils.TruncateAt.END);
        LinearLayout.LayoutParams nameLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        nameLp.topMargin = dp(20);
        panel.addView(name, nameLp);

        TextView subtitle = new TextView(this);
        subtitle.setText(FileUtils.extension(file).toUpperCase(Locale.US)
                + " · " + FileUtils.formatSize(file.length()));
        subtitle.setTextColor(c(ThemeUtils.COLOR_TEXT_GRAY));
        subtitle.setTextSize(13);
        subtitle.setGravity(Gravity.CENTER);
        LinearLayout.LayoutParams subtitleLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        subtitleLp.topMargin = dp(6);
        panel.addView(subtitle, subtitleLp);

        audioTime = new TextView(this);
        audioTime.setText("00:00 / " + formatTime(audioDuration));
        audioTime.setTextColor(c(ThemeUtils.COLOR_TEXT_GRAY));
        audioTime.setTextSize(13);
        audioTime.setGravity(Gravity.CENTER);
        LinearLayout.LayoutParams timeLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        timeLp.topMargin = dp(18);
        panel.addView(audioTime, timeLp);

        audioSeek = new SeekBar(this);
        audioSeek.setMax(Math.max(1, audioDuration));
        LinearLayout.LayoutParams seekLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        seekLp.topMargin = dp(14);
        seekLp.leftMargin = dp(12);
        seekLp.rightMargin = dp(12);
        panel.addView(audioSeek, seekLp);

        audioSeek.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            @Override
            public void onProgressChanged(SeekBar seekBar, int progress, boolean fromUser) {
                if (fromUser && mediaPlayer != null) {
                    mediaPlayer.seekTo(progress);
                    updateAudioTime(progress);
                }
            }
            @Override
            public void onStartTrackingTouch(SeekBar seekBar) {
            }
            @Override
            public void onStopTrackingTouch(SeekBar seekBar) {
            }
        });

        LinearLayout controls = new LinearLayout(this);
        controls.setOrientation(LinearLayout.HORIZONTAL);
        controls.setGravity(Gravity.CENTER);
        LinearLayout.LayoutParams controlsLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        controlsLp.topMargin = dp(20);
        panel.addView(controls, controlsLp);

        GlyphView skipBack = new GlyphView(this);
        skipBack.setGlyph(GlyphView.REWIND, c(ThemeUtils.COLOR_ACCENT));
        skipBack.setPadding(dp(9), dp(9), dp(9), dp(9));
        skipBack.setBackground(rounded(c(ThemeUtils.COLOR_DIVIDER), 26));
        skipBack.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                openSibling(-1);
            }
        });
        controls.addView(skipBack, new LinearLayout.LayoutParams(dp(42), dp(42)));

        audioPlayGlyph = new GlyphView(this);
        audioPlayGlyph.setGlyph(GlyphView.PLAY, Color.WHITE);
        audioPlayGlyph.setPadding(dp(12), dp(12), dp(12), dp(12));
        audioPlayGlyph.setBackground(rounded(c(ThemeUtils.COLOR_ACCENT), 30));
        audioPlayGlyph.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                toggleAudio();
            }
        });
        controls.addView(audioPlayGlyph, new LinearLayout.LayoutParams(dp(52), dp(52)));

        GlyphView skipFwd = new GlyphView(this);
        skipFwd.setGlyph(GlyphView.FORWARD, c(ThemeUtils.COLOR_ACCENT));
        skipFwd.setPadding(dp(9), dp(9), dp(9), dp(9));
        skipFwd.setBackground(rounded(c(ThemeUtils.COLOR_DIVIDER), 26));
        skipFwd.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                openSibling(1);
            }
        });
        controls.addView(skipFwd, new LinearLayout.LayoutParams(dp(42), dp(42)));

        content.removeAllViews();
        content.addView(panel, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));

        mediaPlayer.setOnCompletionListener(new MediaPlayer.OnCompletionListener() {
            @Override
            public void onCompletion(MediaPlayer mp) {
                if (audioPlayGlyph != null) audioPlayGlyph.setGlyph(GlyphView.PLAY, Color.WHITE);
                if (audioSeek != null) audioSeek.setProgress(0);
                updateAudioTime(0);
            }
        });
        mediaPlayer.setOnErrorListener(new MediaPlayer.OnErrorListener() {
            @Override
            public boolean onError(MediaPlayer mp, int what, int extra) {
                toast("Erro ao reproduzir áudio");
                if (audioPlayGlyph != null) audioPlayGlyph.setGlyph(GlyphView.PLAY, Color.WHITE);
                return true;
            }
        });

        updateAudioTime(0);
        startAudioUpdater();
    }

    private void skipAudio(int delta) {
        if (mediaPlayer == null) return;
        int pos = mediaPlayer.getCurrentPosition() + delta;
        if (pos < 0) pos = 0;
        if (pos > audioDuration) pos = audioDuration;
        mediaPlayer.seekTo(pos);
        updateAudioTime(pos);
    }

    private void toggleAudio() {
        if (mediaPlayer == null) return;
        try {
            if (mediaPlayer.isPlaying()) {
                mediaPlayer.pause();
                if (audioPlayGlyph != null) audioPlayGlyph.setGlyph(GlyphView.PLAY, Color.WHITE);
            } else {
                if (audioDuration > 0 && mediaPlayer.getCurrentPosition() >= audioDuration - 200) {
                    mediaPlayer.seekTo(0);
                }
                mediaPlayer.start();
                if (audioPlayGlyph != null) audioPlayGlyph.setGlyph(GlyphView.PAUSE, Color.WHITE);
            }
        } catch (Throwable t) {
            toast("Erro ao reproduzir áudio");
        }
    }

    private void startAudioUpdater() {
        if (audioUpdating) return;
        audioUpdating = true;
        final Runnable updater = new Runnable() {
            @Override
            public void run() {
                try {
                    if (mediaPlayer != null && mediaPlayer.isPlaying()) {
                        int position = mediaPlayer.getCurrentPosition();
                        if (audioSeek != null) audioSeek.setProgress(position);
                        updateAudioTime(position);
                    }
                } catch (Throwable ignored) {
                }
                if (handler != null && !destroyed) {
                    handler.postDelayed(this, 400);
                }
            }
        };
        handler.post(updater);
    }

    private void updateAudioTime(int position) {
        if (audioTime != null) {
            audioTime.setText(formatTime(position) + " / " + formatTime(audioDuration));
        }
    }

    private String formatTime(int millis) {
        int totalSeconds = Math.max(0, millis / 1000);
        return String.format(Locale.US, "%02d:%02d", totalSeconds / 60, totalSeconds % 60);
    }

    // ------------------------------------------------------------ APK

    private void showApk() {
        LinearLayout panel = new LinearLayout(this);
        panel.setOrientation(LinearLayout.VERTICAL);
        panel.setGravity(Gravity.CENTER);
        panel.setPadding(dp(32), dp(24), dp(32), dp(24));
        panel.setBackgroundColor(c(ThemeUtils.COLOR_SURFACE));

        GlyphView icon = new GlyphView(this);
        icon.setGlyph(GlyphView.APK, Color.WHITE);
        icon.setPadding(dp(14), dp(14), dp(14), dp(14));
        icon.setBackground(rounded(c(ThemeUtils.COLOR_ACCENT), 40));
        panel.addView(icon, new LinearLayout.LayoutParams(dp(84), dp(84)));

        TextView name = new TextView(this);
        name.setText(file.getName());
        name.setTextColor(c(ThemeUtils.COLOR_TEXT_DARK));
        name.setTextSize(17);
        name.setTypeface(Typeface.DEFAULT_BOLD);
        name.setGravity(Gravity.CENTER);
        name.setMaxLines(3);
        name.setEllipsize(TextUtils.TruncateAt.END);
        LinearLayout.LayoutParams nameLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        nameLp.topMargin = dp(16);
        panel.addView(name, nameLp);

        TextView info = new TextView(this);
        info.setText("Pacote de aplicativo Android\n" + FileUtils.formatSize(file.length()));
        info.setTextColor(c(ThemeUtils.COLOR_TEXT_GRAY));
        info.setTextSize(13);
        info.setGravity(Gravity.CENTER);
        LinearLayout.LayoutParams infoLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        infoLp.topMargin = dp(8);
        panel.addView(info, infoLp);

        Button install = new Button(this);
        install.setText("Instalar APK");
        install.setTextColor(c(ThemeUtils.COLOR_ICON_HEADER));
        install.setBackground(rounded(c(ThemeUtils.COLOR_ACCENT), 18));
        install.setPadding(dp(16), dp(8), dp(16), dp(8));
        install.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                startApkInstall();
            }
        });
        LinearLayout.LayoutParams installLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        installLp.topMargin = dp(20);
        panel.addView(install, installLp);

        content.removeAllViews();
        content.addView(panel, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
    }

    private void startApkInstall() {
        try {
            if (Build.VERSION.SDK_INT >= 26 && !getPackageManager().canRequestPackageInstalls()) {
                toast("Permita a instalação de apps desconhecidos para o Meus Arquivos");
                Intent settings = new Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
                        Uri.parse("package:" + getPackageName()));
                startActivity(settings);
                return;
            }
            Uri uri = LocalFileProvider.getUriForFile(this, file);
            Intent intent = new Intent(Intent.ACTION_VIEW);
            intent.setDataAndType(uri, "application/vnd.android.package-archive");
            intent.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
            startActivity(intent);
        } catch (Throwable t) {
            toast("Não foi possível iniciar a instalação do APK");
        }
    }

    @Override
    protected void onPause() {
        super.onPause();
        if (webView != null) {
            try { webView.onPause(); } catch (Throwable ignored) {}
        }
        if (videoView != null) {
            try {
                videoPosition = videoView.getCurrentPosition();
                if (videoView.isPlaying()) {
                    videoView.pause();
                    videoPlaying = false;
                    if (videoPlayGlyph != null) videoPlayGlyph.setGlyph(GlyphView.PLAY, Color.WHITE);
                }
            } catch (Throwable ignored) {}
        }
        if (mediaPlayer != null) {
            try {
                if (mediaPlayer.isPlaying()) {
                    mediaPlayer.pause();
                    if (audioPlayGlyph != null) audioPlayGlyph.setGlyph(GlyphView.PLAY, Color.WHITE);
                }
            } catch (Throwable ignored) {}
        }
    }

    @Override
    protected void onResume() {
        super.onResume();
        if (webView != null) {
            try { webView.onResume(); } catch (Throwable ignored) {}
        }
        if (videoView != null && videoPosition > 0) {
            try {
                videoView.seekTo(videoPosition);
                videoView.start();
                videoPlaying = true;
                if (videoPlayGlyph != null) videoPlayGlyph.setGlyph(GlyphView.PAUSE, Color.WHITE);
            } catch (Throwable ignored) {}
        }
    }

    @Override
    protected void onDestroy() {
        destroyed = true;
        super.onDestroy();
        if (handler != null) {
            handler.removeCallbacksAndMessages(null);
        }
        audioUpdating = false;
        if (webView != null) {
            try {
                webView.stopLoading();
                webView.loadUrl("about:blank");
                webView.destroy();
            } catch (Throwable ignored) {
            }
            webView = null;
        }
        if (videoView != null) {
            try { videoView.stopPlayback(); } catch (Throwable ignored) {}
            videoView = null;
        }
        if (mediaPlayer != null) {
            try { mediaPlayer.release(); } catch (Throwable ignored) {}
            mediaPlayer = null;
        }
        if (mupdfExecutor != null) {
            final Document doc = mupdfDoc;
            mupdfDoc = null;
            try {
                mupdfExecutor.execute(new Runnable() {
                    @Override
                    public void run() {
                        if (doc != null) {
                            try { doc.destroy(); } catch (Throwable ignored) {}
                        }
                    }
                });
            } catch (Throwable ignored) {}
            try { mupdfExecutor.shutdown(); } catch (Throwable ignored) {}
            mupdfExecutor = null;
        }
        for (int i = 0; i < mupdfSlots.size(); i++) {
            PdfSlot slot = mupdfSlots.valueAt(i);
            if (slot != null && slot.bitmap != null) {
                try { slot.bitmap.recycle(); } catch (Throwable ignored) {}
            }
        }
        mupdfSlots.clear();
    }

    private static class PagedWebView extends WebView {
        PagedWebView(android.content.Context context) {
            super(context);
        }

        int horizontalRange() {
            return computeHorizontalScrollRange();
        }
    }
}
