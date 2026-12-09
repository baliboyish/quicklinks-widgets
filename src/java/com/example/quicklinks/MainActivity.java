package com.example.quicklinks;

import android.app.Activity;
import android.app.Dialog;
import android.appwidget.AppWidgetManager;
import android.content.ComponentName;
import android.content.Intent;
import android.graphics.Color;
import android.graphics.drawable.ColorDrawable;
import android.os.Build;
import android.os.Bundle;
import android.view.Gravity;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.view.Window;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

// Home page (redesigned v1.15.0, formerly the 2026-10-25 welcome page):
// compact header with a "?" help button, Gallery | Active segmented
// tabs. Gallery lists all four widgets with a live preview (real widget
// layouts <include>d in activity_main on a wallpaper stage) and an
// "+ Add" pin button. Active lists every placed widget instance with
// the seven theme swatches; the choice is stored per appWidgetId via
// the existing WidgetTheme store and applied immediately by
// re-rendering that one widget — no need to remove and re-add it.
//
// No lambdas in this project: javac compiles against the API 28
// android.jar as bootclasspath, which has no LambdaMetafactory —
// anonymous classes only.
public class MainActivity extends Activity {

    private static final String[] TYPE_LABELS = {
            "AI Assistant", "AI Assistant Strip", "Beauty Calendar", "Quick Tools"
    };
    private static final Class<?>[] TYPE_PROVIDERS = {
            QuickLinksWidget.class, QuickLinksStripWidget.class,
            BeautyCalendarWidget.class, QuickLinksToolsWidget.class
    };

    // Theme choices, in swatch order — index-aligned with SWATCH_IDS.
    private static final String[] THEME_VALUES = {
            WidgetTheme.THEME_CREAM, WidgetTheme.THEME_DARK,
            WidgetTheme.THEME_CUPERTINO, WidgetTheme.THEME_FIESTA,
            WidgetTheme.THEME_ARCADE, WidgetTheme.THEME_NOTHING,
            WidgetTheme.THEME_FROSTED
    };
    private static final int[] SWATCH_IDS = {
            R.id.swatch_cream, R.id.swatch_dark, R.id.swatch_cupertino,
            R.id.swatch_fiesta, R.id.swatch_arcade, R.id.swatch_nothing,
            R.id.swatch_frosted
    };

    private TextView tabGallery;
    private TextView tabActive;
    private LinearLayout containerGallery;
    private LinearLayout containerActive;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_main);
        int appBg = getResources().getColor(R.color.app_bg);
        getWindow().setStatusBarColor(appBg);
        getWindow().setNavigationBarColor(appBg);

        tabGallery = (TextView) findViewById(R.id.tab_gallery);
        tabActive = (TextView) findViewById(R.id.tab_active);
        containerGallery = (LinearLayout) findViewById(R.id.container_gallery);
        containerActive = (LinearLayout) findViewById(R.id.container_active);

        tabGallery.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                switchTab(true);
            }
        });
        tabActive.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                switchTab(false);
            }
        });

        findViewById(R.id.btn_help).setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                showHowToUseDialog();
            }
        });

        findViewById(R.id.btn_add_ai_full).setOnClickListener(addListener(QuickLinksWidget.class));
        findViewById(R.id.btn_add_ai_strip).setOnClickListener(addListener(QuickLinksStripWidget.class));
        findViewById(R.id.btn_add_calendar).setOnClickListener(addListener(BeautyCalendarWidget.class));
        findViewById(R.id.btn_add_tools).setOnClickListener(addListener(QuickLinksToolsWidget.class));
    }

    @Override
    protected void onResume() {
        super.onResume();
        // Rebuilt on every resume: widgets may have been added or
        // removed while the app was in the background.
        refreshActiveWidgets();
    }

    private View.OnClickListener addListener(final Class<?> providerClass) {
        return new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                pinWidget(providerClass);
            }
        };
    }

    // ------------------------------------------------------------- tabs

    private void switchTab(boolean showGallery) {
        containerGallery.setVisibility(showGallery ? View.VISIBLE : View.GONE);
        containerActive.setVisibility(showGallery ? View.GONE : View.VISIBLE);

        tabGallery.setBackgroundResource(showGallery ? R.drawable.app_segmented_active : 0);
        tabActive.setBackgroundResource(showGallery ? 0 : R.drawable.app_segmented_active);

        int primary = getResources().getColor(R.color.text_primary);
        int secondary = getResources().getColor(R.color.text_secondary);
        tabGallery.setTextColor(showGallery ? primary : secondary);
        tabActive.setTextColor(showGallery ? secondary : primary);
    }

    // --------------------------------------------------------- pinning

    private void pinWidget(Class<?> providerClass) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            AppWidgetManager awm = AppWidgetManager.getInstance(this);
            ComponentName provider = new ComponentName(this, providerClass);
            if (awm.isRequestPinAppWidgetSupported()) {
                awm.requestPinAppWidget(provider, null, null);
                return;
            }
        }
        Toast.makeText(this,
                "Long-press your home screen, then tap Widgets -> Quicklinks",
                Toast.LENGTH_LONG).show();
        showHowToUseDialog();
    }

    // --------------------------------------------------- active widgets

    private void refreshActiveWidgets() {
        if (containerActive == null) {
            return;
        }
        containerActive.removeAllViews();
        int total = 0;
        for (int t = 0; t < TYPE_PROVIDERS.length; t++) {
            total += addActiveSection(TYPE_LABELS[t], TYPE_PROVIDERS[t]);
        }
        tabActive.setText("Active (" + total + ")");

        if (total == 0) {
            TextView empty = new TextView(this);
            empty.setText("No widgets placed yet.\nAdd one from the Gallery tab.");
            empty.setGravity(Gravity.CENTER);
            empty.setPadding(dp(32), dp(48), dp(32), dp(48));
            empty.setTextSize(13);
            empty.setTextColor(getResources().getColor(R.color.text_secondary));
            containerActive.addView(empty);
        }
    }

    private int addActiveSection(String label, final Class<?> providerClass) {
        AppWidgetManager awm = AppWidgetManager.getInstance(this);
        int[] ids = awm.getAppWidgetIds(new ComponentName(this, providerClass));
        LayoutInflater inflater = LayoutInflater.from(this);

        for (int i = 0; i < ids.length; i++) {
            final int widgetId = ids[i];
            View card = inflater.inflate(R.layout.item_active_widget, containerActive, false);
            ((TextView) card.findViewById(R.id.tv_widget_name)).setText(label);
            ((TextView) card.findViewById(R.id.tv_widget_id)).setText("#" + widgetId);

            final View[] swatches = new View[SWATCH_IDS.length];
            for (int s = 0; s < SWATCH_IDS.length; s++) {
                swatches[s] = card.findViewById(SWATCH_IDS[s]);
            }

            String current = WidgetTheme.getTheme(this, widgetId);
            markSwatches(current, swatches);

            View.OnClickListener listener = new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    String chosen = WidgetTheme.THEME_CREAM;
                    for (int s = 0; s < swatches.length; s++) {
                        if (v == swatches[s]) {
                            chosen = THEME_VALUES[s];
                            break;
                        }
                    }
                    WidgetTheme.setTheme(MainActivity.this, widgetId, chosen);
                    markSwatches(chosen, swatches);
                    requestWidgetUpdate(providerClass, widgetId);
                }
            };
            for (int s = 0; s < swatches.length; s++) {
                swatches[s].setOnClickListener(listener);
            }

            containerActive.addView(card);
        }
        return ids.length;
    }

    private void markSwatches(String activeTheme, View[] swatches) {
        for (int s = 0; s < swatches.length; s++) {
            swatches[s].setBackgroundResource(THEME_VALUES[s].equals(activeTheme)
                    ? R.drawable.app_swatch_selected
                    : R.drawable.app_swatch_normal);
        }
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

    // ------------------------------------------------------------ help

    private void showHowToUseDialog() {
        final Dialog dialog = new Dialog(this);
        dialog.requestWindowFeature(Window.FEATURE_NO_TITLE);
        dialog.setContentView(R.layout.dialog_how_to_use);

        Window window = dialog.getWindow();
        if (window != null) {
            window.setBackgroundDrawable(new ColorDrawable(Color.TRANSPARENT));
            window.setGravity(Gravity.BOTTOM);
        }

        dialog.findViewById(R.id.btn_close_help).setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                dialog.dismiss();
            }
        });
        dialog.show();
        if (window != null) {
            window.setLayout(ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT);
        }
    }

    private int dp(int value) {
        return Math.round(value * getResources().getDisplayMetrics().density);
    }
}
