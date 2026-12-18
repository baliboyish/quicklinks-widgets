package com.example.quicklinks;

import android.app.PendingIntent;
import android.appwidget.AppWidgetManager;
import android.appwidget.AppWidgetProvider;
import android.content.Context;
import android.content.Intent;
import android.widget.RemoteViews;

// The "Quick Tools" strip: a sibling of the AI Assistant strip,
// launching the user's power apps (Morphe, Termux, GitHub). Same
// tap plumbing as QuickLinksWidget — every card opens LaunchActivity,
// which resolves the native app at tap time and falls back gracefully.
public class QuickLinksToolsWidget extends AppWidgetProvider {

    // Theme-aware layout hook (scaffolding v1.8.0, Dark live v1.9.0,
    // cupertino/fiesta/arcade added v1.10.0): same pattern as
    // QuickLinksWidget — the stored per-widget theme is read at
    // render time; a recognised theme picks its layout variant,
    // every other value resolves to the Cream Mock layout.
    private int getLayoutRes(String theme) {
        if (WidgetTheme.THEME_DARK.equals(theme)) {
            return R.layout.widget_layout_tools_dark;
        }
        if (WidgetTheme.THEME_CUPERTINO.equals(theme)) {
            return R.layout.widget_layout_tools_cupertino;
        }
        if (WidgetTheme.THEME_FIESTA.equals(theme)) {
            return R.layout.widget_layout_tools_fiesta;
        }
        if (WidgetTheme.THEME_ARCADE.equals(theme)) {
            return R.layout.widget_layout_tools_arcade;
        }
        if (WidgetTheme.THEME_NOTHING.equals(theme)) {
            return R.layout.widget_layout_tools_nothing;
        }
        if (WidgetTheme.THEME_FROSTED.equals(theme)) {
            return R.layout.widget_layout_tools_frosted;
        }
        if (WidgetTheme.THEME_NEON.equals(theme)) {
            return R.layout.widget_layout_tools_neon;
        }
        return R.layout.widget_layout_tools;
    }

    @Override
    public void onUpdate(Context context, AppWidgetManager mgr, int[] ids) {
        for (int id : ids) {
            String theme = WidgetTheme.getTheme(context, id);
            RemoteViews v = new RemoteViews(context.getPackageName(),
                    getLayoutRes(theme));
            setLink(context, v, R.id.btn_morphe, "morphe");
            setLink(context, v, R.id.btn_termux,    "termux");
            setLink(context, v, R.id.btn_github,    "github");
            setLink(context, v, R.id.btn_outlook,   "outlook");
            setLink(context, v, R.id.btn_gmail,     "gmail");
            mgr.updateAppWidget(id, v);
        }
    }

    private void setLink(Context ctx, RemoteViews v, int viewId, String target) {
        Intent i = new Intent(ctx, LaunchActivity.class);
        i.putExtra("target", target);
        i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
        PendingIntent pi = PendingIntent.getActivity(
                ctx, viewId, i,
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
        v.setOnClickPendingIntent(viewId, pi);
    }
}
