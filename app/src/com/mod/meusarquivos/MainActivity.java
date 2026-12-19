package com.mod.meusarquivos;

import android.Manifest;
import android.app.Activity;
import android.app.AlertDialog;
import android.content.Context;
import android.content.DialogInterface;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.content.res.ColorStateList;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.Environment;
import android.os.StatFs;
import android.provider.Settings;
import android.text.Editable;
import android.text.TextUtils;
import android.text.TextWatcher;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.inputmethod.InputMethodManager;
import android.widget.AdapterView;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.GridLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ListView;
import android.widget.ProgressBar;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import java.io.File;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;

public class MainActivity extends Activity {

    private static final int REQ_PERMISSION = 100;

    private int tab = 1;
    private File currentDir;
    private String query = "";
    private boolean searchActive = false;
    private int sortMode = 0;

    private View mainView;
    private View permissionPanel;

    private TextView titleView;
    private GlyphView backBtn;
    private GlyphView searchBtn;
    private GlyphView sortBtn;
    private GlyphView moreBtn;

    private FrameLayout contentContainer;
    private View categoriesView;
    private View recentsView;
    private View filesView;

    private TextView storageText;
    private ProgressBar storageBar;
    private LinearLayout foldersContainer;

    private ListView recentsList;
    private TextView recentsEmpty;
    private FileListAdapter recentsAdapter;

    private LinearLayout searchRow;
    private EditText searchEdit;
    private TextView pathText;
    private ListView filesList;
    private TextView filesEmpty;
    private FileListAdapter filesAdapter;

    private LinearLayout navRecents;
    private LinearLayout navCategories;
    private LinearLayout navFiles;
    private GlyphView navRecentsIcon;
    private GlyphView navCategoriesIcon;
    private GlyphView navFilesIcon;
    private TextView navRecentsLabel;
    private TextView navCategoriesLabel;
    private TextView navFilesLabel;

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
        currentDir = Environment.getExternalStorageDirectory();

        FrameLayout root = new FrameLayout(this);
        root.setBackgroundColor(c(ThemeUtils.COLOR_BG));

        mainView = buildMainView();
        root.addView(mainView, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));

        permissionPanel = buildPermissionPanel();
        root.addView(permissionPanel, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        permissionPanel.setVisibility(View.GONE);

        setContentView(root);
        showTab(1);
    }

    private boolean hasStoragePermission() {
        if (Build.VERSION.SDK_INT >= 30) {
            return Environment.isExternalStorageManager();
        }
        return checkSelfPermission(Manifest.permission.READ_EXTERNAL_STORAGE)
                == PackageManager.PERMISSION_GRANTED;
    }

    private void requestStoragePermission() {
        try {
            if (Build.VERSION.SDK_INT >= 30) {
                Intent intent = new Intent(Settings.ACTION_MANAGE_APP_ALL_FILES_ACCESS_PERMISSION);
                intent.setData(Uri.parse("package:" + getPackageName()));
                startActivity(intent);
            } else {
                requestPermissions(new String[]{
                        Manifest.permission.READ_EXTERNAL_STORAGE,
                        Manifest.permission.WRITE_EXTERNAL_STORAGE}, REQ_PERMISSION);
            }
        } catch (Throwable t) {
            try {
                if (Build.VERSION.SDK_INT >= 30) {
                    startActivity(new Intent(Settings.ACTION_MANAGE_ALL_FILES_ACCESS_PERMISSION));
                }
            } catch (Throwable ignored) {
            }
        }
    }

    private View buildPermissionPanel() {
        LinearLayout panel = new LinearLayout(this);
        panel.setOrientation(LinearLayout.VERTICAL);
        panel.setGravity(Gravity.CENTER);
        panel.setBackgroundColor(c(ThemeUtils.COLOR_SURFACE));
        panel.setPadding(dp(28), dp(28), dp(28), dp(28));

        FrameLayout iconWrap = new FrameLayout(this);
        iconWrap.setBackground(rounded(c(ThemeUtils.COLOR_ACCENT), 28));
        GlyphView icon = new GlyphView(this);
        icon.setGlyph(GlyphView.FOLDER, c(ThemeUtils.COLOR_ICON_HEADER));
        FrameLayout.LayoutParams iconLp = new FrameLayout.LayoutParams(dp(38), dp(38));
        iconLp.gravity = Gravity.CENTER;
        iconWrap.addView(icon, iconLp);
        panel.addView(iconWrap, new LinearLayout.LayoutParams(dp(96), dp(96)));

        TextView title = new TextView(this);
        title.setText("Permitir acesso aos arquivos");
        title.setTextColor(c(ThemeUtils.COLOR_TEXT_DARK));
        title.setTextSize(20);
        title.setTypeface(Typeface.DEFAULT_BOLD);
        title.setGravity(Gravity.CENTER);
        LinearLayout.LayoutParams titleLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        titleLp.topMargin = dp(20);
        panel.addView(title, titleLp);

        TextView desc = new TextView(this);
        desc.setText("Para mostrar seus documentos, fotos, vídeos e músicas, o Meus Arquivos precisa acessar o armazenamento interno. Tudo funciona offline e nada é enviado para a internet.");
        desc.setTextColor(c(ThemeUtils.COLOR_TEXT_GRAY));
        desc.setTextSize(14);
        desc.setGravity(Gravity.CENTER);
        desc.setLineSpacing(dp(3), 1f);
        LinearLayout.LayoutParams descLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        descLp.topMargin = dp(10);
        descLp.leftMargin = dp(6);
        descLp.rightMargin = dp(6);
        panel.addView(desc, descLp);

        TextView button = new TextView(this);
        button.setText("Permitir acesso");
        button.setTextColor(c(ThemeUtils.COLOR_ICON_HEADER));
        button.setTextSize(15);
        button.setTypeface(Typeface.DEFAULT_BOLD);
        button.setGravity(Gravity.CENTER);
        button.setBackground(rounded(c(ThemeUtils.COLOR_ACCENT), 24));
        button.setPadding(dp(20), dp(14), dp(20), dp(14));
        button.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                requestStoragePermission();
            }
        });
        LinearLayout.LayoutParams btnLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        btnLp.topMargin = dp(24);
        panel.addView(button, btnLp);
        return panel;
    }

    private View buildMainView() {
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundColor(c(ThemeUtils.COLOR_BG));

        root.addView(buildTopBar(), new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, dp(48)));

        contentContainer = new FrameLayout(this);
        root.addView(contentContainer, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));

        categoriesView = buildCategoriesView();
        recentsView = buildRecentsView();
        filesView = buildFilesView();
        contentContainer.addView(categoriesView, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        contentContainer.addView(recentsView, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        contentContainer.addView(filesView, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));

        root.addView(buildBottomNav(), new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, dp(58)));
        return root;
    }

    private View buildTopBar() {
        LinearLayout bar = new LinearLayout(this);
        bar.setOrientation(LinearLayout.HORIZONTAL);
        bar.setGravity(Gravity.CENTER_VERTICAL);
        bar.setBackground(ThemeUtils.glass(this, 0));
        bar.setPadding(dp(4), 0, dp(4), 0);

        backBtn = new GlyphView(this);
        backBtn.setGlyph(GlyphView.BACK, c(ThemeUtils.COLOR_TEXT_DARK));
        backBtn.setVisibility(View.GONE);
        backBtn.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                navigateUp();
            }
        });
        bar.addView(backBtn, new LinearLayout.LayoutParams(dp(36), dp(36)));

        titleView = new TextView(this);
        titleView.setText("Meus Arquivos");
        titleView.setTextColor(c(ThemeUtils.COLOR_TEXT_DARK));
        titleView.setTextSize(20);
        titleView.setTypeface(Typeface.DEFAULT_BOLD);
        titleView.setSingleLine(true);
        titleView.setEllipsize(TextUtils.TruncateAt.END);
        LinearLayout.LayoutParams titleLp = new LinearLayout.LayoutParams(
                0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        titleLp.leftMargin = dp(8);
        bar.addView(titleView, titleLp);

        searchBtn = new GlyphView(this);
        searchBtn.setGlyph(GlyphView.SEARCH, c(ThemeUtils.COLOR_TEXT_DARK));
        searchBtn.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                toggleSearch();
            }
        });
        bar.addView(searchBtn, new LinearLayout.LayoutParams(dp(36), dp(36)));

        sortBtn = new GlyphView(this);
        sortBtn.setGlyph(GlyphView.SORT, c(ThemeUtils.COLOR_TEXT_DARK));
        sortBtn.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                showSortDialog();
            }
        });
        bar.addView(sortBtn, new LinearLayout.LayoutParams(dp(36), dp(36)));

        moreBtn = new GlyphView(this);
        moreBtn.setGlyph(GlyphView.MORE, c(ThemeUtils.COLOR_TEXT_DARK));
        moreBtn.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                showMoreMenu();
            }
        });
        bar.addView(moreBtn, new LinearLayout.LayoutParams(dp(36), dp(36)));
        return bar;
    }

    private void showMoreMenu() {
        String[] items = new String[]{
                getThemeMode() == ThemeUtils.THEME_DARK ? "Tema claro" : "Tema escuro",
                "Reiniciar visual",
                "Sobre"
        };
        new AlertDialog.Builder(this)
                .setTitle("Opções")
                .setItems(items, new DialogInterface.OnClickListener() {
                    @Override
                    public void onClick(DialogInterface dialog, int which) {
                        if (which == 0) {
                            int next = getThemeMode() == ThemeUtils.THEME_DARK
                                    ? ThemeUtils.THEME_LIGHT : ThemeUtils.THEME_DARK;
                            ThemeUtils.setThemeMode(MainActivity.this, next);
                            ThemeUtils.applyBars(MainActivity.this);
                            recreate();
                        } else if (which == 1) {
                            ThemeUtils.setThemeMode(MainActivity.this, -1);
                            ThemeUtils.applyBars(MainActivity.this);
                            recreate();
                        } else {
                            new AlertDialog.Builder(MainActivity.this)
                                    .setTitle("Sobre")
                                    .setMessage("Meus Arquivos\nVisual inspirado no Samsung Meus Arquivos\nTodos os arquivos ficam no dispositivo; nada é enviado para a internet.")
                                    .setPositiveButton("OK", null)
                                    .show();
                        }
                    }
                })
                .show();
    }

    private void showSortDialog() {
        final String[] options = new String[]{"Nome", "Data", "Tamanho"};
        new AlertDialog.Builder(this)
                .setTitle("Ordenar por")
                .setSingleChoiceItems(options, sortMode, new DialogInterface.OnClickListener() {
                    @Override
                    public void onClick(DialogInterface dialog, int which) {
                        sortMode = which;
                        dialog.dismiss();
                        loadCurrentDir();
                    }
                })
                .show();
    }

    private int getThemeMode() {
        return ThemeUtils.getThemeMode(this);
    }

    private View buildBottomNav() {
        LinearLayout nav = new LinearLayout(this);
        nav.setOrientation(LinearLayout.HORIZONTAL);
        nav.setBackground(ThemeUtils.glassTop(this, 22));
        nav.setElevation(dp(8));

        navRecents = buildNavItem("Recentes", GlyphView.RECENTS, 0);
        navCategories = buildNavItem("Categorias", GlyphView.CATEGORIES, 1);
        navFiles = buildNavItem("Arquivos", GlyphView.FILES, 2);
        nav.addView(navRecents, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.MATCH_PARENT, 1f));
        nav.addView(navCategories, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.MATCH_PARENT, 1f));
        nav.addView(navFiles, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.MATCH_PARENT, 1f));
        return nav;
    }

    private LinearLayout buildNavItem(String label, int glyph, final int targetTab) {
        LinearLayout item = new LinearLayout(this);
        item.setOrientation(LinearLayout.VERTICAL);
        item.setGravity(Gravity.CENTER);
        item.setClickable(true);
        item.setBackgroundColor(Color.TRANSPARENT);
        item.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                if (targetTab == 2 && tab == 2 && currentDir != null
                        && !currentDir.equals(Environment.getExternalStorageDirectory())) {
                    currentDir = Environment.getExternalStorageDirectory();
                    query = "";
                    if (searchEdit != null) searchEdit.setText("");
                }
                showTab(targetTab);
            }
        });

        GlyphView icon = new GlyphView(this);
        icon.setGlyph(glyph, c(ThemeUtils.COLOR_NAV_GRAY));
        item.addView(icon, new LinearLayout.LayoutParams(dp(25), dp(25)));

        TextView text = new TextView(this);
        text.setText(label);
        text.setTextColor(c(ThemeUtils.COLOR_NAV_GRAY));
        text.setTextSize(11);
        text.setGravity(Gravity.CENTER);
        LinearLayout.LayoutParams textLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        textLp.topMargin = dp(2);
        item.addView(text, textLp);

        if (targetTab == 0) {
            navRecentsIcon = icon;
            navRecentsLabel = text;
        } else if (targetTab == 1) {
            navCategoriesIcon = icon;
            navCategoriesLabel = text;
        } else {
            navFilesIcon = icon;
            navFilesLabel = text;
        }
        return item;
    }

    private boolean canNavigateUp() {
        if (currentDir == null) return false;
        File root = Environment.getExternalStorageDirectory();
        if (currentDir.equals(root)) return false;
        String rootPath = root.getAbsolutePath();
        String path = currentDir.getAbsolutePath();
        return path.startsWith(rootPath + File.separator) && currentDir.getParentFile() != null;
    }

    private void showTab(int newTab) {
        tab = newTab;
        categoriesView.setVisibility(tab == 1 ? View.VISIBLE : View.GONE);
        recentsView.setVisibility(tab == 0 ? View.VISIBLE : View.GONE);
        filesView.setVisibility(tab == 2 ? View.VISIBLE : View.GONE);

        searchBtn.setVisibility(tab == 2 ? View.VISIBLE : View.GONE);
        sortBtn.setVisibility(View.GONE);
        backBtn.setVisibility(tab == 2 && canNavigateUp() ? View.VISIBLE : View.GONE);

        navRecentsIcon.setGlyphColor(tab == 0 ? c(ThemeUtils.COLOR_ACCENT) : c(ThemeUtils.COLOR_NAV_GRAY));
        navCategoriesIcon.setGlyphColor(tab == 1 ? c(ThemeUtils.COLOR_ACCENT) : c(ThemeUtils.COLOR_NAV_GRAY));
        navFilesIcon.setGlyphColor(tab == 2 ? c(ThemeUtils.COLOR_ACCENT) : c(ThemeUtils.COLOR_NAV_GRAY));
        navRecentsLabel.setTextColor(tab == 0 ? c(ThemeUtils.COLOR_ACCENT) : c(ThemeUtils.COLOR_NAV_GRAY));
        navCategoriesLabel.setTextColor(tab == 1 ? c(ThemeUtils.COLOR_ACCENT) : c(ThemeUtils.COLOR_NAV_GRAY));
        navFilesLabel.setTextColor(tab == 2 ? c(ThemeUtils.COLOR_ACCENT) : c(ThemeUtils.COLOR_NAV_GRAY));

        if (tab == 0) {
            refreshRecents();
        } else if (tab == 1) {
            refreshCategories();
        } else {
            loadCurrentDir();
        }
    }

    private void refreshRecents() {
        List<File> list = FileUtils.getRecents(this);
        recentsAdapter.setFiles(list);
        recentsEmpty.setVisibility(list.isEmpty() ? View.VISIBLE : View.GONE);
    }

    private void refreshCategories() {
        File root = Environment.getExternalStorageDirectory();
        try {
            StatFs stat = new StatFs(root.getAbsolutePath());
            long total = stat.getTotalBytes();
            long available = stat.getAvailableBytes();
            long used = Math.max(0, total - available);
            storageText.setText(FileUtils.formatSize(used) + " usados de "
                    + FileUtils.formatSize(total) + "  •  " + FileUtils.formatSize(available) + " livres");
            storageBar.setProgress(total > 0 ? (int) Math.round(used * 100.0 / total) : 0);
        } catch (Throwable t) {
            storageText.setText("Armazenamento interno");
            storageBar.setProgress(0);
        }

        if (foldersContainer == null) return;
        foldersContainer.removeAllViews();
        String[] names = new String[]{"", "Download", "DCIM", "Pictures", "Documents", "Music", "Movies"};
        String[] labels = new String[]{"Armazenamento interno", "Downloads", "DCIM", "Imagens",
                "Documentos", "Músicas", "Vídeos"};
        for (int i = 0; i < names.length; i++) {
            final File folder = names[i].length() == 0 ? root : new File(root, names[i]);
            if (!folder.exists() || !folder.isDirectory()) continue;
            LinearLayout row = new LinearLayout(this);
            row.setOrientation(LinearLayout.HORIZONTAL);
            row.setGravity(Gravity.CENTER_VERTICAL);
            row.setBackground(ThemeUtils.glass(this, 16));
            row.setPadding(dp(14), dp(12), dp(14), dp(12));
            row.setClickable(true);

            GlyphView folderIcon = new GlyphView(this);
            folderIcon.setGlyph(GlyphView.FOLDER, c(ThemeUtils.COLOR_ACCENT));
            row.addView(folderIcon, new LinearLayout.LayoutParams(dp(26), dp(26)));

            TextView name = new TextView(this);
            name.setText(labels[i]);
            name.setTextColor(c(ThemeUtils.COLOR_TEXT_DARK));
            name.setTextSize(15);
            LinearLayout.LayoutParams nameLp = new LinearLayout.LayoutParams(
                    0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
            nameLp.leftMargin = dp(12);
            row.addView(name, nameLp);

            TextView arrow = new TextView(this);
            arrow.setText("›");
            arrow.setTextColor(c(ThemeUtils.COLOR_TEXT_GRAY));
            arrow.setTextSize(22);
            row.addView(arrow);

            row.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    currentDir = folder;
                    query = "";
                    searchActive = false;
                    if (searchEdit != null) searchEdit.setText("");
                    if (searchRow != null) searchRow.setVisibility(View.GONE);
                    showTab(2);
                }
            });
            LinearLayout.LayoutParams rowLp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            rowLp.bottomMargin = dp(8);
            foldersContainer.addView(row, rowLp);
        }
    }

    private View buildCategoriesView() {
        ScrollView scroll = new ScrollView(this);
        scroll.setBackgroundColor(c(ThemeUtils.COLOR_BG));
        scroll.setFillViewport(true);
        scroll.setClipToPadding(false);

        LinearLayout content = new LinearLayout(this);
        content.setOrientation(LinearLayout.VERTICAL);
        content.setPadding(dp(16), dp(16), dp(16), dp(24));
        scroll.addView(content, new ScrollView.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        LinearLayout card = new LinearLayout(this);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setBackground(ThemeUtils.glass(this, 22));
        card.setPadding(dp(18), dp(18), dp(18), dp(18));
        card.setElevation(dp(1));
        card.setClickable(true);
        card.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                currentDir = Environment.getExternalStorageDirectory();
                showTab(2);
            }
        });

        LinearLayout cardTop = new LinearLayout(this);
        cardTop.setOrientation(LinearLayout.HORIZONTAL);
        cardTop.setGravity(Gravity.CENTER_VERTICAL);

        FrameLayout cardIconWrap = new FrameLayout(this);
        cardIconWrap.setBackground(rounded(c(ThemeUtils.COLOR_ACCENT), 14));
        GlyphView cardIcon = new GlyphView(this);
        cardIcon.setGlyph(GlyphView.FOLDER, c(ThemeUtils.COLOR_ICON_HEADER));
        FrameLayout.LayoutParams cardIconLp = new FrameLayout.LayoutParams(dp(28), dp(28));
        cardIconLp.gravity = Gravity.CENTER;
        cardIconWrap.addView(cardIcon, cardIconLp);
        cardTop.addView(cardIconWrap, new LinearLayout.LayoutParams(dp(48), dp(48)));

        LinearLayout cardTexts = new LinearLayout(this);
        cardTexts.setOrientation(LinearLayout.VERTICAL);
        LinearLayout.LayoutParams cardTextsLp = new LinearLayout.LayoutParams(
                0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        cardTextsLp.leftMargin = dp(14);
        cardTop.addView(cardTexts, cardTextsLp);

        TextView cardTitle = new TextView(this);
        cardTitle.setText("Armazenamento interno");
        cardTitle.setTextColor(c(ThemeUtils.COLOR_TEXT_DARK));
        cardTitle.setTextSize(16);
        cardTitle.setTypeface(Typeface.DEFAULT_BOLD);
        cardTexts.addView(cardTitle);

        storageText = new TextView(this);
        storageText.setText("Calculando...");
        storageText.setTextColor(c(ThemeUtils.COLOR_TEXT_GRAY));
        storageText.setTextSize(12);
        LinearLayout.LayoutParams storageTextLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        storageTextLp.topMargin = dp(3);
        cardTexts.addView(storageText, storageTextLp);

        card.addView(cardTop, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        storageBar = new ProgressBar(this, null, android.R.attr.progressBarStyleHorizontal);
        storageBar.setMax(100);
        storageBar.setProgressTintList(ColorStateList.valueOf(c(ThemeUtils.COLOR_ACCENT)));
        storageBar.setProgressBackgroundTintList(ColorStateList.valueOf(c(ThemeUtils.COLOR_DIVIDER)));
        LinearLayout.LayoutParams barLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, dp(8));
        barLp.topMargin = dp(14);
        card.addView(storageBar, barLp);

        LinearLayout.LayoutParams cardLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        cardLp.bottomMargin = dp(22);
        content.addView(card, cardLp);

        TextView catTitle = new TextView(this);
        catTitle.setText("Categorias");
        catTitle.setTextColor(c(ThemeUtils.COLOR_TEXT_DARK));
        catTitle.setTextSize(17);
        catTitle.setTypeface(Typeface.DEFAULT_BOLD);
        LinearLayout.LayoutParams catTitleLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        catTitleLp.bottomMargin = dp(8);
        content.addView(catTitle, catTitleLp);

        GridLayout grid = new GridLayout(this);
        grid.setColumnCount(4);
        content.addView(grid, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        addCategoryImageCell(grid, "Imagens", R.drawable.quick_option_images, 0xFF2E9E5B, FileUtils.CAT_IMAGE);
        addCategoryImageCell(grid, "Vídeos", R.drawable.quick_option_videos, 0xFFE5484D, FileUtils.CAT_VIDEO);
        addCategoryImageCell(grid, "Músicas", R.drawable.quick_option_audio_files, 0xFF8E5BD9, FileUtils.CAT_AUDIO);
        addCategoryImageCell(grid, "Documentos", R.drawable.quick_option_documents, 0xFF0381FE, "documents");
        addCategoryImageCell(grid, "Downloads", R.drawable.quick_option_downloads, 0xFF00A8A8, "downloads");
        addCategoryImageCell(grid, "APK", R.drawable.quick_option_apk, 0xFFFF7A45, FileUtils.CAT_APK);

        TextView foldersTitle = new TextView(this);
        foldersTitle.setText("Pastas");
        foldersTitle.setTextColor(c(ThemeUtils.COLOR_TEXT_DARK));
        foldersTitle.setTextSize(17);
        foldersTitle.setTypeface(Typeface.DEFAULT_BOLD);
        LinearLayout.LayoutParams foldersTitleLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        foldersTitleLp.topMargin = dp(18);
        foldersTitleLp.bottomMargin = dp(10);
        content.addView(foldersTitle, foldersTitleLp);

        foldersContainer = new LinearLayout(this);
        foldersContainer.setOrientation(LinearLayout.VERTICAL);
        content.addView(foldersContainer, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        return scroll;
    }

    private void addCategoryImageCell(GridLayout grid, String label, int drawableRes,
                                      int tintColor, final String categoryKey) {
        ImageView icon = new ImageView(this);
        icon.setImageResource(drawableRes);
        icon.setColorFilter(tintColor);
        addCategoryCell(grid, label, icon, softColor(tintColor), categoryKey);
    }

    private void addCategoryGlyphCell(GridLayout grid, String label, int glyph,
                                      int fgColor, final String categoryKey) {
        GlyphView icon = new GlyphView(this);
        icon.setGlyph(glyph, fgColor);
        addCategoryCell(grid, label, icon, softColor(fgColor), categoryKey);
    }

    private int softColor(int color) {
        int alpha = ThemeUtils.getThemeMode(this) == ThemeUtils.THEME_DARK ? 0x33 : 0x1A;
        return (alpha << 24) | (color & 0x00FFFFFF);
    }

    private void addCategoryCell(GridLayout grid, String label, View icon, int circleBg,
                                 final String categoryKey) {
        LinearLayout cell = new LinearLayout(this);
        cell.setOrientation(LinearLayout.VERTICAL);
        cell.setGravity(Gravity.CENTER_HORIZONTAL);
        cell.setClickable(true);
        cell.setPadding(dp(2), dp(6), dp(2), dp(10));

        FrameLayout circle = new FrameLayout(this);
        circle.setBackground(rounded(circleBg, 30));
        FrameLayout.LayoutParams iconLp = new FrameLayout.LayoutParams(dp(34), dp(34));
        iconLp.gravity = Gravity.CENTER;
        circle.addView(icon, iconLp);
        cell.addView(circle, new LinearLayout.LayoutParams(dp(58), dp(58)));

        TextView text = new TextView(this);
        text.setText(label);
        text.setTextColor(c(ThemeUtils.COLOR_TEXT_DARK));
        text.setTextSize(12);
        text.setGravity(Gravity.CENTER);
        text.setSingleLine(true);
        text.setEllipsize(TextUtils.TruncateAt.END);
        LinearLayout.LayoutParams textLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        textLp.topMargin = dp(7);
        cell.addView(text, textLp);

        cell.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                openCategory(categoryKey);
            }
        });

        GridLayout.LayoutParams cellLp = new GridLayout.LayoutParams();
        cellLp.width = 0;
        cellLp.height = ViewGroup.LayoutParams.WRAP_CONTENT;
        cellLp.columnSpec = GridLayout.spec(GridLayout.UNDEFINED, 1f);
        cellLp.setMargins(0, 0, 0, 0);
        grid.addView(cell, cellLp);
    }

    private void openCategory(String key) {
        if ("downloads".equals(key)) {
            File downloads = new File(Environment.getExternalStorageDirectory(), "Download");
            if (downloads.exists() && downloads.isDirectory()) {
                currentDir = downloads;
                query = "";
                searchActive = false;
                if (searchEdit != null) searchEdit.setText("");
                if (searchRow != null) searchRow.setVisibility(View.GONE);
                showTab(2);
            } else {
                Toast.makeText(this, "Pasta Download não encontrada", Toast.LENGTH_SHORT).show();
            }
            return;
        }
        if ("all".equals(key)) {
            currentDir = Environment.getExternalStorageDirectory();
            showTab(2);
            return;
        }
        Intent intent = new Intent(this, CategoryActivity.class);
        intent.putExtra(CategoryActivity.EXTRA_CATEGORY, key);
        startActivity(intent);
    }

    private View buildRecentsView() {
        FrameLayout frame = new FrameLayout(this);
        frame.setBackgroundColor(c(ThemeUtils.COLOR_SURFACE));

        recentsList = new ListView(this);
        recentsList.setDivider(null);
        recentsList.setDividerHeight(0);
        recentsList.setBackgroundColor(c(ThemeUtils.COLOR_SURFACE));
        recentsList.setClipToPadding(false);
        recentsList.setPadding(0, dp(6), 0, dp(8));
        recentsAdapter = new FileListAdapter(this);
        recentsList.setAdapter(recentsAdapter);
        recentsList.setOnItemClickListener(new AdapterView.OnItemClickListener() {
            @Override
            public void onItemClick(AdapterView<?> parent, View view, int position, long id) {
                openFile(recentsAdapter.getItem(position));
            }
        });
        recentsList.setOnItemLongClickListener(new AdapterView.OnItemLongClickListener() {
            @Override
            public boolean onItemLongClick(AdapterView<?> parent, View view, int position, long id) {
                showFileOptions(recentsAdapter.getItem(position), true);
                return true;
            }
        });
        frame.addView(recentsList, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));

        recentsEmpty = new TextView(this);
        recentsEmpty.setText("Nenhum arquivo recente\nAbra um arquivo para vê-lo aqui");
        recentsEmpty.setTextColor(c(ThemeUtils.COLOR_TEXT_GRAY));
        recentsEmpty.setTextSize(14);
        recentsEmpty.setGravity(Gravity.CENTER);
        recentsEmpty.setLineSpacing(dp(4), 1f);
        frame.addView(recentsEmpty, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT,
                Gravity.CENTER));
        return frame;
    }

    private View buildFilesView() {
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundColor(c(ThemeUtils.COLOR_SURFACE));

        searchRow = new LinearLayout(this);
        searchRow.setOrientation(LinearLayout.HORIZONTAL);
        searchRow.setGravity(Gravity.CENTER_VERTICAL);
        searchRow.setBackground(ThemeUtils.glass(this, 24));
        searchRow.setPadding(dp(14), dp(2), dp(14), dp(2));
        searchRow.setVisibility(View.GONE);

        GlyphView searchIcon = new GlyphView(this);
        searchIcon.setGlyph(GlyphView.SEARCH, c(ThemeUtils.COLOR_TEXT_GRAY));
        searchRow.addView(searchIcon, new LinearLayout.LayoutParams(dp(20), dp(20)));

        searchEdit = new EditText(this);
        searchEdit.setBackgroundColor(Color.TRANSPARENT);
        searchEdit.setHint("Buscar nesta pasta");
        searchEdit.setHintTextColor(c(ThemeUtils.COLOR_TEXT_GRAY));
        searchEdit.setTextColor(c(ThemeUtils.COLOR_TEXT_DARK));
        searchEdit.setTextSize(15);
        searchEdit.setSingleLine(true);
        searchEdit.setPadding(dp(10), dp(10), dp(4), dp(10));
        LinearLayout.LayoutParams editLp = new LinearLayout.LayoutParams(
                0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        searchRow.addView(searchEdit, editLp);

        GlyphView clearSearch = new GlyphView(this);
        clearSearch.setGlyph(GlyphView.CLOSE, c(ThemeUtils.COLOR_TEXT_GRAY));
        clearSearch.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                searchEdit.setText("");
            }
        });
        searchRow.addView(clearSearch, new LinearLayout.LayoutParams(dp(20), dp(20)));

        searchEdit.addTextChangedListener(new TextWatcher() {
            @Override
            public void beforeTextChanged(CharSequence s, int start, int count, int after) {
            }

            @Override
            public void onTextChanged(CharSequence s, int start, int before, int count) {
                query = s == null ? "" : s.toString().trim().toLowerCase(Locale.getDefault());
                loadCurrentDir();
            }

            @Override
            public void afterTextChanged(Editable s) {
            }
        });

        LinearLayout.LayoutParams searchWrapLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        searchWrapLp.leftMargin = dp(12);
        searchWrapLp.rightMargin = dp(12);
        searchWrapLp.topMargin = dp(8);
        root.addView(searchRow, searchWrapLp);

        pathText = new TextView(this);
        pathText.setTextColor(c(ThemeUtils.COLOR_TEXT_GRAY));
        pathText.setTextSize(12);
        pathText.setSingleLine(true);
        pathText.setEllipsize(TextUtils.TruncateAt.START);
        pathText.setPadding(dp(16), dp(10), dp(16), dp(6));
        root.addView(pathText, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        View divider = new View(this);
        divider.setBackgroundColor(c(ThemeUtils.COLOR_DIVIDER));
        root.addView(divider, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, dp(1)));

        FrameLayout listFrame = new FrameLayout(this);
        root.addView(listFrame, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));

        filesList = new ListView(this);
        filesList.setDivider(null);
        filesList.setDividerHeight(0);
        filesList.setBackgroundColor(c(ThemeUtils.COLOR_SURFACE));
        filesList.setClipToPadding(false);
        filesList.setPadding(0, dp(4), 0, dp(8));
        filesAdapter = new FileListAdapter(this);
        filesList.setAdapter(filesAdapter);
        filesList.setOnItemClickListener(new AdapterView.OnItemClickListener() {
            @Override
            public void onItemClick(AdapterView<?> parent, View view, int position, long id) {
                File f = filesAdapter.getItem(position);
                if (f.isDirectory()) {
                    currentDir = f;
                    query = "";
                    if (searchEdit != null) searchEdit.setText("");
                    loadCurrentDir();
                } else {
                    openFile(f);
                }
            }
        });
        filesList.setOnItemLongClickListener(new AdapterView.OnItemLongClickListener() {
            @Override
            public boolean onItemLongClick(AdapterView<?> parent, View view, int position, long id) {
                showFileOptions(filesAdapter.getItem(position), false);
                return true;
            }
        });
        listFrame.addView(filesList, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));

        filesEmpty = new TextView(this);
        filesEmpty.setText("Pasta vazia");
        filesEmpty.setTextColor(c(ThemeUtils.COLOR_TEXT_GRAY));
        filesEmpty.setTextSize(14);
        filesEmpty.setGravity(Gravity.CENTER);
        listFrame.addView(filesEmpty, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT,
                Gravity.CENTER));
        return root;
    }

    private void toggleSearch() {
        searchActive = !searchActive;
        searchRow.setVisibility(searchActive ? View.VISIBLE : View.GONE);
        if (searchActive) {
            searchEdit.requestFocus();
            InputMethodManager imm = (InputMethodManager) getSystemService(Context.INPUT_METHOD_SERVICE);
            if (imm != null) imm.showSoftInput(searchEdit, InputMethodManager.SHOW_IMPLICIT);
        } else {
            searchEdit.setText("");
            query = "";
            InputMethodManager imm = (InputMethodManager) getSystemService(Context.INPUT_METHOD_SERVICE);
            if (imm != null) imm.hideSoftInputFromWindow(searchEdit.getWindowToken(), 0);
            loadCurrentDir();
        }
    }

    private void navigateUp() {
        if (!canNavigateUp()) return;
        File parent = currentDir.getParentFile();
        if (parent != null && parent.canRead()) {
            currentDir = parent;
            query = "";
            if (searchEdit != null) searchEdit.setText("");
            loadCurrentDir();
        }
    }

    private void updatePath() {
        File root = Environment.getExternalStorageDirectory();
        String base = "Armazenamento interno";
        if (currentDir != null && !currentDir.equals(root)) {
            String rootPath = root.getAbsolutePath();
            String path = currentDir.getAbsolutePath();
            if (path.startsWith(rootPath)) {
                String rel = path.substring(rootPath.length());
                while (rel.startsWith("/")) rel = rel.substring(1);
                if (rel.length() > 0) {
                    base = base + " › " + rel.replace("/", " › ");
                }
            } else {
                base = path;
            }
        }
        pathText.setText(base);
    }

    private void loadCurrentDir() {
        if (tab != 2) return;
        File root = Environment.getExternalStorageDirectory();
        if (currentDir == null || !currentDir.exists() || !currentDir.isDirectory()) {
            currentDir = root;
        }
        updatePath();
        backBtn.setVisibility(canNavigateUp() ? View.VISIBLE : View.GONE);

        File[] raw = currentDir.listFiles();
        List<File> list = new ArrayList<File>();
        if (raw != null) {
            for (File f : raw) {
                if (f == null || f.getName().startsWith(".")) continue;
                if (query.length() > 0
                        && !f.getName().toLowerCase(Locale.getDefault()).contains(query)) continue;
                list.add(f);
            }
        }
        Collections.sort(list, new Comparator<File>() {
            @Override
            public int compare(File a, File b) {
                boolean da = a.isDirectory();
                boolean db = b.isDirectory();
                if (da != db) return da ? -1 : 1;
                int c = Long.compare(b.lastModified(), a.lastModified());
                if (c != 0) return c;
                return a.getName().compareToIgnoreCase(b.getName());
            }
        });
        filesAdapter.setFiles(list);
        pathText.setText(pathText.getText().toString() + "  •  " + list.size()
                + (list.size() == 1 ? " item" : " itens"));
        if (list.isEmpty()) {
            filesEmpty.setText(query.length() > 0 ? "Nenhum resultado" : "Pasta vazia");
            filesEmpty.setVisibility(View.VISIBLE);
        } else {
            filesEmpty.setVisibility(View.GONE);
        }
    }

    private void openFile(File file) {
        if (file == null || !file.exists()) {
            Toast.makeText(this, "Arquivo não encontrado", Toast.LENGTH_SHORT).show();
            return;
        }
        FileUtils.recordOpen(this, file);
        Intent intent = new Intent(this, ViewerActivity.class);
        intent.putExtra(ViewerActivity.EXTRA_PATH, file.getAbsolutePath());
        startActivity(intent);
    }

    private void showFileOptions(final File file, final boolean fromRecents) {
        if (file == null || !file.exists()) return;
        if (file.isDirectory()) {
            String[] items = new String[]{"Abrir", "Detalhes"};
            new AlertDialog.Builder(this)
                    .setTitle(file.getName())
                    .setItems(items, new DialogInterface.OnClickListener() {
                        @Override
                        public void onClick(DialogInterface dialog, int which) {
                            if (which == 0) {
                                currentDir = file;
                                query = "";
                                if (searchEdit != null) searchEdit.setText("");
                                showTab(2);
                            } else {
                                showDetails(file);
                            }
                        }
                    })
                    .show();
            return;
        }
        String[] items = new String[]{"Abrir", "Abrir com", "Compartilhar", "Detalhes", "Excluir"};
        new AlertDialog.Builder(this)
                .setTitle(file.getName())
                .setItems(items, new DialogInterface.OnClickListener() {
                    @Override
                    public void onClick(DialogInterface dialog, int which) {
                        if (which == 0) {
                            openFile(file);
                        } else if (which == 1) {
                            FileUtils.openWith(MainActivity.this, file);
                        } else if (which == 2) {
                            FileUtils.share(MainActivity.this, file);
                        } else if (which == 3) {
                            showDetails(file);
                        } else {
                            confirmDelete(file, fromRecents);
                        }
                    }
                })
                .show();
    }

    private void showDetails(File file) {
        StringBuilder sb = new StringBuilder();
        sb.append("Nome: ").append(file.getName()).append("\n\n");
        sb.append("Caminho: ").append(file.getAbsolutePath()).append("\n\n");
        if (file.isFile()) {
            sb.append("Tamanho: ").append(FileUtils.formatSize(file.length())).append("\n\n");
            sb.append("Tipo: ").append(FileUtils.mime(file)).append("\n\n");
        }
        sb.append("Modificado: ").append(FileUtils.formatDate(file.lastModified()));
        new AlertDialog.Builder(this)
                .setTitle("Detalhes")
                .setMessage(sb.toString())
                .setPositiveButton("OK", null)
                .show();
    }

    private void confirmDelete(final File file, final boolean fromRecents) {
        new AlertDialog.Builder(this)
                .setTitle("Excluir arquivo?")
                .setMessage(file.getName())
                .setNegativeButton("Cancelar", null)
                .setPositiveButton("Excluir", new DialogInterface.OnClickListener() {
                    @Override
                    public void onClick(DialogInterface dialog, int which) {
                        boolean ok = file.delete();
                        Toast.makeText(MainActivity.this,
                                ok ? "Arquivo excluído" : "Não foi possível excluir",
                                Toast.LENGTH_SHORT).show();
                        if (tab == 2) loadCurrentDir();
                        if (tab == 0) refreshRecents();
                        if (fromRecents) refreshRecents();
                    }
                })
                .show();
    }

    @Override
    protected void onResume() {
        super.onResume();
        ThemeUtils.applyBars(this);
        boolean allowed = hasStoragePermission();
        permissionPanel.setVisibility(allowed ? View.GONE : View.VISIBLE);
        mainView.setVisibility(allowed ? View.VISIBLE : View.GONE);
        if (allowed) {
            if (tab == 1) {
                refreshCategories();
            } else if (tab == 0) {
                refreshRecents();
            } else {
                loadCurrentDir();
            }
        }
    }

    @Override
    public void onRequestPermissionsResult(int requestCode, String[] permissions, int[] grantResults) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults);
        if (requestCode == REQ_PERMISSION) {
            boolean allowed = hasStoragePermission();
            permissionPanel.setVisibility(allowed ? View.GONE : View.VISIBLE);
            mainView.setVisibility(allowed ? View.VISIBLE : View.GONE);
            if (allowed) showTab(tab);
        }
    }

    @Override
    public void onBackPressed() {
        if (tab == 2 && canNavigateUp()) {
            navigateUp();
            return;
        }
        if (tab != 1) {
            showTab(1);
            return;
        }
        super.onBackPressed();
    }
}
