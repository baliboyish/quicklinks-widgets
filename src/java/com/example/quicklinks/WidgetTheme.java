package com.example.quicklinks;

import android.content.Context;
import android.content.SharedPreferences;

/**
 * Per-widget theme selection store (scaffolding v1.8.0, first real
 * theme v1.9.0).
 *
 * Each widget instance (appWidgetId) can carry a stored theme choice
 * under the key "theme:<appWidgetId>" in the "widget_themes" prefs.
 * Providers read the value at render time. Cream Mock is the default:
 * an unset value — and any value other than a recognised theme —
 * resolves to the Cream Mock layouts, so existing widgets render
 * exactly as before. THEME_DARK is implemented since v1.9.0 (dark
 * layout variants of all four widgets, picked in MainActivity's
 * "Widget Themes" section); THEME_CUPERTINO, THEME_FIESTA and
 * THEME_ARCADE are implemented since v1.10.0, THEME_NOTHING since
 * v1.11.0, THEME_FROSTED since v1.12.0, and THEME_NEON since
 * v1.17.0 (per-theme layout variants of all four widgets);
 * light/oled remain reserved names.
 */
public final class WidgetTheme {

    public static final String THEME_CREAM = "cream";
    public static final String THEME_DARK = "dark";   // implemented in v1.9.0
    public static final String THEME_CUPERTINO = "cupertino"; // v1.10.0
    public static final String THEME_FIESTA = "fiesta";       // v1.10.0
    public static final String THEME_ARCADE = "arcade";       // v1.10.0
    public static final String THEME_NOTHING = "nothing";     // v1.11.0
    public static final String THEME_FROSTED = "frosted";     // v1.12.0
    public static final String THEME_NEON = "neon";           // v1.17.0
    public static final String THEME_LIGHT = "light"; // reserved, not rendered yet
    public static final String THEME_OLED = "oled";   // reserved, not rendered yet

    private static final String PREFS = "widget_themes";
    private static final String KEY_PREFIX = "theme:";

    private WidgetTheme() {}

    /** Stored theme for this widget instance; THEME_CREAM when unset. */
    public static String getTheme(Context context, int appWidgetId) {
        SharedPreferences prefs =
                context.getSharedPreferences(PREFS, Context.MODE_PRIVATE);
        return prefs.getString(KEY_PREFIX + appWidgetId, THEME_CREAM);
    }

    /** Store a theme choice (written by MainActivity's theme picker). */
    public static void setTheme(Context context, int appWidgetId, String theme) {
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
                .edit()
                .putString(KEY_PREFIX + appWidgetId, theme)
                .apply();
    }
}
