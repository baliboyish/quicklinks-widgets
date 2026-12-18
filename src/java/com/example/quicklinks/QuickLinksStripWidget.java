package com.example.quicklinks;

// The 4x1 strip edition of the AI Assistant widget. All behavior (tap
// wiring for the five buttons) is inherited from QuickLinksWidget; the
// strip layout reuses the same button IDs, so only the layout differs.
public class QuickLinksStripWidget extends QuickLinksWidget {

    @Override
    protected int getLayoutRes() {
        return R.layout.widget_layout_strip;
    }

    @Override
    protected int getDarkLayoutRes() {
        return R.layout.widget_layout_strip_dark;
    }

    @Override
    protected int getCupertinoLayoutRes() {
        return R.layout.widget_layout_strip_cupertino;
    }

    @Override
    protected int getFiestaLayoutRes() {
        return R.layout.widget_layout_strip_fiesta;
    }

    @Override
    protected int getArcadeLayoutRes() {
        return R.layout.widget_layout_strip_arcade;
    }

    @Override
    protected int getNothingLayoutRes() {
        return R.layout.widget_layout_strip_nothing;
    }

    @Override
    protected int getFrostedLayoutRes() {
        return R.layout.widget_layout_strip_frosted;
    }

    @Override
    protected int getNeonLayoutRes() {
        return R.layout.widget_layout_strip_neon;
    }
}
