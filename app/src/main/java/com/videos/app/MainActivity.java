package com.videos.app;

import android.Manifest;
import android.app.Activity;
import android.content.ContentUris;
import android.content.pm.ActivityInfo;
import android.content.pm.PackageManager;
import android.database.Cursor;
import android.graphics.Color;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.provider.MediaStore;
import android.view.GestureDetector;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.View;
import android.view.WindowManager;
import android.widget.Button;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.SeekBar;
import android.widget.TextView;
import android.widget.Toast;

import androidx.media3.common.MediaItem;
import androidx.media3.common.Player;
import androidx.media3.exoplayer.ExoPlayer;
import androidx.media3.ui.AspectRatioFrameLayout;
import androidx.media3.ui.PlayerView;

import java.util.ArrayList;
import java.util.List;

public class MainActivity extends Activity {
    private ExoPlayer player;
    private PlayerView playerView;
    private TextView title;
    private SeekBar seek;
    private final List<Uri> videos = new ArrayList<>();
    private final List<String> names = new ArrayList<>();
    private int index = 0;
    private boolean landscape = false;
    private boolean zoom = false;
    private float speed = 1f;
    private final Handler handler = new Handler();
    private boolean seeking = false;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        getWindow().setStatusBarColor(Color.BLACK);
        getWindow().setNavigationBarColor(Color.BLACK);

        FrameLayout root = new FrameLayout(this);
        root.setBackgroundColor(Color.BLACK);

        player = new ExoPlayer.Builder(this).build();
        player.setRepeatMode(Player.REPEAT_MODE_ONE);

        playerView = new PlayerView(this);
        playerView.setPlayer(player);
        playerView.setUseController(false);
        playerView.setResizeMode(AspectRatioFrameLayout.RESIZE_MODE_FIT);
        root.addView(playerView, new FrameLayout.LayoutParams(-1, -1));

        title = new TextView(this);
        title.setTextColor(Color.WHITE);
        title.setTextSize(15);
        title.setShadowLayer(6, 0, 2, Color.BLACK);
        title.setPadding(28, 36, 28, 10);
        FrameLayout.LayoutParams tp = new FrameLayout.LayoutParams(-1, -2);
        tp.gravity = Gravity.TOP;
        root.addView(title, tp);

        LinearLayout side = new LinearLayout(this);
        side.setOrientation(LinearLayout.VERTICAL);
        side.setGravity(Gravity.CENTER);
        FrameLayout.LayoutParams sp = new FrameLayout.LayoutParams(-2, -2);
        sp.gravity = Gravity.END | Gravity.CENTER_VERTICAL;
        sp.setMargins(0, 0, 18, 0);
        root.addView(side, sp);

        side.addView(makeButton("🔄", v -> toggleRotate()));
        side.addView(makeButton("⛶", v -> toggleZoom()));
        Button speedBtn = makeButton("1x", v -> {});
        speedBtn.setOnClickListener(v -> {
            speed = speed == 1f ? 1.5f : speed == 1.5f ? 2f : speed == 2f ? 0.5f : 1f;
            player.setPlaybackSpeed(speed);
            speedBtn.setText(speed + "x");
        });
        side.addView(speedBtn);

        seek = new SeekBar(this);
        FrameLayout.LayoutParams skp = new FrameLayout.LayoutParams(-1, -2);
        skp.gravity = Gravity.BOTTOM;
        skp.setMargins(20, 0, 20, 28);
        root.addView(seek, skp);
        seek.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            public void onProgressChanged(SeekBar s, int p, boolean fromUser) {
                if (fromUser && player.getDuration() > 0)
                    player.seekTo(player.getDuration() * p / 1000);
            }
            public void onStartTrackingTouch(SeekBar s) { seeking = true; }
            public void onStopTrackingTouch(SeekBar s) { seeking = false; }
        });

        GestureDetector gestures = new GestureDetector(this,
                new GestureDetector.SimpleOnGestureListener() {
            @Override
            public boolean onDown(MotionEvent e) { return true; }

            @Override
            public boolean onSingleTapConfirmed(MotionEvent e) {
                if (player.isPlaying()) player.pause(); else player.play();
                return true;
            }

            @Override
            public boolean onDoubleTap(MotionEvent e) {
                int w = playerView.getWidth();
                if (e.getX() < w / 3f) player.seekTo(Math.max(0, player.getCurrentPosition() - 10000));
                else if (e.getX() > w * 2f / 3f) player.seekTo(player.getCurrentPosition() + 10000);
                else toggleZoom();
                return true;
            }

            @Override
            public boolean onFling(MotionEvent e1, MotionEvent e2, float vx, float vy) {
                if (landscape) return false;
                float dy = e2.getY() - e1.getY();
                float dx = e2.getX() - e1.getX();
                if (Math.abs(dy) > 120 && Math.abs(dy) > Math.abs(dx)) {
                    if (dy < 0) playAt(index + 1); else playAt(index - 1);
                    return true;
                }
                return false;
            }
        });
        playerView.setOnTouchListener((v, e) -> gestures.onTouchEvent(e));

        setContentView(root);

        Uri shared = getIntent() != null ? getIntent().getData() : null;
        if (shared != null) {
            videos.add(shared);
            names.add("فيديو");
            playAt(0);
        } else {
            checkPermission();
        }
        startSeekUpdater();
    }

    private Button makeButton(String text, View.OnClickListener click) {
        Button b = new Button(this);
        b.setText(text);
        b.setTextColor(Color.WHITE);
        b.setTextSize(18);
        b.setBackgroundColor(Color.argb(90, 0, 0, 0));
        b.setOnClickListener(click);
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(130, 130);
        p.setMargins(0, 14, 0, 14);
        b.setLayoutParams(p);
        return b;
    }

    private void toggleRotate() {
        landscape = !landscape;
        setRequestedOrientation(landscape
                ? ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
                : ActivityInfo.SCREEN_ORIENTATION_PORTRAIT);
        Toast.makeText(this, landscape ? "بالعرض" : "بالطول", Toast.LENGTH_SHORT).show();
    }

    private void toggleZoom() {
        zoom = !zoom;
        playerView.setResizeMode(zoom
                ? AspectRatioFrameLayout.RESIZE_MODE_ZOOM
                : AspectRatioFrameLayout.RESIZE_MODE_FIT);
    }

    private void checkPermission() {
        String perm = Build.VERSION.SDK_INT >= 33
                ? Manifest.permission.READ_MEDIA_VIDEO
                : Manifest.permission.READ_EXTERNAL_STORAGE;
        if (checkSelfPermission(perm) == PackageManager.PERMISSION_GRANTED) loadVideos();
        else requestPermissions(new String[]{perm}, 1);
    }

    @Override
    public void onRequestPermissionsResult(int code, String[] perms, int[] results) {
        super.onRequestPermissionsResult(code, perms, results);
        if (results.length > 0 && results[0] == PackageManager.PERMISSION_GRANTED) loadVideos();
        else title.setText("لازم توافق على صلاحية الفيديوهات");
    }

    private void loadVideos() {
        videos.clear();
        names.clear();
        Uri collection = MediaStore.Video.Media.EXTERNAL_CONTENT_URI;
        String[] cols = {MediaStore.Video.Media._ID, MediaStore.Video.Media.DISPLAY_NAME};
        try (Cursor c = getContentResolver().query(collection, cols, null, null,
                MediaStore.Video.Media.DATE_ADDED + " DESC")) {
            if (c != null) {
                while (c.moveToNext()) {
                    videos.add(ContentUris.withAppendedId(collection, c.getLong(0)));
                    names.add(c.getString(1));
                }
            }
        }
        if (videos.isEmpty()) title.setText("مفيش فيديوهات على الموبايل");
        else playAt(0);
    }

    private void playAt(int i) {
        if (videos.isEmpty()) return;
        index = (i + videos.size()) % videos.size();
        player.setMediaItem(MediaItem.fromUri(videos.get(index)));
        player.setPlaybackSpeed(speed);
        player.prepare();
        player.play();
        title.setText((index + 1) + "/" + videos.size() + "  " + names.get(index));
    }

    private void startSeekUpdater() {
        handler.postDelayed(new Runnable() {
            public void run() {
                if (!seeking && player != null && player.getDuration() > 0) {
                    seek.setMax(1000);
                    seek.setProgress((int) (player.getCurrentPosition() * 1000 / player.getDuration()));
                }
                handler.postDelayed(this, 500);
            }
        }, 500);
    }

    @Override
    protected void onPause() {
        super.onPause();
        if (player != null) player.pause();
    }

    @Override
    protected void onDestroy() {
        handler.removeCallbacksAndMessages(null);
        if (player != null) player.release();
        super.onDestroy();
    }
}
