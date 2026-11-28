package com.moniptv.app;

import android.app.Activity;
import android.graphics.Color;
import android.os.Bundle;
import android.view.Gravity;
import android.view.KeyEvent;
import android.view.ViewGroup;
import android.view.WindowManager;
import android.widget.FrameLayout;
import android.widget.TextView;

import androidx.annotation.OptIn;
import androidx.media3.common.C;
import androidx.media3.common.MediaItem;
import androidx.media3.common.MimeTypes;
import androidx.media3.common.PlaybackException;
import androidx.media3.common.Player;
import androidx.media3.common.util.UnstableApi;
import androidx.media3.datasource.DefaultHttpDataSource;
import androidx.media3.exoplayer.DefaultRenderersFactory;
import androidx.media3.exoplayer.ExoPlayer;
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory;
import androidx.media3.extractor.DefaultExtractorsFactory;
import androidx.media3.extractor.ts.DefaultTsPayloadReaderFactory;
import androidx.media3.ui.PlayerView;

/** Lecteur natif plein ecran (ExoPlayer). Essaie chaque URL recue dans l'ordre. */
@OptIn(markerClass = UnstableApi.class)
public class PlayerActivity extends Activity {

    private ExoPlayer player;
    private PlayerView view;
    private TextView msg;
    private String[] urls;
    private int idx = 0;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);

        urls = getIntent().getStringArrayExtra("urls");
        String title = getIntent().getStringExtra("title");
        if (urls == null || urls.length == 0) { finish(); return; }

        FrameLayout root = new FrameLayout(this);
        root.setBackgroundColor(Color.BLACK);
        view = new PlayerView(this);
        root.addView(view, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        msg = new TextView(this);
        msg.setTextColor(0xFFFFD24D);
        msg.setTextSize(18);
        msg.setShadowLayer(4, 0, 0, Color.BLACK);
        msg.setPadding(40, 30, 40, 30);
        FrameLayout.LayoutParams lp = new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT,
                Gravity.TOP | Gravity.START);
        root.addView(msg, lp);
        setContentView(root);
        msg.setText(title == null ? "" : title);

        DefaultHttpDataSource.Factory http = new DefaultHttpDataSource.Factory()
                .setUserAgent("Mozilla/5.0 (IPTV-Web)")
                .setAllowCrossProtocolRedirects(true)
                .setConnectTimeoutMs(15000)
                .setReadTimeoutMs(30000);
        DefaultExtractorsFactory ex = new DefaultExtractorsFactory()
                .setTsExtractorFlags(DefaultTsPayloadReaderFactory.FLAG_ALLOW_NON_IDR_KEYFRAMES)
                .setConstantBitrateSeekingEnabled(true);
        DefaultRenderersFactory rf = new DefaultRenderersFactory(this)
                .setEnableDecoderFallback(true);

        player = new ExoPlayer.Builder(this, rf)
                .setMediaSourceFactory(new DefaultMediaSourceFactory(http, ex))
                .build();
        view.setPlayer(player);
        view.setKeepScreenOn(true);
        view.setShowBuffering(PlayerView.SHOW_BUFFERING_ALWAYS);

        player.addListener(new Player.Listener() {
            @Override
            public void onPlaybackStateChanged(int state) {
                if (state == Player.STATE_READY) msg.setText("");
            }

            @Override
            public void onPlayerError(PlaybackException e) {
                if (idx + 1 < urls.length) {
                    idx++;
                    msg.setText("Essai d'un autre format…");
                    load();
                } else {
                    msg.setText("Lecture impossible : " + e.getErrorCodeName()
                            + "\n(Retour pour revenir à la liste)");
                }
            }
        });
        load();
        player.setPlayWhenReady(true);
    }

    private void load() {
        String u = urls[idx];
        MediaItem.Builder b = new MediaItem.Builder().setUri(u);
        if (u.toLowerCase().contains(".m3u8")) b.setMimeType(MimeTypes.APPLICATION_M3U8);
        player.setMediaItem(b.build());
        player.prepare();
    }

    @Override
    public boolean dispatchKeyEvent(KeyEvent e) {
        // Gauche/droite sans menu affiche : -10 s / +10 s sur les films
        if (player != null && e.getAction() == KeyEvent.ACTION_DOWN && !view.isControllerFullyVisible()
                && player.isCurrentMediaItemSeekable() && !player.isCurrentMediaItemLive()) {
            int k = e.getKeyCode();
            if (k == KeyEvent.KEYCODE_DPAD_LEFT) {
                player.seekTo(Math.max(0, player.getCurrentPosition() - 10000));
                return true;
            }
            if (k == KeyEvent.KEYCODE_DPAD_RIGHT) {
                long d = player.getDuration();
                long t = player.getCurrentPosition() + 10000;
                player.seekTo(d == C.TIME_UNSET ? t : Math.min(d, t));
                return true;
            }
        }
        return view.dispatchKeyEvent(e) || super.dispatchKeyEvent(e);
    }

    @Override
    protected void onStop() {
        super.onStop();
        if (player != null) player.pause();
    }

    @Override
    protected void onDestroy() {
        if (player != null) { player.release(); player = null; }
        super.onDestroy();
    }
}
