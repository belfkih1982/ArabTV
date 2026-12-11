package com.cinema.app;

import android.net.Uri;
import android.os.Bundle;
import android.view.View;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;
import androidx.media3.common.C;
import androidx.media3.common.MediaItem;
import androidx.media3.common.PlaybackException;
import androidx.media3.common.Player;
import androidx.media3.exoplayer.ExoPlayer;
import androidx.media3.ui.PlayerView;

import java.util.ArrayList;
import java.util.List;

/** Lecteur plein écran avec sous-titres (bouton « CC » dans les commandes). */
public class PlayerActivity extends AppCompatActivity {
    private ExoPlayer player;
    private PlayerView playerView;

    @Override
    @SuppressWarnings("deprecation")
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_player);
        playerView = findViewById(R.id.playerView);
        playerView.setKeepScreenOn(true);

        String url = getIntent().getStringExtra("url");
        String[] subUrls = getIntent().getStringArrayExtra("subUrls");
        String[] subLangs = getIntent().getStringArrayExtra("subLangs");
        String[] subLabels = getIntent().getStringArrayExtra("subLabels");
        String[] subMimes = getIntent().getStringArrayExtra("subMimes");
        String pref = getIntent().getStringExtra("pref");
        if (pref == null) pref = "off";

        List<MediaItem.SubtitleConfiguration> subs = new ArrayList<>();
        boolean defaultSet = false;
        if (subUrls != null) {
            for (int i = 0; i < subUrls.length; i++) {
                int flags = 0;
                if (!defaultSet && subLangs[i].equals(pref)) {
                    flags = C.SELECTION_FLAG_DEFAULT;
                    defaultSet = true;
                }
                subs.add(new MediaItem.SubtitleConfiguration.Builder(Uri.parse(subUrls[i]))
                        .setMimeType(subMimes[i])
                        .setLanguage(subLangs[i])
                        .setLabel(subLabels[i])
                        .setSelectionFlags(flags)
                        .build());
            }
        }

        player = new ExoPlayer.Builder(this).build();
        playerView.setPlayer(player);
        if (pref.equals("off")) {
            player.setTrackSelectionParameters(player.getTrackSelectionParameters().buildUpon()
                    .setTrackTypeDisabled(C.TRACK_TYPE_TEXT, true).build());
        } else {
            player.setTrackSelectionParameters(player.getTrackSelectionParameters().buildUpon()
                    .setPreferredTextLanguage(pref)
                    .setSelectUndeterminedTextLanguage(true)
                    .build());
        }
        player.addListener(new Player.Listener() {
            @Override
            public void onPlayerError(PlaybackException error) {
                Toast.makeText(PlayerActivity.this,
                        "Lecture impossible pour ce film", Toast.LENGTH_LONG).show();
            }
        });
        player.setMediaItem(new MediaItem.Builder().setUri(url).setSubtitleConfigurations(subs).build());
        player.prepare();
        player.setPlayWhenReady(true);
        playerView.requestFocus();

        getWindow().getDecorView().setSystemUiVisibility(View.SYSTEM_UI_FLAG_FULLSCREEN
                | View.SYSTEM_UI_FLAG_HIDE_NAVIGATION
                | View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY
                | View.SYSTEM_UI_FLAG_LAYOUT_STABLE);
    }

    @Override
    protected void onStop() {
        super.onStop();
        if (player != null) player.pause();
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        if (player != null) {
            player.release();
            player = null;
        }
    }
}
