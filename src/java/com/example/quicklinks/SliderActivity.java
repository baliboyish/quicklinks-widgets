package com.example.quicklinks;

import android.app.Activity;
import android.appwidget.AppWidgetManager;
import android.content.Intent;
import android.content.res.ColorStateList;
import android.media.AudioManager;
import android.os.Bundle;
import android.view.Gravity;
import android.view.View;
import android.view.WindowManager;
import android.widget.SeekBar;
import android.widget.TextView;

/**
 * Floating panel with a REAL draggable SeekBar, opened by tapping a level
 * bar in the Beauty Calendar widget. Widgets themselves can never receive
 * drag gestures (the launcher only forwards taps), so the drag happens
 * here, in a small translucent activity styled to match the widget.
 */
public class SliderActivity extends Activity {

    public static final String EXTRA_STREAM = "stream";
    public static final String EXTRA_WIDGET_ID = "widget_id";

    private AudioManager audio;
    private int stream;
    private TextView valueLabel;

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

        // Follow the Beauty Calendar instance that opened this panel
        // (C1, v1.9.1): a Dark-themed widget gets the dark palette; a
        // Cream or unknown instance keeps the original Cream rendering.
        // Since v1.10.0 the Arcade theme (a dark theme) also gets the
        // dark palette, while Cupertino/Fiesta (light themes) keep
        // the Cream rendering — per-theme slider palettes are out of
        // scope for v1.10.0.
        int widgetId = getIntent().getIntExtra(EXTRA_WIDGET_ID,
                AppWidgetManager.INVALID_APPWIDGET_ID);
        String theme = widgetId != AppWidgetManager.INVALID_APPWIDGET_ID
                ? WidgetTheme.getTheme(this, widgetId) : null;
        boolean nothing = WidgetTheme.THEME_NOTHING.equals(theme);
        boolean frosted = WidgetTheme.THEME_FROSTED.equals(theme);
        boolean dark = WidgetTheme.THEME_DARK.equals(theme)
                || WidgetTheme.THEME_ARCADE.equals(theme)
                || nothing
                || frosted;
        if (dark) {
            findViewById(R.id.slider_card).setBackgroundResource(R.drawable.panel_bg_dark);
            title.setTextColor(0xFFF3EEE3);
            valueLabel.setTextColor(0xFFA79E8F);
        }
        if (nothing) {
            // Nothing OS (v1.11.0): Nothing ink greys.
            title.setTextColor(0xFFF2F2F2);
            valueLabel.setTextColor(0xFF9B9DA3);
            // v1.14.0: the panel itself goes fully transparent — the
            // activity window is translucent, so the slider floats
            // over the home screen just like the widget.
            findViewById(R.id.slider_card).setBackgroundResource(R.drawable.panel_bg_nothing);
        }

        SeekBar bar = findViewById(R.id.slider_bar);
        int tint = music ? 0xFF35C25C : 0xFFF0764F;
        if (nothing) {
            tint = 0xFFE52421;
        }
        if (dark) {
            // The dark pb_* layer-lists already carry the right track
            // and fill colours; only the thumb still takes the tint.
            bar.setProgressDrawable(getDrawable(nothing
                    ? (music ? R.drawable.pb_media_nothing : R.drawable.pb_ring_nothing)
                    : frosted
                    ? (music ? R.drawable.pb_media_frosted : R.drawable.pb_ring_frosted)
                    : (music ? R.drawable.pb_media_dark : R.drawable.pb_ring_dark)));
        } else {
            bar.setProgressTintList(ColorStateList.valueOf(tint));
        }
        bar.setThumbTintList(ColorStateList.valueOf(tint));

        final int max = audio.getStreamMaxVolume(stream);
        bar.setProgress(max <= 0 ? 0
                : Math.round(audio.getStreamVolume(stream) * 100f / max));
        showValue(bar.getProgress());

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
                showValue(progress);
            }

            @Override
            public void onStartTrackingTouch(SeekBar seekBar) {}

            @Override
            public void onStopTrackingTouch(SeekBar seekBar) {}
        });
    }

    private void showValue(int percent) {
        valueLabel.setText(percent + "%");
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
