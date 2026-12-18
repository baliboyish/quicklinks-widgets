package com.example.quicklinks;

import android.animation.ValueAnimator;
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
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewGroup;
import android.view.ViewTreeObserver;
import android.view.Window;
import android.view.WindowManager;
import android.view.animation.DecelerateInterpolator;
import android.view.animation.OvershootInterpolator;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

// Home page (redesigned v1.15.0, formerly the 2026-10-25 welcome page):
// compact header with a "?" help button, Gallery | Active segmented
// tabs. Gallery lists all four widgets with a live preview and an
// "+ Add" pin button; since v1.17.0 a row of the eight theme swatches
// flips every preview to the chosen theme (3D Y-axis flip + glow
// pulse, companion-app only — the home-screen widgets themselves stay
// static RemoteViews). Active lists every placed widget instance with
// the eight theme swatches; the choice is stored per appWidgetId via
// the existing WidgetTheme store and applied immediately by
// re-rendering that one widget — no need to remove and re-add it.
//
// v1.17.0 micro-interactions (native views/animators only, no new
// dependencies): sliding segmented pill with overshoot ("spring")
// easing, swatch press-scale + selection ring, preview flip on theme
// change, "+ Add" morphing to a checkmark for a moment, the Active
// counter rolling to its new value, and a help sheet that slides up
// over a fading backdrop and can be swiped down to dismiss.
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

    // Theme choices, in swatch order — index-aligned with SWATCH_IDS
    // and GALLERY_SWATCH_IDS.
    private static final String[] THEME_VALUES = {
            WidgetTheme.THEME_CREAM, WidgetTheme.THEME_DARK,
            WidgetTheme.THEME_CUPERTINO, WidgetTheme.THEME_FIESTA,
            WidgetTheme.THEME_ARCADE, WidgetTheme.THEME_NOTHING,
            WidgetTheme.THEME_FROSTED, WidgetTheme.THEME_NEON
    };
    private static final int[] SWATCH_IDS = {
            R.id.swatch_cream, R.id.swatch_dark, R.id.swatch_cupertino,
            R.id.swatch_fiesta, R.id.swatch_arcade, R.id.swatch_nothing,
            R.id.swatch_frosted, R.id.swatch_neon
    };
    private static final int[] GALLERY_SWATCH_IDS = {
            R.id.gallery_swatch_cream, R.id.gallery_swatch_dark,
            R.id.gallery_swatch_cupertino, R.id.gallery_swatch_fiesta,
            R.id.gallery_swatch_arcade, R.id.gallery_swatch_nothing,
            R.id.gallery_swatch_frosted, R.id.gallery_swatch_neon
    };

    // Gallery preview layouts per theme index:
    // {AI full, AI strip, Beauty Calendar, Quick Tools}. The calendar
    // preview inflates the real widget layout and fills in sample
    // dates (see fillCalendarPreview).
    private static final int[][] PREVIEW_LAYOUTS = {
            {R.layout.widget_layout, R.layout.widget_layout_strip,
                    R.layout.widget_calendar, R.layout.widget_layout_tools},
            {R.layout.widget_layout_dark, R.layout.widget_layout_strip_dark,
                    R.layout.widget_calendar_dark, R.layout.widget_layout_tools_dark},
            {R.layout.widget_layout_cupertino, R.layout.widget_layout_strip_cupertino,
                    R.layout.widget_calendar_cupertino, R.layout.widget_layout_tools_cupertino},
            {R.layout.widget_layout_fiesta, R.layout.widget_layout_strip_fiesta,
                    R.layout.widget_calendar_fiesta, R.layout.widget_layout_tools_fiesta},
            {R.layout.widget_layout_arcade, R.layout.widget_layout_strip_arcade,
                    R.layout.widget_calendar_arcade, R.layout.widget_layout_tools_arcade},
            {R.layout.widget_layout_nothing, R.layout.widget_layout_strip_nothing,
                    R.layout.widget_calendar_nothing, R.layout.widget_layout_tools_nothing},
            {R.layout.widget_layout_frosted, R.layout.widget_layout_strip_frosted,
                    R.layout.widget_calendar_frosted, R.layout.widget_layout_tools_frosted},
            {R.layout.widget_layout_neon, R.layout.widget_layout_strip_neon,
                    R.layout.widget_calendar_neon, R.layout.widget_layout_tools_neon}
    };
    private static final int[] PREVIEW_CONTAINER_IDS = {
            R.id.preview_ai_full, R.id.preview_ai_strip,
            R.id.preview_calendar_box, R.id.preview_tools
    };

    private static final int[] TODAY_PILLS = {
            R.drawable.today_pill, R.drawable.today_pill,
            R.drawable.today_pill_cupertino, R.drawable.today_pill_fiesta,
            R.drawable.today_pill_arcade, R.drawable.today_pill_nothing,
            R.drawable.today_pill_frosted, R.drawable.today_pill_neon
    };

    private TextView tabGallery;
    private TextView tabActive;
    private View tabPill;
    private LinearLayout containerGallery;
    private LinearLayout containerActive;
    private boolean showingGallery = true;
    private int previewThemeIndex = 0;
    private int activeCount = -1;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_main);
        int appBg = getResources().getColor(R.color.app_bg);
        getWindow().setStatusBarColor(appBg);
        getWindow().setNavigationBarColor(appBg);

        tabGallery = (TextView) findViewById(R.id.tab_gallery);
        tabActive = (TextView) findViewById(R.id.tab_active);
        tabPill = findViewById(R.id.tab_pill);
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
        // Size/place the sliding pill once the track is measured, and
        // keep it glued to the active tab across rotations.
        final View track = findViewById(R.id.segmented_track);
        track.getViewTreeObserver().addOnGlobalLayoutListener(
                new ViewTreeObserver.OnGlobalLayoutListener() {
                    @Override
                    public void onGlobalLayout() {
                        layoutPill(false);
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

        setupGallerySwatches();
        renderPreviews(0, false);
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
                morphAddButton((TextView) v);
                pinWidget(providerClass);
            }
        };
    }

    // "+ Add" morphs into a checkmark for a moment (Copy Button
    // moment), then settles back.
    private void morphAddButton(final TextView button) {
        final CharSequence original = button.getText();
        button.setText("✓ Added");
        button.animate().scaleX(1.08f).scaleY(1.08f).setDuration(140)
                .setInterpolator(new OvershootInterpolator(2f))
                .withEndAction(new Runnable() {
                    @Override
                    public void run() {
                        button.animate().scaleX(1f).scaleY(1f).setDuration(160).start();
                    }
                }).start();
        button.postDelayed(new Runnable() {
            @Override
            public void run() {
                button.setText(original);
            }
        }, 1400);
    }

    // ------------------------------------------------------------- tabs

    private void layoutPill(boolean animate) {
        View track = findViewById(R.id.segmented_track);
        int inner = track.getWidth() - track.getPaddingLeft() - track.getPaddingRight();
        if (inner <= 0) {
            return;
        }
        int pillWidth = inner / 2;
        ViewGroup.LayoutParams lp = tabPill.getLayoutParams();
        if (lp.width != pillWidth) {
            lp.width = pillWidth;
            tabPill.setLayoutParams(lp);
        }
        float target = showingGallery ? 0f : pillWidth;
        if (animate) {
            tabPill.animate().translationX(target).setDuration(320)
                    .setInterpolator(new OvershootInterpolator(1.4f)).start();
        } else {
            tabPill.setTranslationX(target);
        }
    }

    private void switchTab(boolean showGallery) {
        if (showGallery == showingGallery
                && containerGallery.getVisibility() == (showGallery ? View.VISIBLE : View.GONE)) {
            layoutPill(true);
            return;
        }
        showingGallery = showGallery;
        containerGallery.setVisibility(showGallery ? View.VISIBLE : View.GONE);
        containerActive.setVisibility(showGallery ? View.GONE : View.VISIBLE);

        int primary = getResources().getColor(R.color.text_primary);
        int secondary = getResources().getColor(R.color.text_secondary);
        tabGallery.setTextColor(showGallery ? primary : secondary);
        tabActive.setTextColor(showGallery ? secondary : primary);
        layoutPill(true);

        // The incoming list settles in with a soft rise + fade.
        View incoming = showGallery ? containerGallery : containerActive;
        incoming.setAlpha(0f);
        incoming.setTranslationY(dp(10));
        incoming.animate().alpha(1f).translationY(0f).setDuration(240)
                .setInterpolator(new DecelerateInterpolator()).start();
    }

    // --------------------------------------------------- gallery preview

    private void setupGallerySwatches() {
        final View[] swatches = new View[GALLERY_SWATCH_IDS.length];
        for (int s = 0; s < GALLERY_SWATCH_IDS.length; s++) {
            swatches[s] = findViewById(GALLERY_SWATCH_IDS[s]);
        }
        markSwatches(THEME_VALUES[previewThemeIndex], swatches, false);
        for (int s = 0; s < swatches.length; s++) {
            final int index = s;
            swatches[s].setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    if (index == previewThemeIndex) {
                        pressPulse(v);
                        return;
                    }
                    previewThemeIndex = index;
                    markSwatches(THEME_VALUES[index], swatches, true);
                    renderPreviews(index, true);
                }
            });
        }
    }

    private void renderPreviews(final int themeIndex, boolean flip) {
        for (int p = 0; p < PREVIEW_CONTAINER_IDS.length; p++) {
            final FrameLayout box = (FrameLayout) findViewById(PREVIEW_CONTAINER_IDS[p]);
            final int layoutRes = PREVIEW_LAYOUTS[themeIndex][p];
            final boolean calendar = p == 2;
            if (!flip || box.getChildCount() == 0) {
                swapPreview(box, layoutRes, calendar);
                continue;
            }
            // Flip Coin moment: rotate edge-on around the Y axis,
            // swap the layout, rotate back — with a small glow pulse
            // (scale + alpha) as it lands, strongest for Neon.
            box.setCameraDistance(dp(1400));
            box.animate().rotationY(90f).setDuration(150)
                    .setInterpolator(new DecelerateInterpolator())
                    .withEndAction(new Runnable() {
                        @Override
                        public void run() {
                            swapPreview(box, layoutRes, calendar);
                            box.setRotationY(-90f);
                            box.animate().rotationY(0f).setDuration(210)
                                    .setInterpolator(new OvershootInterpolator(1.1f))
                                    .withEndAction(new Runnable() {
                                        @Override
                                        public void run() {
                                            if (WidgetTheme.THEME_NEON.equals(
                                                    THEME_VALUES[themeIndex])) {
                                                box.animate().scaleX(1.015f).scaleY(1.015f)
                                                        .setDuration(160)
                                                        .withEndAction(new Runnable() {
                                                            @Override
                                                            public void run() {
                                                                box.animate().scaleX(1f)
                                                                        .scaleY(1f)
                                                                        .setDuration(180)
                                                                        .start();
                                                            }
                                                        }).start();
                                            }
                                        }
                                    }).start();
                        }
                    }).start();
        }
    }

    private void swapPreview(FrameLayout box, int layoutRes, boolean calendar) {
        box.removeAllViews();
        View preview = LayoutInflater.from(this).inflate(layoutRes, box, false);
        box.addView(preview, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT));
        if (calendar) {
            fillCalendarPreview(preview);
        }
    }

    // The real calendar layout ships with empty day cells (the widget
    // provider paints them); fill sample values so the Gallery
    // preview reads like the placed widget.
    private void fillCalendarPreview(View root) {
        TextView month = (TextView) root.findViewById(R.id.txt_month);
        if (month != null) {
            month.setText("December 2026");
        }
        TextView summary = (TextView) root.findViewById(R.id.txt_event_summary);
        if (summary != null) {
            summary.setText("3 event days");
            summary.setVisibility(View.VISIBLE);
        }
        // December 2026 starts on a Tuesday: Mon-first offset 1.
        for (int i = 0; i < 42; i++) {
            int dayNum = i; // i=1 -> day 1
            TextView day = (TextView) root.findViewById(
                    getResources().getIdentifier("day_" + i, "id", getPackageName()));
            View dot = root.findViewById(
                    getResources().getIdentifier("dot_" + i, "id", getPackageName()));
            if (day == null) {
                continue;
            }
            if (dayNum < 1 || dayNum > 31) {
                day.setText("");
                if (dot != null) {
                    dot.setVisibility(View.GONE);
                }
                continue;
            }
            day.setText(String.valueOf(dayNum));
            if (dayNum == 18) {
                day.setBackgroundResource(TODAY_PILLS[previewThemeIndex]);
                day.setTextColor(0xFFFFFFFF);
            }
            if (dot != null) {
                dot.setVisibility(dayNum == 5 || dayNum == 18 || dayNum == 25
                        ? View.VISIBLE : View.GONE);
            }
        }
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
        rollActiveCounter(total);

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

    // Odometer Stepper moment: the Active (N) count rolls through the
    // numbers between the old and new totals instead of jumping.
    private void rollActiveCounter(final int total) {
        if (activeCount < 0 || activeCount == total) {
            activeCount = total;
            tabActive.setText("Active (" + total + ")");
            return;
        }
        final int from = activeCount;
        activeCount = total;
        ValueAnimator animator = ValueAnimator.ofInt(from, total);
        animator.setDuration(420);
        animator.setInterpolator(new DecelerateInterpolator());
        animator.addUpdateListener(new ValueAnimator.AnimatorUpdateListener() {
            @Override
            public void onAnimationUpdate(ValueAnimator animation) {
                tabActive.setText("Active (" + animation.getAnimatedValue() + ")");
            }
        });
        animator.start();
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
            markSwatches(current, swatches, false);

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
                    markSwatches(chosen, swatches, true);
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

    // Selection ring + press-scale pulse on the newly chosen swatch
    // (Ink Switch / Detent Dial moment).
    private void markSwatches(String activeTheme, View[] swatches, boolean animate) {
        for (int s = 0; s < swatches.length; s++) {
            boolean selected = THEME_VALUES[s].equals(activeTheme);
            swatches[s].setBackgroundResource(selected
                    ? R.drawable.app_swatch_selected
                    : R.drawable.app_swatch_normal);
            if (animate && selected) {
                pressPulse(swatches[s]);
            }
        }
    }

    private void pressPulse(final View view) {
        view.animate().scaleX(0.92f).scaleY(0.92f).setDuration(90)
                .withEndAction(new Runnable() {
                    @Override
                    public void run() {
                        view.animate().scaleX(1f).scaleY(1f).setDuration(220)
                                .setInterpolator(new OvershootInterpolator(2.2f)).start();
                    }
                }).start();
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

        final Window window = dialog.getWindow();
        if (window != null) {
            window.setBackgroundDrawable(new ColorDrawable(Color.TRANSPARENT));
            window.setGravity(Gravity.BOTTOM);
            window.addFlags(WindowManager.LayoutParams.FLAG_DIM_BEHIND);
            WindowManager.LayoutParams lp = window.getAttributes();
            lp.dimAmount = 0f;
            window.setAttributes(lp);
        }

        final View root = dialog.findViewById(R.id.help_root);
        dialog.findViewById(R.id.btn_close_help).setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                dialog.dismiss();
            }
        });

        // Swipe down to dismiss; a short drag springs back.
        root.setOnTouchListener(new View.OnTouchListener() {
            private float startY;
            private boolean dragging;

            @Override
            public boolean onTouch(View v, MotionEvent event) {
                switch (event.getActionMasked()) {
                    case MotionEvent.ACTION_DOWN:
                        startY = event.getRawY();
                        dragging = true;
                        return true;
                    case MotionEvent.ACTION_MOVE:
                        if (dragging) {
                            float dy = Math.max(0f, event.getRawY() - startY);
                            root.setTranslationY(dy);
                            return true;
                        }
                        return false;
                    case MotionEvent.ACTION_UP:
                    case MotionEvent.ACTION_CANCEL:
                        dragging = false;
                        if (root.getTranslationY() > dp(110)) {
                            root.animate().translationY(root.getHeight())
                                    .setDuration(200)
                                    .setInterpolator(new DecelerateInterpolator())
                                    .withEndAction(new Runnable() {
                                        @Override
                                        public void run() {
                                            dialog.dismiss();
                                        }
                                    }).start();
                        } else {
                            root.animate().translationY(0f).setDuration(260)
                                    .setInterpolator(new OvershootInterpolator(1.6f))
                                    .start();
                        }
                        return true;
                    default:
                        return false;
                }
            }
        });

        root.setTranslationY(dp(280));
        root.setAlpha(0.6f);
        dialog.show();
        if (window != null) {
            window.setLayout(ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT);
            // Backdrop fades in while the sheet springs up.
            ValueAnimator dim = ValueAnimator.ofFloat(0f, 0.45f);
            dim.setDuration(280);
            dim.addUpdateListener(new ValueAnimator.AnimatorUpdateListener() {
                @Override
                public void onAnimationUpdate(ValueAnimator animation) {
                    WindowManager.LayoutParams lp = window.getAttributes();
                    lp.dimAmount = (Float) animation.getAnimatedValue();
                    window.setAttributes(lp);
                }
            });
            dim.start();
        }
        root.animate().translationY(0f).alpha(1f).setDuration(380)
                .setInterpolator(new OvershootInterpolator(1.15f)).start();
    }

    private int dp(int value) {
        return Math.round(value * getResources().getDisplayMetrics().density);
    }
}
