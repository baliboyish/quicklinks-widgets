package com.example.quicklinks;

import android.app.Activity;
import android.appwidget.AppWidgetManager;
import android.content.ComponentName;
import android.content.Intent;
import android.graphics.Color;
import android.os.Bundle;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.RadioButton;
import android.widget.RadioGroup;
import android.widget.TextView;

// Welcome page (2026-10-25): shows the three widgets in the app's own
// theme, with short instructions. Since v1.9.0 it also hosts the
// "Widget Themes" picker: every widget instance currently placed on
// the home screen gets a Cream / Dark choice, stored per appWidgetId
// via WidgetTheme and applied immediately by re-rendering that one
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

        final int creamId = View.generateViewId();
        final int darkId = View.generateViewId();
        RadioGroup group = new RadioGroup(this);
        group.setOrientation(RadioGroup.HORIZONTAL);
        LinearLayout.LayoutParams groupParams = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT,
                LinearLayout.LayoutParams.WRAP_CONTENT);
        groupParams.topMargin = dp(4);
        group.setLayoutParams(groupParams);

        RadioButton cream = new RadioButton(this);
        cream.setId(creamId);
        cream.setText("Cream");
        cream.setTextColor(INK);
        cream.setTextSize(13);
        group.addView(cream);

        RadioButton dark = new RadioButton(this);
        dark.setId(darkId);
        dark.setText("Dark");
        dark.setTextColor(INK);
        dark.setTextSize(13);
        LinearLayout.LayoutParams darkParams = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT,
                LinearLayout.LayoutParams.WRAP_CONTENT);
        darkParams.leftMargin = dp(16);
        dark.setLayoutParams(darkParams);
        group.addView(dark);

        // Reflect the stored choice BEFORE wiring the listener, so
        // building the row doesn't fire a redundant store + update.
        boolean isDark = WidgetTheme.THEME_DARK.equals(
                WidgetTheme.getTheme(this, appWidgetId));
        group.check(isDark ? darkId : creamId);
        // No lambdas in this project: javac compiles against the
        // API 28 android.jar as bootclasspath, which has no
        // LambdaMetafactory — anonymous classes only.
        group.setOnCheckedChangeListener(new RadioGroup.OnCheckedChangeListener() {
            @Override
            public void onCheckedChanged(RadioGroup g, int checkedId) {
                String theme = checkedId == darkId
                        ? WidgetTheme.THEME_DARK : WidgetTheme.THEME_CREAM;
                WidgetTheme.setTheme(MainActivity.this, appWidgetId, theme);
                requestWidgetUpdate(provider, appWidgetId);
            }
        });
        row.addView(group);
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
