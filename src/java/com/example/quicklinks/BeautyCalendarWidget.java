package com.example.quicklinks;

import android.app.PendingIntent;
import android.appwidget.AppWidgetManager;
import android.appwidget.AppWidgetProvider;
import android.bluetooth.BluetoothAdapter;
import android.content.ComponentName;
import android.content.ContentUris;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.PackageManager;
import android.database.Cursor;
import android.hardware.camera2.CameraCharacteristics;
import android.hardware.camera2.CameraManager;
import android.media.AudioManager;
import android.net.Uri;
import android.net.wifi.WifiManager;
import android.os.Build;
import android.os.Handler;
import android.os.Looper;
import android.provider.CalendarContract;
import android.provider.Settings;
import android.widget.RemoteViews;

import java.text.SimpleDateFormat;
import java.util.Calendar;
import java.util.HashSet;
import java.util.Locale;
import java.util.Set;

/**
 * Beauty Calendar widget: a real computed month calendar (Mon-first) with
 * event dots, plus a Quick Controls panel.
 *
 * Why the toggles can work here: this app targets API 28. Android blocks
 * WifiManager.setWifiEnabled for apps targeting 29+ and
 * BluetoothAdapter.enable() for 33+, which is why Play Store widget apps
 * (KWGT included) had to drop those toggles. Targeting 28 keeps them legal.
 */
public class BeautyCalendarWidget extends AppWidgetProvider {

    public static final String ACTION_PREV = "com.example.quicklinks.CAL_PREV";
    public static final String ACTION_NEXT = "com.example.quicklinks.CAL_NEXT";
    public static final String ACTION_TOGGLE_WIFI = "com.example.quicklinks.TOGGLE_WIFI";
    public static final String ACTION_TOGGLE_BT = "com.example.quicklinks.TOGGLE_BT";
    public static final String ACTION_TOGGLE_TORCH = "com.example.quicklinks.TOGGLE_TORCH";
    public static final String ACTION_REFRESH = "com.example.quicklinks.CAL_REFRESH";
    public static final String ACTION_RESET = "com.example.quicklinks.CAL_RESET";

    private static final String PREFS = "beauty_cal";
    private static final String KEY_OFFSET = "month_offset";
    private static final String KEY_TORCH = "torch_on";

    @Override
    public void onUpdate(Context context, AppWidgetManager manager, int[] ids) {
        ensureTorchCallback(context);
        for (int id : ids) {
            manager.updateAppWidget(id, buildViews(context, id));
        }
    }

    @Override
    public void onReceive(Context context, Intent intent) {
        ensureTorchCallback(context);
        String action = intent.getAction();
        if (ACTION_PREV.equals(action) || ACTION_NEXT.equals(action)) {
            SharedPreferences prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE);
            int id = intent.getIntExtra(AppWidgetManager.EXTRA_APPWIDGET_ID,
                    AppWidgetManager.INVALID_APPWIDGET_ID);
            int delta = ACTION_PREV.equals(action) ? -1 : 1;
            if (id != AppWidgetManager.INVALID_APPWIDGET_ID) {
                // Per-instance month offset (v1.9.1): each calendar
                // instance browses months independently; the tapped
                // instance's own key moves.
                prefs.edit().putInt(offsetKey(id), getOffset(prefs, id) + delta).apply();
            } else {
                int offset = prefs.getInt(KEY_OFFSET, 0) + delta;
                prefs.edit().putInt(KEY_OFFSET, offset).apply();
            }
            refreshAll(context);
        } else if (ACTION_RESET.equals(action)) {
            // "This month" (v1.9.1): back to the current month for the
            // tapped instance only.
            int id = intent.getIntExtra(AppWidgetManager.EXTRA_APPWIDGET_ID,
                    AppWidgetManager.INVALID_APPWIDGET_ID);
            if (id != AppWidgetManager.INVALID_APPWIDGET_ID) {
                context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
                        .edit().putInt(offsetKey(id), 0).apply();
            }
            refreshAll(context);
        } else if (ACTION_TOGGLE_WIFI.equals(action)) {
            // Safety net (v1.8.0): if the legacy toggle is blocked, open
            // the system connectivity panel instead of failing silently.
            if (!toggleWifi(context)) {
                openWifiPanel(context);
            }
            refreshAll(context);
            scheduleSettleRefresh(context);
        } else if (ACTION_TOGGLE_BT.equals(action)) {
            if (!toggleBluetooth(context)) {
                openBluetoothSettings(context);
            }
            refreshAll(context);
            scheduleSettleRefresh(context);
        } else if (ACTION_TOGGLE_TORCH.equals(action)) {
            toggleTorch(context);
            refreshAll(context);
            scheduleSettleRefresh(context);
        } else if (ACTION_REFRESH.equals(action)
                || WifiManager.WIFI_STATE_CHANGED_ACTION.equals(action)
                || BluetoothAdapter.ACTION_STATE_CHANGED.equals(action)
                || Intent.ACTION_DATE_CHANGED.equals(action)
                || Intent.ACTION_TIME_CHANGED.equals(action)
                || Intent.ACTION_TIMEZONE_CHANGED.equals(action)) {
            refreshAll(context);
        } else {
            super.onReceive(context, intent);
        }
    }

    private void refreshAll(Context context) {
        AppWidgetManager manager = AppWidgetManager.getInstance(context);
        int[] ids = manager.getAppWidgetIds(new ComponentName(context, BeautyCalendarWidget.class));
        for (int id : ids) {
            manager.updateAppWidget(id, buildViews(context, id));
        }
    }

    // ------------------------------------------------- v1.9.1 helpers

    private static String offsetKey(int appWidgetId) {
        return KEY_OFFSET + ":" + appWidgetId;
    }

    // Per-instance month offset with migration fallback: an instance
    // that has never stored its own key inherits the legacy global
    // offset, so existing widgets keep showing the month they showed.
    private int getOffset(SharedPreferences prefs, int appWidgetId) {
        if (prefs.contains(offsetKey(appWidgetId))) {
            return prefs.getInt(offsetKey(appWidgetId), 0);
        }
        return prefs.getInt(KEY_OFFSET, 0);
    }

    private static final Handler SETTLE_HANDLER = new Handler(Looper.getMainLooper());

    // The legacy toggles return as soon as the radio STARTS changing,
    // and the state-change broadcasts that would correct the tile are
    // not exempt from the Android 8+ implicit-broadcast restrictions —
    // so re-render twice shortly after a toggle and let the tile
    // settle on the radio's real state (F1, v1.9.1).
    private void scheduleSettleRefresh(final Context context) {
        final Context app = context.getApplicationContext();
        Runnable settle = new Runnable() {
            @Override
            public void run() {
                refreshAll(app);
            }
        };
        SETTLE_HANDLER.postDelayed(settle, 700);
        SETTLE_HANDLER.postDelayed(settle, 1800);
    }

    private static boolean torchCallbackRegistered = false;
    private static String rearCameraId = null;

    // Keep KEY_TORCH honest (F2, v1.9.1): if the torch is changed
    // outside the widget (e.g. the phone's Quick Settings), the tile
    // used to keep showing the stale prefs state. A CameraManager
    // torch callback mirrors the rear camera's real torch state into
    // prefs and re-renders. Registered once per process, guarded.
    private void ensureTorchCallback(Context context) {
        if (torchCallbackRegistered) {
            return;
        }
        try {
            final Context app = context.getApplicationContext();
            CameraManager cm = (CameraManager) app.getSystemService(Context.CAMERA_SERVICE);
            if (cm == null) {
                return;
            }
            String rear = null;
            for (String id : cm.getCameraIdList()) {
                CameraCharacteristics cc = cm.getCameraCharacteristics(id);
                Integer facing = cc.get(CameraCharacteristics.LENS_FACING);
                Boolean flash = cc.get(CameraCharacteristics.FLASH_INFO_AVAILABLE);
                if (facing != null && facing == CameraCharacteristics.LENS_FACING_BACK
                        && flash != null && flash) {
                    rear = id;
                    break;
                }
            }
            if (rear == null) {
                return;
            }
            rearCameraId = rear;
            cm.registerTorchCallback(new CameraManager.TorchCallback() {
                @Override
                public void onTorchModeChanged(String cameraId, boolean enabled) {
                    if (rearCameraId != null && rearCameraId.equals(cameraId)) {
                        app.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
                                .edit().putBoolean(KEY_TORCH, enabled).apply();
                        refreshAll(app);
                    }
                }

                @Override
                public void onTorchModeUnavailable(String cameraId) {}
            }, new Handler(Looper.getMainLooper()));
            torchCallbackRegistered = true;
        } catch (Exception ignored) {
            // No usable camera/torch on this device: the prefs flag
            // remains the only state source, exactly as before.
        }
    }

    // ------------------------------------------------------------------ UI

    private RemoteViews buildViews(Context context, int appWidgetId) {
        // Per-widget theme (scaffolding v1.8.0, Dark live v1.9.0): the
        // stored theme picks the layout variant and the Java-painted
        // colours below. Anything but "dark" renders Cream Mock,
        // byte-for-byte the v1.6–v1.8 behaviour.
        String theme = WidgetTheme.getTheme(context, appWidgetId);
        boolean dark = WidgetTheme.THEME_DARK.equals(theme);
        int layoutRes = dark ? R.layout.widget_calendar_dark : R.layout.widget_calendar;
        int inkColor = dark ? 0xFFF3EEE3 : 0xFF2B2620;
        int sundayColor = dark ? 0xFFEE6C4A : 0xFFE05237;
        RemoteViews views = new RemoteViews(context.getPackageName(), layoutRes);
        SharedPreferences prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE);
        int offset = getOffset(prefs, appWidgetId);

        Calendar shown = Calendar.getInstance();
        shown.add(Calendar.MONTH, offset);
        int year = shown.get(Calendar.YEAR);
        int month = shown.get(Calendar.MONTH);

        views.setTextViewText(R.id.txt_month,
                new SimpleDateFormat("MMMM yyyy", Locale.ENGLISH).format(shown.getTime()));
        views.setTextColor(R.id.txt_month, inkColor);

        Calendar first = (Calendar) shown.clone();
        first.set(Calendar.DAY_OF_MONTH, 1);
        int firstIdx = (first.get(Calendar.DAY_OF_WEEK) + 5) % 7; // Mon-first column of the 1st
        int daysInMonth = first.getActualMaximum(Calendar.DAY_OF_MONTH);

        Calendar now = Calendar.getInstance();
        boolean showingNow = offset == 0;
        int today = now.get(Calendar.DAY_OF_MONTH);

        Set<Integer> eventDays = eventDays(context, year, month);

        for (int i = 0; i < 42; i++) {
            int dayId = resId(context, "day_" + i);
            int dotId = resId(context, "dot_" + i);
            int dayNum = i - firstIdx + 1;
            if (dayNum < 1 || dayNum > daysInMonth) {
                views.setTextViewText(dayId, "");
                views.setViewVisibility(dotId, android.view.View.GONE);
                views.setInt(dayId, "setBackgroundResource", 0);
                continue;
            }
            views.setTextViewText(dayId, String.valueOf(dayNum));
            boolean isToday = showingNow && dayNum == today;
            boolean isSunday = (i % 7) == 6;
            if (isToday) {
                views.setInt(dayId, "setBackgroundResource", R.drawable.today_pill);
                views.setTextColor(dayId, 0xFFFFFFFF);
            } else {
                views.setInt(dayId, "setBackgroundResource", 0);
                views.setTextColor(dayId, isSunday ? sundayColor : inkColor);
            }
            views.setViewVisibility(dotId,
                    eventDays.contains(dayNum) ? android.view.View.VISIBLE : android.view.View.GONE);
        }

        // Month title: opens the calendar app, or asks for the calendar
        // permission first (needed for the event dots).
        boolean hasCalPerm = context.checkSelfPermission("android.permission.READ_CALENDAR")
                == PackageManager.PERMISSION_GRANTED;

        // Event-days summary (v1.8.0): how many distinct days in the
        // displayed month carry at least one event — the same
        // Instances-based set that drives the dots, so recurring events
        // count. Only shown with the calendar permission; without it the
        // set is empty and a "No events" line would be a lie.
        if (hasCalPerm) {
            int n = eventDays.size();
            views.setTextViewText(R.id.txt_event_summary,
                    n == 0 ? "No events"
                            : (n == 1 ? "1 event day" : n + " event days"));
            views.setViewVisibility(R.id.txt_event_summary, android.view.View.VISIBLE);
        } else {
            views.setViewVisibility(R.id.txt_event_summary, android.view.View.GONE);
        }
        if (hasCalPerm) {
            Intent open = new Intent(Intent.ACTION_VIEW);
            open.setData(Uri.parse("content://com.android.calendar/time/"
                    + shown.getTimeInMillis()));
            open.setFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            views.setOnClickPendingIntent(R.id.txt_month, PendingIntent.getActivity(
                    context, 40, open, flags()));
        } else {
            Intent ask = new Intent(context, CalPermActivity.class);
            ask.setFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            views.setOnClickPendingIntent(R.id.txt_month, PendingIntent.getActivity(
                    context, 41, ask, flags()));
        }

        // Quick Controls state
        boolean wifiOn = false;
        WifiManager wm = (WifiManager) context.getApplicationContext()
                .getSystemService(Context.WIFI_SERVICE);
        if (wm != null) {
            try { wifiOn = wm.isWifiEnabled(); } catch (Exception ignored) {}
        }
        int tileOffRes = dark ? R.drawable.tile_off_dark : R.drawable.tile_off;
        views.setInt(R.id.tile_wifi, "setBackgroundResource",
                wifiOn ? R.drawable.tile_wifi_on : tileOffRes);
        views.setImageViewResource(R.id.img_wifi,
                wifiOn ? R.drawable.icon_wifi
                        : (dark ? R.drawable.icon_wifi_off_dark
                                : R.drawable.icon_wifi_off));

        boolean btOn = false;
        BluetoothAdapter adapter = BluetoothAdapter.getDefaultAdapter();
        if (adapter != null) {
            try { btOn = adapter.isEnabled(); } catch (Exception ignored) {}
        }
        views.setInt(R.id.tile_bt, "setBackgroundResource",
                btOn ? R.drawable.tile_bt_on : tileOffRes);
        views.setImageViewResource(R.id.img_bt,
                btOn ? R.drawable.icon_bluetooth
                        : (dark ? R.drawable.icon_bluetooth_off_dark
                                : R.drawable.icon_bluetooth_off));

        boolean torchOn = prefs.getBoolean(KEY_TORCH, false);
        views.setInt(R.id.tile_torch, "setBackgroundResource",
                torchOn ? R.drawable.tile_torch_on : tileOffRes);
        views.setImageViewResource(R.id.img_torch,
                torchOn ? R.drawable.icon_torch
                        : (dark ? R.drawable.icon_torch_off_dark
                                : R.drawable.icon_torch_off));

        AudioManager am = (AudioManager) context.getSystemService(Context.AUDIO_SERVICE);
        if (am != null) {
            views.setProgressBar(R.id.bar_volume, 100,
                    percent(am, AudioManager.STREAM_MUSIC), false);
            views.setProgressBar(R.id.bar_ring, 100,
                    percent(am, AudioManager.STREAM_RING), false);
            // Mute glyphs (C3, v1.9.1): at level 0 the row shows the
            // crossed-out icon that shipped unused since v1.0.
            views.setImageViewResource(R.id.img_volume,
                    am.getStreamVolume(AudioManager.STREAM_MUSIC) == 0
                            ? (dark ? R.drawable.icon_volume_off_dark
                                    : R.drawable.icon_volume_off)
                            : (dark ? R.drawable.icon_volume_dark
                                    : R.drawable.icon_volume));
            views.setImageViewResource(R.id.img_ring,
                    am.getStreamVolume(AudioManager.STREAM_RING) == 0
                            ? (dark ? R.drawable.icon_bell_off_dark
                                    : R.drawable.icon_bell_off)
                            : (dark ? R.drawable.icon_bell_dark
                                    : R.drawable.icon_bell));
        }

        // Click wiring. Prev/next/reset carry the instance id: each
        // calendar instance has its own month offset (v1.9.1).
        views.setOnClickPendingIntent(R.id.btn_prev,
                broadcastForInstance(context, ACTION_PREV, 1, appWidgetId));
        views.setOnClickPendingIntent(R.id.btn_next,
                broadcastForInstance(context, ACTION_NEXT, 2, appWidgetId));
        views.setOnClickPendingIntent(R.id.btn_reset,
                broadcastForInstance(context, ACTION_RESET, 8, appWidgetId));
        views.setOnClickPendingIntent(R.id.tile_wifi, broadcast(context, ACTION_TOGGLE_WIFI, 3));
        views.setOnClickPendingIntent(R.id.tile_bt, broadcast(context, ACTION_TOGGLE_BT, 4));
        views.setOnClickPendingIntent(R.id.tile_torch, broadcast(context, ACTION_TOGGLE_TORCH, 5));
        views.setOnClickPendingIntent(R.id.row_volume,
                sliderIntent(context, AudioManager.STREAM_MUSIC, 6, appWidgetId));
        views.setOnClickPendingIntent(R.id.row_ring,
                sliderIntent(context, AudioManager.STREAM_RING, 7, appWidgetId));
        return views;
    }

    private int percent(AudioManager am, int stream) {
        int max = am.getStreamMaxVolume(stream);
        if (max <= 0) return 0;
        return Math.round(am.getStreamVolume(stream) * 100f / max);
    }

    private int resId(Context context, String name) {
        return context.getResources().getIdentifier(name, "id", context.getPackageName());
    }

    private int flags() {
        return PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE;
    }

    private PendingIntent broadcast(Context context, String action, int code) {
        Intent intent = new Intent(context, BeautyCalendarWidget.class);
        intent.setAction(action);
        return PendingIntent.getBroadcast(context, code, intent, flags());
    }

    // Instance-carrying broadcast: the intent extra holds the id, and
    // the request code must carry it too — PendingIntent identity
    // ignores extras, so a shared code would make every instance
    // overwrite the same PendingIntent.
    private PendingIntent broadcastForInstance(Context context, String action,
                                               int code, int appWidgetId) {
        Intent intent = new Intent(context, BeautyCalendarWidget.class);
        intent.setAction(action);
        intent.putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, appWidgetId);
        return PendingIntent.getBroadcast(context, code + appWidgetId * 16, intent, flags());
    }

    private PendingIntent sliderIntent(Context context, int stream, int code, int appWidgetId) {
        Intent intent = new Intent(context, SliderActivity.class);
        intent.putExtra(SliderActivity.EXTRA_STREAM, stream);
        // The slider follows this instance's theme (C1, v1.9.1).
        intent.putExtra(SliderActivity.EXTRA_WIDGET_ID, appWidgetId);
        intent.setFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
        return PendingIntent.getActivity(context, code + appWidgetId * 16, intent, flags());
    }

    // -------------------------------------------------------------- events

    private Set<Integer> eventDays(Context context, int year, int month) {
        Set<Integer> days = new HashSet<>();
        if (context.checkSelfPermission("android.permission.READ_CALENDAR")
                != PackageManager.PERMISSION_GRANTED) {
            return days;
        }
        Calendar start = Calendar.getInstance();
        start.set(year, month, 1, 0, 0, 0);
        Calendar end = (Calendar) start.clone();
        end.add(Calendar.MONTH, 1);
        Cursor cursor = null;
        try {
            // Instances.query(ContentResolver,long,long) is not in the
            // API 28 stub jar, so build the range URI the documented way.
            Uri.Builder builder = CalendarContract.Instances.CONTENT_URI.buildUpon();
            ContentUris.appendId(builder, start.getTimeInMillis());
            ContentUris.appendId(builder, end.getTimeInMillis());
            cursor = context.getContentResolver().query(builder.build(),
                    new String[]{CalendarContract.Instances.BEGIN,
                            CalendarContract.Instances.END},
                    null, null, null);
            if (cursor != null) {
                int beginCol = cursor.getColumnIndex(CalendarContract.Instances.BEGIN);
                int endCol = cursor.getColumnIndex(CalendarContract.Instances.END);
                Calendar walk = Calendar.getInstance();
                while (cursor.moveToNext()) {
                    long b = cursor.getLong(beginCol);
                    long e = Math.max(b, cursor.getLong(endCol) - 1);
                    walk.setTimeInMillis(b);
                    while (walk.getTimeInMillis() <= e) {
                        if (walk.get(Calendar.YEAR) == year
                                && walk.get(Calendar.MONTH) == month) {
                            days.add(walk.get(Calendar.DAY_OF_MONTH));
                        }
                        walk.add(Calendar.DAY_OF_MONTH, 1);
                    }
                }
            }
        } catch (Exception ignored) {
            // Calendar provider unavailable or permission raced away: no dots.
        } finally {
            if (cursor != null) cursor.close();
        }
        return days;
    }

    // ------------------------------------------------------------- toggles

    // Returns false when the legacy call is unavailable, throws, or
    // reports failure — the caller then falls back to a system panel
    // (v1.8.0) instead of the tap silently doing nothing.
    private boolean toggleWifi(Context context) {
        try {
            WifiManager wm = (WifiManager) context.getApplicationContext()
                    .getSystemService(Context.WIFI_SERVICE);
            if (wm == null) {
                return false;
            }
            // Legal because the app targets API 28 (blocked at 29+).
            return wm.setWifiEnabled(!wm.isWifiEnabled());
        } catch (Exception e) {
            return false;
        }
    }

    private boolean toggleBluetooth(Context context) {
        try {
            BluetoothAdapter adapter = BluetoothAdapter.getDefaultAdapter();
            if (adapter == null) {
                return false;
            }
            // Legal because the app targets API 28 (blocked at 33+).
            if (adapter.isEnabled()) {
                return adapter.disable();
            } else {
                return adapter.enable();
            }
        } catch (Exception e) {
            return false;
        }
    }

    // ------------------------------------------------- panel fallbacks

    private void openWifiPanel(Context context) {
        Intent intent;
        if (Build.VERSION.SDK_INT >= 29) {
            // Settings.Panel.ACTION_INTERNET_CONNECTIVITY. The Panel
            // class only exists on API 29+ and this app compiles against
            // the API 28 jar, so use the documented action string.
            intent = new Intent("android.settings.panel.action.INTERNET_CONNECTIVITY");
        } else {
            intent = new Intent(Settings.ACTION_WIFI_SETTINGS);
        }
        launchPanel(context, intent, 50);
    }

    private void openBluetoothSettings(Context context) {
        // There is no Bluetooth Settings.Panel action; the Bluetooth
        // settings screen is the fallback.
        launchPanel(context, new Intent(Settings.ACTION_BLUETOOTH_SETTINGS), 51);
    }

    private void launchPanel(Context context, Intent intent, int code) {
        try {
            intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            PendingIntent.getActivity(context, code, intent, flags()).send();
        } catch (Exception ignored) {
            // No panel/settings screen on this device: nothing more
            // the widget can do — the tap simply ends here.
        }
    }

    private void toggleTorch(Context context) {
        SharedPreferences prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE);
        boolean target = !prefs.getBoolean(KEY_TORCH, false);
        try {
            CameraManager cm = (CameraManager) context.getSystemService(Context.CAMERA_SERVICE);
            if (cm != null) {
                for (String id : cm.getCameraIdList()) {
                    Boolean hasFlash = cm.getCameraCharacteristics(id)
                            .get(CameraCharacteristics.FLASH_INFO_AVAILABLE);
                    if (hasFlash != null && hasFlash) {
                        cm.setTorchMode(id, target);
                        prefs.edit().putBoolean(KEY_TORCH, target).apply();
                        break;
                    }
                }
            }
        } catch (Exception ignored) {}
    }
}
