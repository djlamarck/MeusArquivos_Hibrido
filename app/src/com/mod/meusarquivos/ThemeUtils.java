package com.mod.meusarquivos;

import android.app.Activity;
import android.content.Context;
import android.content.SharedPreferences;
import android.graphics.drawable.GradientDrawable;
import android.os.Build;
import android.view.View;
import android.view.Window;
import android.view.WindowManager;

public class ThemeUtils {

    public static final int THEME_LIGHT = 0;
    public static final int THEME_DARK = 1;

    public static final int COLOR_HEADER = 0;
    public static final int COLOR_BG = 1;
    public static final int COLOR_SURFACE = 2;
    public static final int COLOR_TEXT_DARK = 3;
    public static final int COLOR_TEXT_GRAY = 4;
    public static final int COLOR_NAV_GRAY = 5;
    public static final int COLOR_DIVIDER = 6;
    public static final int COLOR_ACCENT = 7;
    public static final int COLOR_ICON_HEADER = 8;

    private static final int[][] PALETTE = {
            {
                    0xFFFFFFFF, // header / app bar light
                    0xFFF4F5F7, // background light
                    0xFFFFFFFF, // surface light
                    0xFF101010, // text primary light
                    0xFF6E6E73, // text secondary light
                    0xFF8E8E93, // nav inactive light
                    0xFFECECEC, // divider light
                    0xFF0381FE, // One UI accent light
                    0xFFFFFFFF, // on-accent icon light
            },
            {
                    0xFF1C1C1E, // header / app bar dark
                    0xFF121212, // background dark
                    0xFF1C1C1E, // surface dark
                    0xFFF2F2F2, // text primary dark
                    0xFFA8A8AD, // text secondary dark
                    0xFF8E8E93, // nav inactive dark
                    0xFF2C2C2E, // divider dark
                    0xFF4DA3FF, // One UI accent dark
                    0xFFFFFFFF, // on-accent icon dark
            }
    };

    private static final String PREFS = "meusarquivos_theme";
    private static final String KEY_MODE = "theme_mode";

    public static int getThemeMode(Context context) {
        SharedPreferences sp = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE);
        int mode = sp.getInt(KEY_MODE, -1);
        if (mode == -1) {
            return isSystemDark(context) ? THEME_DARK : THEME_LIGHT;
        }
        return mode;
    }

    public static boolean isSystemDark(Context context) {
        return (context.getResources().getConfiguration().uiMode
                & android.content.res.Configuration.UI_MODE_NIGHT_MASK)
                == android.content.res.Configuration.UI_MODE_NIGHT_YES;
    }

    public static int get(Context context, int which) {
        return PALETTE[getThemeMode(context)][which];
    }

    public static int getHeader(Context context) { return get(context, COLOR_HEADER); }
    public static int getBg(Context context) { return get(context, COLOR_BG); }
    public static int getSurface(Context context) { return get(context, COLOR_SURFACE); }
    public static int getTextDark(Context context) { return get(context, COLOR_TEXT_DARK); }
    public static int getTextGray(Context context) { return get(context, COLOR_TEXT_GRAY); }
    public static int getNavGray(Context context) { return get(context, COLOR_NAV_GRAY); }
    public static int getDivider(Context context) { return get(context, COLOR_DIVIDER); }
    public static int getAccent(Context context) { return get(context, COLOR_ACCENT); }
    public static int getIconHeader(Context context) { return get(context, COLOR_ICON_HEADER); }

    public static void setThemeMode(Context context, int mode) {
        SharedPreferences sp = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE);
        sp.edit().putInt(KEY_MODE, mode).apply();
    }

    public static void applyTheme(Activity activity) {
        activity.setTheme(getThemeMode(activity) == THEME_DARK
                ? R.style.AppTheme_Dark : R.style.AppTheme);
    }

    public static void applyBars(Activity activity) {
        if (Build.VERSION.SDK_INT < 21) return;
        Window w = activity.getWindow();
        w.addFlags(WindowManager.LayoutParams.FLAG_DRAWS_SYSTEM_BAR_BACKGROUNDS);
        w.clearFlags(WindowManager.LayoutParams.FLAG_TRANSLUCENT_STATUS
                | WindowManager.LayoutParams.FLAG_TRANSLUCENT_NAVIGATION);
        w.setStatusBarColor(getHeader(activity));
        w.setNavigationBarColor(getBg(activity));
        boolean dark = getThemeMode(activity) == THEME_DARK;
        if (Build.VERSION.SDK_INT >= 23) {
            int flags = w.getDecorView().getSystemUiVisibility();
            if (dark) {
                flags &= ~View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR;
            } else {
                flags |= View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR;
            }
            if (Build.VERSION.SDK_INT >= 26) {
                if (dark) {
                    flags &= ~View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR;
                } else {
                    flags |= View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR;
                }
            }
            w.getDecorView().setSystemUiVisibility(flags);
        }
    }

    public static int dp(Context context, float value) {
        return Math.round(value * context.getResources().getDisplayMetrics().density);
    }

    public static GradientDrawable glass(Context context, float radiusDp) {
        return glass(context, radiusDp, false);
    }

    public static GradientDrawable glassTop(Context context, float radiusDp) {
        return glass(context, radiusDp, true);
    }

    private static GradientDrawable glass(Context context, float radiusDp, boolean topOnly) {
        boolean dark = getThemeMode(context) == THEME_DARK;
        int top = dark ? 0xE61F1F21 : 0xF2FFFFFF;
        int bottom = dark ? 0xCC171719 : 0xD9F7F9FC;
        GradientDrawable d = new GradientDrawable(
                GradientDrawable.Orientation.TOP_BOTTOM, new int[]{top, bottom});
        float r = dp(context, radiusDp);
        if (topOnly) {
            d.setCornerRadii(new float[]{r, r, r, r, 0, 0, 0, 0});
        } else {
            d.setCornerRadius(r);
        }
        d.setStroke(Math.max(1, dp(context, 1)), dark ? 0x33FFFFFF : 0x80FFFFFF);
        return d;
    }
}
