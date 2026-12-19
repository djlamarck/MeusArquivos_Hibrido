package com.mod.meusarquivos;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.DialogInterface;
import android.content.Intent;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.os.Bundle;
import android.os.Environment;
import android.os.Handler;
import android.os.Looper;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.AdapterView;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.ListView;
import android.widget.TextView;

import java.io.File;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;

public class CategoryActivity extends Activity {

    public static final String EXTRA_CATEGORY = "category";

    private static final int BLUE = 0xFF1565C0;

    private final List<File> allFiles = new ArrayList<File>();
    private final List<File> shownFiles = new ArrayList<File>();
    private FileListAdapter adapter;
    private String category;
    private String filter = "";
    private TextView progressView;
    private TextView centerMessage;
    private ListView listView;
    private Handler handler;

    private int dp(int value) {
        return Math.round(value * getResources().getDisplayMetrics().density);
    }

    private int c(int which) {
        return ThemeUtils.get(this, which);
    }

    private GradientDrawable rounded(int color, float radiusDp) {
        GradientDrawable d = new GradientDrawable();
        d.setColor(color);
        d.setCornerRadius(Math.round(radiusDp * getResources().getDisplayMetrics().density));
        return d;
    }

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        ThemeUtils.applyTheme(this);
        super.onCreate(savedInstanceState);
        ThemeUtils.applyBars(this);
        category = getIntent() != null ? getIntent().getStringExtra(EXTRA_CATEGORY) : null;
        if (category == null) category = FileUtils.CAT_IMAGE;
        handler = new Handler(Looper.getMainLooper());

        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundColor(c(ThemeUtils.COLOR_SURFACE));

        LinearLayout top = new LinearLayout(this);
        top.setOrientation(LinearLayout.HORIZONTAL);
        top.setGravity(Gravity.CENTER_VERTICAL);
        top.setBackground(ThemeUtils.glass(this, 0));
        top.setPadding(dp(4), 0, dp(12), 0);

        GlyphView back = new GlyphView(this);
        back.setGlyph(GlyphView.BACK, c(ThemeUtils.COLOR_TEXT_DARK));
        back.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                finish();
            }
        });
        top.addView(back, new LinearLayout.LayoutParams(dp(36), dp(36)));

        LinearLayout titles = new LinearLayout(this);
        titles.setOrientation(LinearLayout.VERTICAL);
        LinearLayout.LayoutParams titlesLp = new LinearLayout.LayoutParams(
                0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        titlesLp.leftMargin = dp(6);
        top.addView(titles, titlesLp);

        TextView title = new TextView(this);
        title.setText(titleFor(category));
        title.setTextColor(c(ThemeUtils.COLOR_TEXT_DARK));
        title.setTextSize(17);
        title.setTypeface(Typeface.DEFAULT_BOLD);
        title.setSingleLine(true);
        titles.addView(title);

        progressView = new TextView(this);
        progressView.setText("Procurando arquivos...");
        progressView.setTextColor(c(ThemeUtils.COLOR_TEXT_GRAY));
        progressView.setTextSize(11);
        titles.addView(progressView);

        root.addView(top, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, dp(48)));

        LinearLayout searchWrap = new LinearLayout(this);
        searchWrap.setOrientation(LinearLayout.HORIZONTAL);
        searchWrap.setGravity(Gravity.CENTER_VERTICAL);
        searchWrap.setBackground(ThemeUtils.glass(this, 24));
        searchWrap.setPadding(dp(14), dp(2), dp(14), dp(2));

        GlyphView searchIcon = new GlyphView(this);
        searchIcon.setGlyph(GlyphView.SEARCH, c(ThemeUtils.COLOR_TEXT_GRAY));
        searchWrap.addView(searchIcon, new LinearLayout.LayoutParams(dp(20), dp(20)));

        EditText search = new EditText(this);
        search.setBackgroundColor(Color.TRANSPARENT);
        search.setHint("Buscar");
        search.setHintTextColor(c(ThemeUtils.COLOR_TEXT_GRAY));
        search.setTextColor(c(ThemeUtils.COLOR_TEXT_DARK));
        search.setTextSize(15);
        search.setSingleLine(true);
        search.setPadding(dp(10), dp(10), dp(4), dp(10));
        searchWrap.addView(search, new LinearLayout.LayoutParams(
                0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

        GlyphView clearSearch = new GlyphView(this);
        clearSearch.setGlyph(GlyphView.CLOSE, c(ThemeUtils.COLOR_TEXT_GRAY));
        clearSearch.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                search.setText("");
            }
        });
        searchWrap.addView(clearSearch, new LinearLayout.LayoutParams(dp(20), dp(20)));

        search.addTextChangedListener(new TextWatcher() {
            @Override
            public void beforeTextChanged(CharSequence s, int start, int count, int after) {
            }

            @Override
            public void onTextChanged(CharSequence s, int start, int before, int count) {
                filter = s == null ? "" : s.toString().trim().toLowerCase(Locale.getDefault());
                applyFilter();
            }

            @Override
            public void afterTextChanged(Editable s) {
            }
        });

        LinearLayout.LayoutParams searchLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        searchLp.leftMargin = dp(12);
        searchLp.rightMargin = dp(12);
        searchLp.topMargin = dp(10);
        searchLp.bottomMargin = dp(4);
        root.addView(searchWrap, searchLp);

        FrameLayout frame = new FrameLayout(this);
        root.addView(frame, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));

        listView = new ListView(this);
        listView.setDivider(null);
        listView.setDividerHeight(0);
        listView.setBackgroundColor(c(ThemeUtils.COLOR_SURFACE));
        listView.setClipToPadding(false);
        listView.setPadding(0, dp(4), 0, dp(12));
        adapter = new FileListAdapter(this);
        listView.setAdapter(adapter);
        listView.setOnItemClickListener(new AdapterView.OnItemClickListener() {
            @Override
            public void onItemClick(AdapterView<?> parent, View view, int position, long id) {
                File f = adapter.getItem(position);
                FileUtils.recordOpen(CategoryActivity.this, f);
                Intent intent = new Intent(CategoryActivity.this, ViewerActivity.class);
                intent.putExtra(ViewerActivity.EXTRA_PATH, f.getAbsolutePath());
                startActivity(intent);
            }
        });
        listView.setOnItemLongClickListener(new AdapterView.OnItemLongClickListener() {
            @Override
            public boolean onItemLongClick(AdapterView<?> parent, View view, int position, long id) {
                showOptions(adapter.getItem(position));
                return true;
            }
        });
        frame.addView(listView, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));

        centerMessage = new TextView(this);
        centerMessage.setText("Procurando arquivos...");
        centerMessage.setTextColor(c(ThemeUtils.COLOR_TEXT_GRAY));
        centerMessage.setTextSize(14);
        centerMessage.setGravity(Gravity.CENTER);
        frame.addView(centerMessage, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT,
                Gravity.CENTER));

        setContentView(root);
        startScan();
    }

    private String titleFor(String cat) {
        if (FileUtils.CAT_IMAGE.equals(cat)) return "Imagens";
        if (FileUtils.CAT_VIDEO.equals(cat)) return "Vídeos";
        if (FileUtils.CAT_AUDIO.equals(cat)) return "Músicas";
        if (FileUtils.CAT_APK.equals(cat)) return "APK";
        if (FileUtils.CAT_ARCHIVE.equals(cat)) return "Compactados";
        if ("documents".equals(cat)) return "Documentos";
        return "Arquivos";
    }

    private boolean matches(File file) {
        if (file == null || !file.isFile()) return false;
        String cat = FileUtils.category(file);
        if (FileUtils.CAT_IMAGE.equals(category)) return FileUtils.CAT_IMAGE.equals(cat);
        if (FileUtils.CAT_VIDEO.equals(category)) return FileUtils.CAT_VIDEO.equals(cat);
        if (FileUtils.CAT_AUDIO.equals(category)) return FileUtils.CAT_AUDIO.equals(cat);
        if (FileUtils.CAT_APK.equals(category)) return FileUtils.CAT_APK.equals(cat);
        if (FileUtils.CAT_ARCHIVE.equals(category)) return FileUtils.CAT_ARCHIVE.equals(cat);
        if ("documents".equals(category)) {
            return FileUtils.isDocumentFile(file);
        }
        return true;
    }

    private void startScan() {
        final Handler ui = handler;
        final String targetCategory = category;
        new Thread(new Runnable() {
            @Override
            public void run() {
                final List<File> found = new ArrayList<File>();
                ArrayDeque<File> stack = new ArrayDeque<File>();
                File root = Environment.getExternalStorageDirectory();
                stack.push(root);
                int visited = 0;
                while (!stack.isEmpty() && found.size() < 3000 && visited < 25000) {
                    File dir = stack.pop();
                    File[] children;
                    try {
                        children = dir.listFiles();
                    } catch (Throwable t) {
                        continue;
                    }
                    if (children == null) continue;
                    for (File child : children) {
                        if (child == null) continue;
                        visited++;
                        String name = child.getName();
                        if (name.startsWith(".")) continue;
                        if (child.isDirectory()) {
                            String path = child.getAbsolutePath();
                            if (path.contains("/Android/data") || path.contains("/Android/obb")) {
                                continue;
                            }
                            stack.push(child);
                        } else {
                            if (CategoryActivity.this.matchesFor(child, targetCategory)) {
                                found.add(child);
                            }
                        }
                    }
                }
                Collections.sort(found, new Comparator<File>() {
                    @Override
                    public int compare(File a, File b) {
                        int c = Long.compare(b.lastModified(), a.lastModified());
                        if (c != 0) return c;
                        return a.getName().compareToIgnoreCase(b.getName());
                    }
                });
                ui.post(new Runnable() {
                    @Override
                    public void run() {
                        allFiles.clear();
                        allFiles.addAll(found);
                        applyFilter(true);
                    }
                });
            }
        }, "category-scan").start();
    }

    private boolean matchesFor(File file, String cat) {
        if (file == null || !file.isFile()) return false;
        String c = FileUtils.category(file);
        if (FileUtils.CAT_IMAGE.equals(cat)) return FileUtils.CAT_IMAGE.equals(c);
        if (FileUtils.CAT_VIDEO.equals(cat)) return FileUtils.CAT_VIDEO.equals(c);
        if (FileUtils.CAT_AUDIO.equals(cat)) return FileUtils.CAT_AUDIO.equals(c);
        if (FileUtils.CAT_APK.equals(cat)) return FileUtils.CAT_APK.equals(c);
        if (FileUtils.CAT_ARCHIVE.equals(cat)) return FileUtils.CAT_ARCHIVE.equals(c);
        if ("documents".equals(cat)) return FileUtils.isDocumentFile(file);
        return true;
    }

    private void applyFilter() {
        applyFilter(false);
    }

    private void applyFilter(boolean scanDone) {
        shownFiles.clear();
        for (File f : allFiles) {
            if (filter.length() == 0
                    || f.getName().toLowerCase(Locale.getDefault()).contains(filter)) {
                shownFiles.add(f);
            }
        }
        adapter.setFiles(shownFiles);
        if (shownFiles.isEmpty()) {
            progressView.setText("0 arquivos");
            centerMessage.setText(scanDone
                    ? (filter.length() > 0 ? "Nenhum resultado" : "Nenhum arquivo nesta categoria")
                    : "Procurando arquivos...");
            centerMessage.setVisibility(View.VISIBLE);
        } else {
            progressView.setText(shownFiles.size() == 1 ? "1 arquivo" : shownFiles.size() + " arquivos");
            centerMessage.setVisibility(View.GONE);
        }
    }

    private void showOptions(final File file) {
        String[] items = new String[]{"Abrir", "Abrir com", "Compartilhar", "Detalhes", "Excluir"};
        new AlertDialog.Builder(this)
                .setTitle(file.getName())
                .setItems(items, new DialogInterface.OnClickListener() {
                    @Override
                    public void onClick(DialogInterface dialog, int which) {
                        if (which == 0) {
                            FileUtils.recordOpen(CategoryActivity.this, file);
                            Intent intent = new Intent(CategoryActivity.this, ViewerActivity.class);
                            intent.putExtra(ViewerActivity.EXTRA_PATH, file.getAbsolutePath());
                            startActivity(intent);
                        } else if (which == 1) {
                            FileUtils.openWith(CategoryActivity.this, file);
                        } else if (which == 2) {
                            FileUtils.share(CategoryActivity.this, file);
                        } else if (which == 3) {
                            StringBuilder sb = new StringBuilder();
                            sb.append("Nome: ").append(file.getName()).append("\n\n");
                            sb.append("Caminho: ").append(file.getAbsolutePath()).append("\n\n");
                            sb.append("Tamanho: ").append(FileUtils.formatSize(file.length())).append("\n\n");
                            sb.append("Tipo: ").append(FileUtils.mime(file)).append("\n\n");
                            sb.append("Modificado: ").append(FileUtils.formatDate(file.lastModified()));
                            new AlertDialog.Builder(CategoryActivity.this)
                                    .setTitle("Detalhes")
                                    .setMessage(sb.toString())
                                    .setPositiveButton("OK", null)
                                    .show();
                        } else {
                            new AlertDialog.Builder(CategoryActivity.this)
                                    .setTitle("Excluir arquivo?")
                                    .setMessage(file.getName())
                                    .setNegativeButton("Cancelar", null)
                                    .setPositiveButton("Excluir", new DialogInterface.OnClickListener() {
                                        @Override
                                        public void onClick(DialogInterface d, int w) {
                                            boolean ok = file.delete();
                                            android.widget.Toast.makeText(CategoryActivity.this,
                                                    ok ? "Arquivo excluído" : "Não foi possível excluir",
                                                    android.widget.Toast.LENGTH_SHORT).show();
                                            if (ok) {
                                                allFiles.remove(file);
                                                applyFilter(true);
                                            }
                                        }
                                    })
                                    .show();
                        }
                    }
                })
                .show();
    }
}
