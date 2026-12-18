package com.example.quicklinks;

import android.animation.ValueAnimator;
import android.app.Activity;
import android.appwidget.AppWidgetManager;
import android.content.Intent;
import android.content.res.ColorStateList;
import android.media.AudioManager;
import android.os.Build;
import android.os.Bundle;
import android.view.Gravity;
import android.view.View;
import android.view.WindowManager;
import android.view.animation.DecelerateInterpolator;
import android.view.animation.OvershootInterpolator;
import android.widget.SeekBar;
import android.widget.TextView;

/**
 * Floating panel with a REAL draggable SeekBar, opened by tapping a level
 * bar in the Beauty Calendar widget. Widgets themselves can never receive
 * drag gestures (the launcher only forwards taps), so the drag happens
 * here, in a small translucent activity styled to match the widget.
 *
 * v1.17.0: the panel follows the active widget theme across all eight
 * themes (Neon, Frosted, Cupertino and Fiesta included), enters with a
 * 3D Y-axis flip + glow pulse, the SeekBar gets tick marks, the thumb
 * area scales up while dragging, and the % readout animates to its new
 * value.
 */
public class SliderActivity extends Activity {

    public static final String EXTRA_STREAM = "stream";
    public static final String EXTRA_WIDGET_ID = "widget_id";

    private AudioManager audio;
    private int stream;
    private TextView valueLabel;
    private int shownPercent = -1;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_slider);
        setFinishOnTouchOutside(true);

        // Shrink the window itself to a centered floating panel (92% wide,
        // height wraps the card). Previously the window filled the whole
        // screen, so there was no real "outside" to tap — the root layout
        // swallowed every touch and only Back could dismiss the panel.
        // With a genuinely smaller window, outside taps hit the window's
        // outside region and finish the activity, as intended.
        int width = (int) (getResources().getDisplayMetrics().widthPixels * 0.92);
        getWindow().setLayout(width, WindowManager.LayoutParams.WRAP_CONTENT);
        WindowManager.LayoutParams lp = getWindow().getAttributes();
        lp.gravity = Gravity.CENTER;
        lp.dimAmount = 0.35f;
        getWindow().setAttributes(lp);
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_DIM_BEHIND);

        // Belt and braces: any tap reaching the root (e.g. the padding
        // margin inside the window) also closes. The card is clickable,
        // so taps on the card itself do not fall through to this.
        View root = findViewById(R.id.slider_root);
        root.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                finish();
            }
        });

        stream = getIntent().getIntExtra(EXTRA_STREAM, AudioManager.STREAM_MUSIC);
        audio = (AudioManager) getSystemService(AUDIO_SERVICE);

        boolean music = stream == AudioManager.STREAM_MUSIC;
        TextView title = findViewById(R.id.slider_title);
        title.setText(music ? "Media Volume" : "Ring Volume");
        valueLabel = findViewById(R.id.slider_value);

        // Follow the Beauty Calendar instance that opened this panel.
        // v1.17.0: every theme gets its own panel treatment — Neon and
        // Frosted on matte/glass dark, Cupertino and Fiesta on their
        // light palettes, Arcade on deep violet, Nothing transparent.
        int widgetId = getIntent().getIntExtra(EXTRA_WIDGET_ID,
                AppWidgetManager.INVALID_APPWIDGET_ID);
        String theme = widgetId != AppWidgetManager.INVALID_APPWIDGET_ID
                ? WidgetTheme.getTheme(this, widgetId) : null;
        boolean nothing = WidgetTheme.THEME_NOTHING.equals(theme);
        boolean frosted = WidgetTheme.THEME_FROSTED.equals(theme);
        boolean neon = WidgetTheme.THEME_NEON.equals(theme);
        boolean arcade = WidgetTheme.THEME_ARCADE.equals(theme);
        boolean cupertino = WidgetTheme.THEME_CUPERTINO.equals(theme);
        boolean fiesta = WidgetTheme.THEME_FIESTA.equals(theme);
        boolean dark = WidgetTheme.THEME_DARK.equals(theme)
                || arcade || nothing || frosted || neon;

        View card = findViewById(R.id.slider_card);
        int tint = music ? 0xFF35C25C : 0xFFF0764F;
        int progressRes = 0;
        if (neon) {
            card.setBackgroundResource(R.drawable.panel_bg_neon);
            title.setTextColor(0xFFF4F4F8);
            valueLabel.setTextColor(0xFFA5B4FC);
            tint = music ? 0xFF10B981 : 0xFFF97316;
            progressRes = music ? R.drawable.pb_media_neon : R.drawable.pb_ring_neon;
        } else if (nothing) {
            // Nothing OS: ink greys, fully transparent panel — the
            // activity window is translucent, so the slider floats
            // over the home screen just like the widget.
            card.setBackgroundResource(R.drawable.panel_bg_nothing);
            title.setTextColor(0xFFF2F2F2);
            valueLabel.setTextColor(0xFF9B9DA3);
            tint = 0xFFE52421;
            progressRes = music ? R.drawable.pb_media_nothing : R.drawable.pb_ring_nothing;
        } else if (frosted) {
            card.setBackgroundResource(R.drawable.panel_bg_frosted);
            title.setTextColor(0xFFFFFFFF);
            valueLabel.setTextColor(0xCCE2E8F0);
            progressRes = music ? R.drawable.pb_media_frosted : R.drawable.pb_ring_frosted;
        } else if (arcade) {
            card.setBackgroundResource(R.drawable.panel_bg_arcade);
            title.setTextColor(0xFFE2F1FF);
            valueLabel.setTextColor(0xFFC084FC);
            tint = music ? 0xFF00FF87 : 0xFFFF9100;
            progressRes = music ? R.drawable.pb_media_arcade : R.drawable.pb_ring_arcade;
        } else if (cupertino) {
            card.setBackgroundResource(R.drawable.panel_bg_cupertino);
            title.setTextColor(0xFF1E293B);
            valueLabel.setTextColor(0xFF0055D4);
            tint = music ? 0xFF12B86A : 0xFFFF6B1A;
            progressRes = music ? R.drawable.pb_media_cupertino : R.drawable.pb_ring_cupertino;
        } else if (fiesta) {
            card.setBackgroundResource(R.drawable.panel_bg_fiesta);
            title.setTextColor(0xFF3B231E);
            valueLabel.setTextColor(0xFF8C2D19);
            tint = music ? 0xFF159A6E : 0xFFE8453C;
            progressRes = music ? R.drawable.pb_media_fiesta : R.drawable.pb_ring_fiesta;
        } else if (dark) {
            card.setBackgroundResource(R.drawable.panel_bg_dark);
            title.setTextColor(0xFFF3EEE3);
            valueLabel.setTextColor(0xFFA79E8F);
            progressRes = music ? R.drawable.pb_media_dark : R.drawable.pb_ring_dark;
        }

        SeekBar bar = findViewById(R.id.slider_bar);
        if (progressRes != 0) {
            // The themed pb_* layer-lists already carry the right
            // track and fill colours; only the thumb takes the tint.
            bar.setProgressDrawable(getDrawable(progressRes));
        } else {
            bar.setProgressTintList(ColorStateList.valueOf(tint));
        }
        bar.setThumbTintList(ColorStateList.valueOf(tint));
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
            // Notch Slider ticks every 10% (tick drawable is drawn at
            // each key-progress step by the platform).
            bar.setTickMark(getDrawable(R.drawable.slider_tick));
        }

        final int max = audio.getStreamMaxVolume(stream);
        bar.setProgress(max <= 0 ? 0
                : Math.round(audio.getStreamVolume(stream) * 100f / max));
        showValue(bar.getProgress(), false);

        bar.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            @Override
            public void onProgressChanged(SeekBar seekBar, int progress, boolean fromUser) {
                if (fromUser && max > 0) {
                    int index = Math.round(progress * max / 100f);
                    try {
                        audio.setStreamVolume(stream, index, 0);
                    } catch (Exception ignored) {
                        // e.g. ring changes while DND policy blocks them.
                    }
                }
                showValue(progress, true);
            }

            @Override
            public void onStartTrackingTouch(SeekBar seekBar) {
                // Thumb area swells while dragging (Scrub Wave).
                seekBar.animate().scaleX(1.015f).scaleY(1.45f).setDuration(160)
                        .setInterpolator(new OvershootInterpolator(1.8f)).start();
                valueLabel.animate().scaleX(1.18f).scaleY(1.18f).setDuration(160)
                        .setInterpolator(new OvershootInterpolator(1.8f)).start();
            }

            @Override
            public void onStopTrackingTouch(SeekBar seekBar) {
                seekBar.animate().scaleX(1f).scaleY(1f).setDuration(200)
                        .setInterpolator(new DecelerateInterpolator()).start();
                valueLabel.animate().scaleX(1f).scaleY(1f).setDuration(200)
                        .setInterpolator(new DecelerateInterpolator()).start();
            }
        });

        // Entrance: 3D Y-axis flip in, then a soft glow pulse.
        card.setCameraDistance(1400 * getResources().getDisplayMetrics().density);
        card.setRotationY(-72f);
        card.setAlpha(0f);
        card.animate().rotationY(0f).alpha(1f).setDuration(340)
                .setInterpolator(new OvershootInterpolator(1.05f))
                .withEndAction(new Runnable() {
                    @Override
                    public void run() {
                        final View c = findViewById(R.id.slider_card);
                        c.animate().scaleX(1.012f).scaleY(1.012f).setDuration(150)
                                .withEndAction(new Runnable() {
                                    @Override
                                    public void run() {
                                        c.animate().scaleX(1f).scaleY(1f)
                                                .setDuration(190).start();
                                    }
                                }).start();
                    }
                }).start();
    }

    // The % readout rolls to its new value instead of jumping.
    private void showValue(final int percent, boolean animate) {
        if (!animate || shownPercent < 0 || shownPercent == percent) {
            shownPercent = percent;
            valueLabel.setText(percent + "%");
            return;
        }
        final int from = shownPercent;
        shownPercent = percent;
        ValueAnimator animator = ValueAnimator.ofInt(from, percent);
        animator.setDuration(140);
        animator.setInterpolator(new DecelerateInterpolator());
        animator.addUpdateListener(new ValueAnimator.AnimatorUpdateListener() {
            @Override
            public void onAnimationUpdate(ValueAnimator animation) {
                valueLabel.setText(animation.getAnimatedValue() + "%");
            }
        });
        animator.start();
    }

    @Override
    protected void onPause() {
        super.onPause();
        // Tell the widget to redraw its level bars with the new values.
        Intent refresh = new Intent(this, BeautyCalendarWidget.class);
        refresh.setAction(BeautyCalendarWidget.ACTION_REFRESH);
        sendBroadcast(refresh);
    }
}
