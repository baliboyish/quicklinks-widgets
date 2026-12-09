package com.example.quicklinks;

import android.app.Activity;
import android.appwidget.AppWidgetManager;
import android.content.ComponentName;
import android.content.Intent;
import android.graphics.Color;
import android.os.Bundle;
import android.view.View;
import android.widget.HorizontalScrollView;
import android.widget.LinearLayout;
import android.widget.RadioButton;
import android.widget.RadioGroup;
import android.widget.TextView;

// Welcome page (2026-10-25): shows the four widgets in the app's own
// theme, with short instructions. Since v1.9.0 it also hosts the
// "Widget Themes" picker: every widget instance currently placed on
// the home screen gets a theme choice (Cream / Dark since v1.9.0,
// plus Cupertino / Fiesta / Arcade since v1.10.0, Nothing since
// v1.11.0, and Frosted since v1.12.0), stored per appWidgetId via
// WidgetTheme and applied immediately by re-rendering that one
// widget — no need to remove and re-add it.
public class MainActivity extends Activity {

    private static final String[] TYPE_LABELS = {
            "AI Assistant", "AI Assistant Strip", "Beauty Calendar", "Quick Tools"
    };
    private static final Class<?>[] TYPE_PROVIDERS = {
            QuickLinksWidget.class, QuickLinksStripWidget.class,
            BeautyCalendarWidget.class, QuickLinksToolsWidget.class
    };

    private static final int INK = Color.parseColor("#2B2620");
    private static final int MUTED = Color.parseColor("#7A7264");

    // Picker choices, in display order (seven themes since v1.12.0).
    private static final String[] THEME_VALUES = {
            WidgetTheme.THEME_CREAM, WidgetTheme.THEME_DARK,
            WidgetTheme.THEME_CUPERTINO, WidgetTheme.THEME_FIESTA,
            WidgetTheme.THEME_ARCADE, WidgetTheme.THEME_NOTHING,
            WidgetTheme.THEME_FROSTED
    };
    private static final String[] THEME_LABELS = {
            "Cream", "Dark", "Cupertino", "Fiesta", "Arcade", "Nothing", "Frosted"
    };

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_main);
        getWindow().setStatusBarColor(Color.parseColor("#2B2620"));
        getWindow().setNavigationBarColor(Color.parseColor("#2B2620"));
    }

    @Override
    protected void onResume() {
        super.onResume();
        // Rebuilt on every resume: widgets may have been added or
        // removed while the app was in the background.
        buildThemeSection();
    }

    // ------------------------------------------------------ theme picker

    private void buildThemeSection() {
        LinearLayout container = findViewById(R.id.themes_container);
        if (container == null) {
            return;
        }
        container.removeAllViews();
        AppWidgetManager mgr = AppWidgetManager.getInstance(this);
        boolean any = false;
        for (int t = 0; t < TYPE_PROVIDERS.length; t++) {
            int[] ids = mgr.getAppWidgetIds(
                    new ComponentName(this, TYPE_PROVIDERS[t]));
            for (int id : ids) {
                container.addView(themeRow(TYPE_LABELS[t], TYPE_PROVIDERS[t], id, any));
                any = true;
            }
        }
        if (!any) {
            TextView hint = new TextView(this);
            hint.setText("No widgets placed yet. Add a widget to your home "
                    + "screen first, then choose its theme here.");
            hint.setTextColor(MUTED);
            hint.setTextSize(13);
            container.addView(hint);
        }
    }

    private View themeRow(String label, final Class<?> provider, final int appWidgetId,
                          boolean needsTopMargin) {
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.VERTICAL);
        LinearLayout.LayoutParams rowParams = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT);
        if (needsTopMargin) {
            rowParams.topMargin = dp(14);
        }
        row.setLayoutParams(rowParams);

        TextView name = new TextView(this);
        name.setText(label + "  ·  widget " + appWidgetId);
        name.setTextColor(INK);
        name.setTextSize(14);
        row.addView(name);

        // One radio button per theme. Seven options no longer fit
        // every screen width, so the group rides in a
        // HorizontalScrollView (v1.10.0).
        final int[] buttonIds = new int[THEME_VALUES.length];
        RadioGroup group = new RadioGroup(this);
        group.setOrientation(RadioGroup.HORIZONTAL);
        for (int i = 0; i < THEME_VALUES.length; i++) {
            buttonIds[i] = View.generateViewId();
            RadioButton button = new RadioButton(this);
            button.setId(buttonIds[i]);
            button.setText(THEME_LABELS[i]);
            button.setTextColor(INK);
            button.setTextSize(13);
            if (i > 0) {
                LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(
                        LinearLayout.LayoutParams.WRAP_CONTENT,
                        LinearLayout.LayoutParams.WRAP_CONTENT);
                params.leftMargin = dp(16);
                button.setLayoutParams(params);
            }
            group.addView(button);
        }

        HorizontalScrollView scroller = new HorizontalScrollView(this);
        scroller.setHorizontalScrollBarEnabled(false);
        LinearLayout.LayoutParams scrollerParams = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT);
        scrollerParams.topMargin = dp(4);
        scroller.setLayoutParams(scrollerParams);
        scroller.addView(group);

        // Reflect the stored choice BEFORE wiring the listener, so
        // building the row doesn't fire a redundant store + update.
        String stored = WidgetTheme.getTheme(this, appWidgetId);
        int checked = buttonIds[0];
        for (int i = 0; i < THEME_VALUES.length; i++) {
            if (THEME_VALUES[i].equals(stored)) {
                checked = buttonIds[i];
            }
        }
        group.check(checked);
        // No lambdas in this project: javac compiles against the
        // API 28 android.jar as bootclasspath, which has no
        // LambdaMetafactory — anonymous classes only.
        group.setOnCheckedChangeListener(new RadioGroup.OnCheckedChangeListener() {
            @Override
            public void onCheckedChanged(RadioGroup g, int checkedId) {
                String theme = THEME_VALUES[0];
                for (int i = 0; i < buttonIds.length; i++) {
                    if (buttonIds[i] == checkedId) {
                        theme = THEME_VALUES[i];
                    }
                }
                WidgetTheme.setTheme(MainActivity.this, appWidgetId, theme);
                requestWidgetUpdate(provider, appWidgetId);
            }
        });
        row.addView(scroller);
        return row;
    }

    // Ask the provider to re-render just this widget instance, through
    // the standard APPWIDGET_UPDATE broadcast AppWidgetProvider handles.
    private void requestWidgetUpdate(Class<?> provider, int appWidgetId) {
        Intent intent = new Intent(AppWidgetManager.ACTION_APPWIDGET_UPDATE);
        intent.setComponent(new ComponentName(this, provider));
        intent.putExtra(AppWidgetManager.EXTRA_APPWIDGET_IDS,
                new int[]{appWidgetId});
        sendBroadcast(intent);
    }

    private int dp(int value) {
        return Math.round(value * getResources().getDisplayMetrics().density);
    }
}
