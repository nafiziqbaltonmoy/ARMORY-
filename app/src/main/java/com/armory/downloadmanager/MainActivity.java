package com.armory.downloadmanager;

import android.Manifest;
import android.app.Activity;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.util.Patterns;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.TextView;

import java.util.regex.Matcher;

public class MainActivity extends Activity {
    private static final String[] LABELS = {"Downloads", "Browser", "Live", "VPN", "Settings"};
    private static final int[] ICONS = {R.drawable.ic_download, R.drawable.ic_browser,
            R.drawable.ic_live, R.drawable.ic_vpn, R.drawable.ic_settings};
    private static final int BROWSER = 1;
    private static final int VPN = 3;

    private final Page[] pages = new Page[LABELS.length];
    private final TextView[] tabs = new TextView[LABELS.length];
    private final Handler handler = new Handler(Looper.getMainLooper());
    private FrameLayout content;
    private int current;
    private Bundle browserState;

    private final Runnable refresh = new Runnable() {
        @Override
        public void run() {
            pages[current].refresh();
            handler.postDelayed(this, 1000);
        }
    };

    @Override
    protected void onCreate(Bundle saved) {
        super.onCreate(saved);
        Accent.apply(this);
        if (saved != null) browserState = saved.getBundle("browser");
        LinearLayout root = Ui.column(this);
        root.setBackgroundColor(Ui.BG);
        content = new FrameLayout(this);
        root.addView(content, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1));
        LinearLayout nav = Ui.row(this);
        nav.setBackgroundColor(0xFF12161D);
        for (int i = 0; i < LABELS.length; i++) {
            int index = i;
            TextView tab = Ui.text(this, LABELS[i], 11, Ui.MUTED, false);
            tab.setGravity(Gravity.CENTER);
            tab.setCompoundDrawablesWithIntrinsicBounds(0, ICONS[i], 0, 0);
            tab.setPadding(0, Ui.dp(this, 10), 0, Ui.dp(this, 10));
            tab.setClickable(true);
            tab.setFocusable(true);
            tab.setOnClickListener(v -> select(index));
            tabs[i] = tab;
            nav.addView(tab, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1));
        }
        root.addView(nav);
        setContentView(root);
        select(saved == null ? 0 : saved.getInt("tab"));

        if (Build.VERSION.SDK_INT >= 33 && checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS)
                != PackageManager.PERMISSION_GRANTED) {
            requestPermissions(new String[] {Manifest.permission.POST_NOTIFICATIONS}, 1);
        }
        if (saved == null) handleShare(getIntent());
    }

    private Page page(int index) {
        if (pages[index] == null) {
            switch (index) {
                case 0: pages[index] = new DownloadsPage(this); break;
                case 1: pages[index] = new BrowserPage(this, browserState); break;
                case 2: pages[index] = new LivePage(this); break;
                case 3: pages[index] = new VpnPage(this); break;
                default: pages[index] = new SettingsPage(this); break;
            }
            content.addView(pages[index].view(), new FrameLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        }
        return pages[index];
    }

    void select(int index) {
        current = index;
        page(index);
        for (int i = 0; i < pages.length; i++) {
            if (pages[i] != null) pages[i].view().setVisibility(i == index ? View.VISIBLE : View.GONE);
            int color = i == index ? Ui.ACCENT : Ui.MUTED;
            tabs[i].setTextColor(color);
            if (tabs[i].getCompoundDrawables()[1] != null) {
                tabs[i].getCompoundDrawables()[1].mutate().setTint(color);
            }
        }
        pages[index].refresh();
    }

    void openInBrowser(String url) {
        select(BROWSER);
        ((BrowserPage) pages[BROWSER]).load(url);
    }

    private void handleShare(Intent intent) {
        if (intent == null || !Intent.ACTION_SEND.equals(intent.getAction())) return;
        String shared = intent.getStringExtra(Intent.EXTRA_TEXT);
        if (shared == null) return;
        Matcher m = Patterns.WEB_URL.matcher(shared);
        if (m.find()) AddDialog.show(this, m.group(), "", "", "", "");
    }

    @Override
    protected void onNewIntent(Intent intent) {
        super.onNewIntent(intent);
        setIntent(intent);
        handleShare(intent);
    }

    @Override
    protected void onActivityResult(int request, int result, Intent data) {
        super.onActivityResult(request, result, data);
        // The VPN page may need rebuilding if Android recreated this screen.
        if (request == VpnPage.REQUEST_PERMISSION || request == VpnPage.REQUEST_FILE) {
            ((VpnPage) page(VPN)).result(request, result, data);
            select(VPN);
        }
    }

    @Override
    protected void onSaveInstanceState(Bundle out) {
        super.onSaveInstanceState(out);
        out.putInt("tab", current);
        if (pages[BROWSER] != null) {
            browserState = new Bundle();
            ((BrowserPage) pages[BROWSER]).save(browserState);
        }
        if (browserState != null) out.putBundle("browser", browserState);
    }

    @Override
    protected void onResume() {
        super.onResume();
        handler.post(refresh);
    }

    @Override
    protected void onPause() {
        handler.removeCallbacks(refresh);
        super.onPause();
    }

    @Override
    @SuppressWarnings("deprecation")
    public void onBackPressed() {
        if (pages[current].back()) return;
        if (current != 0) select(0);
        else moveTaskToBack(true);
    }

    @Override
    protected void onDestroy() {
        if (pages[BROWSER] != null) ((BrowserPage) pages[BROWSER]).destroy();
        super.onDestroy();
    }
}
