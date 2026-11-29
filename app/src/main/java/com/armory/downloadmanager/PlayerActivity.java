package com.armory.downloadmanager;

import android.app.Activity;
import android.content.Context;
import android.content.Intent;
import android.net.Uri;
import android.os.Bundle;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.WindowManager;
import android.widget.Button;
import android.widget.FrameLayout;
import android.widget.MediaController;
import android.widget.TextView;
import android.widget.VideoView;

import com.armory.downloadmanager.core.Names;

import java.util.HashMap;
import java.util.Map;

/** Plays live streams, web videos and saved files. */
public class PlayerActivity extends Activity {
    private VideoView video;
    private int position;

    static void open(Context context, String uri, String title, String userAgent, String cookie, String referer) {
        context.startActivity(new Intent(context, PlayerActivity.class)
                .putExtra("uri", uri).putExtra("title", title)
                .putExtra("ua", userAgent).putExtra("cookie", cookie).putExtra("referer", referer));
    }

    private String extra(String key) {
        String value = getIntent().getStringExtra(key);
        return value == null ? "" : value;
    }

    @Override
    protected void onCreate(Bundle saved) {
        super.onCreate(saved);
        Accent.apply(this);
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        String uri = extra("uri");
        FrameLayout root = new FrameLayout(this);
        root.setBackgroundColor(0xFF000000);
        video = new VideoView(this);
        root.addView(video, new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT, Gravity.CENTER));
        TextView status = Ui.text(this, "Loading", 14, Ui.TEXT, false);
        status.setGravity(Gravity.CENTER);
        root.addView(status, new FrameLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT,
                ViewGroup.LayoutParams.WRAP_CONTENT, Gravity.CENTER));
        boolean remote = uri.startsWith("http://") || uri.startsWith("https://");
        if (remote && AddDialog.looksLikeStream(uri)) {
            Button record = Ui.button(this, "Record", true, () -> {
                String title = extra("title").isEmpty() ? Names.fileName(uri, null) : Names.clean(extra("title"));
                ArmoryApp.of(this).engine().add(uri, title, true, extra("ua"), extra("cookie"),
                        extra("referer"), 1, 0);
                Ui.toast(this, "Recording started. Stop it from the Downloads tab.");
            });
            FrameLayout.LayoutParams p = new FrameLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT, Gravity.TOP | Gravity.END);
            p.setMargins(0, Ui.dp(this, 16), Ui.dp(this, 16), 0);
            root.addView(record, p);
        }
        setContentView(root);

        MediaController controls = new MediaController(this);
        controls.setAnchorView(video);
        video.setMediaController(controls);
        video.setOnPreparedListener(player -> {
            status.setVisibility(View.GONE);
            video.start();
        });
        video.setOnErrorListener((player, what, why) -> {
            status.setVisibility(View.VISIBLE);
            status.setText("This video cannot be played here");
            return true;
        });
        Map<String, String> headers = new HashMap<>();
        if (!extra("ua").isEmpty()) headers.put("User-Agent", extra("ua"));
        if (!extra("cookie").isEmpty()) headers.put("Cookie", extra("cookie"));
        if (!extra("referer").isEmpty()) headers.put("Referer", extra("referer"));
        if (remote) video.setVideoURI(Uri.parse(uri), headers);
        else video.setVideoURI(Uri.parse(uri));
        if (saved != null) position = saved.getInt("position");
    }

    @Override
    protected void onResume() {
        super.onResume();
        if (position > 0) video.seekTo(position);
        video.start();
    }

    @Override
    protected void onPause() {
        position = video.getCurrentPosition();
        video.pause();
        super.onPause();
    }

    @Override
    protected void onSaveInstanceState(Bundle out) {
        super.onSaveInstanceState(out);
        out.putInt("position", position);
    }
}
