package com.example.quicklinks;

import android.app.Activity;
import android.content.ActivityNotFoundException;
import android.content.Intent;
import android.net.Uri;
import android.os.Bundle;

public class LaunchActivity extends Activity {

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        String target = getIntent().getStringExtra("target");
        String pkg = null;
        String pkg2 = null;
        String url = null;

        if ("chatgpt".equals(target)) {
            pkg = "com.openai.chatgpt";
            url = "https://chatgpt.com";
        } else if ("claude".equals(target)) {
            pkg = "com.anthropic.claude";
            url = "https://claude.ai";
        } else if ("deepseek".equals(target)) {
            pkg = "com.deepseek.chat";
            url = "https://chat.deepseek.com";
        } else if ("muse".equals(target)) {
            pkg = "com.facebook.aura";
            url = "https://muse.ai";
        } else if ("gemini".equals(target)) {
            pkg = "com.google.android.apps.bard";
            url = "https://gemini.google.com";
        } else if ("tailscale".equals(target)) {
            pkg = "com.tailscale.ipn";
            url = "https://play.google.com/store/apps/details?id=com.tailscale.ipn";
        } else if ("termux".equals(target)) {
            pkg = "com.termux";
            url = "https://play.google.com/store/apps/details?id=com.termux";
        } else if ("poweramp".equals(target)) {
            // Official Poweramp first; the Proxima build second, so the
            // card works whichever edition is on the phone.
            pkg = "com.maxmpz.audioplayer";
            pkg2 = "com.poweramp.v3.proxima";
            url = "https://play.google.com/store/apps/details?id=com.maxmpz.audioplayer";
        } else if ("outlook".equals(target)) {
            pkg = "com.microsoft.office.outlook";
            url = "https://outlook.live.com/mail/";
        } else if ("gmail".equals(target)) {
            pkg = "com.google.android.gm";
            url = "https://mail.google.com/mail/";
        }

        try {
            Intent launch = tryLaunch(pkg);
            if (launch == null) launch = tryLaunch(pkg2);
            if (launch != null) {
                launch.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
                startActivity(launch);
            } else {
                openWeb(url);
            }
        } catch (ActivityNotFoundException e) {
            openWeb(url);
        } finally {
            finish();
        }
    }

    private Intent tryLaunch(String pkg) {
        if (pkg == null) return null;
        try {
            return getPackageManager().getLaunchIntentForPackage(pkg);
        } catch (Exception e) {
            return null;
        }
    }

    private void openWeb(String url) {
        if (url == null) return;
        try {
            Intent web = new Intent(Intent.ACTION_VIEW, Uri.parse(url));
            web.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            startActivity(web);
        } catch (ActivityNotFoundException e) {
            // No browser available either; nothing more we can do.
        }
    }
}
