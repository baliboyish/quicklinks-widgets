package com.example.quicklinks;

import android.app.PendingIntent;
import android.appwidget.AppWidgetManager;
import android.appwidget.AppWidgetProvider;
import android.content.Context;
import android.content.Intent;
import android.widget.RemoteViews;

public class QuickLinksWidget extends AppWidgetProvider {

    // Layout this provider renders. Subclasses (the 4x1 strip) override
    // this to supply their own layout; button IDs must match.
    protected int getLayoutRes() {
        return R.layout.widget_layout;
    }

    // Dark-theme counterpart of getLayoutRes(). Subclasses with their
    // own Cream layout override this too (the strip does).
    protected int getDarkLayoutRes() {
        return R.layout.widget_layout_dark;
    }

    // v1.10.0 theme counterparts, same override pattern as Dark.
    protected int getCupertinoLayoutRes() {
        return R.layout.widget_layout_cupertino;
    }

    protected int getFiestaLayoutRes() {
        return R.layout.widget_layout_fiesta;
    }

    protected int getArcadeLayoutRes() {
        return R.layout.widget_layout_arcade;
    }

    // v1.11.0: Nothing OS retro-tech reskin (from the Gemini style pack).
    protected int getNothingLayoutRes() {
        return R.layout.widget_layout_nothing;
    }

    // v1.12.0: Frosted Glassmorphism reskin (the other Gemini pack).
    protected int getFrostedLayoutRes() {
        return R.layout.widget_layout_frosted;
    }

    // v1.17.0: Neon theme (matte dark panel, per-brand neon glow).
    protected int getNeonLayoutRes() {
        return R.layout.widget_layout_neon;
    }

    // Theme-aware layout hook (scaffolding v1.8.0, Dark live v1.9.0,
    // cupertino/fiesta/arcade added v1.10.0): the per-widget theme
    // stored via WidgetTheme is read at render time; a recognised
    // theme picks its layout variant, every other value (including
    // unset) resolves to the Cream Mock layout.
    protected int getLayoutRes(String theme) {
        if (WidgetTheme.THEME_DARK.equals(theme)) {
            return getDarkLayoutRes();
        }
        if (WidgetTheme.THEME_CUPERTINO.equals(theme)) {
            return getCupertinoLayoutRes();
        }
        if (WidgetTheme.THEME_FIESTA.equals(theme)) {
            return getFiestaLayoutRes();
        }
        if (WidgetTheme.THEME_ARCADE.equals(theme)) {
            return getArcadeLayoutRes();
        }
        if (WidgetTheme.THEME_NOTHING.equals(theme)) {
            return getNothingLayoutRes();
        }
        if (WidgetTheme.THEME_FROSTED.equals(theme)) {
            return getFrostedLayoutRes();
        }
        if (WidgetTheme.THEME_NEON.equals(theme)) {
            return getNeonLayoutRes();
        }
        return getLayoutRes();
    }

    @Override
    public void onUpdate(Context context, AppWidgetManager mgr, int[] ids) {
        for (int id : ids) {
            String theme = WidgetTheme.getTheme(context, id);
            RemoteViews v = new RemoteViews(context.getPackageName(), getLayoutRes(theme));
            setLink(context, v, R.id.btn_chatgpt,  "chatgpt");
            setLink(context, v, R.id.btn_claude,   "claude");
            setLink(context, v, R.id.btn_muse,     "muse");
            setLink(context, v, R.id.btn_deepseek, "deepseek");
            setLink(context, v, R.id.btn_gemini,   "gemini");
            mgr.updateAppWidget(id, v);
        }
    }

    private void setLink(Context ctx, RemoteViews v, int viewId, String target) {
        // Each pill now opens LaunchActivity, which decides at tap time:
        // native app if installed, website as fallback.
        Intent i = new Intent(ctx, LaunchActivity.class);
        i.putExtra("target", target);
        i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
        PendingIntent pi = PendingIntent.getActivity(
                ctx, viewId, i,
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
        v.setOnClickPendingIntent(viewId, pi);
    }
}
