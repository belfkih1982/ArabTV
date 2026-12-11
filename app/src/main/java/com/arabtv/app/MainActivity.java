package com.arabtv.app;

import android.content.SharedPreferences;
import android.content.pm.ActivityInfo;
import android.content.pm.PackageManager;
import android.content.res.Configuration;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.KeyEvent;
import android.view.View;
import android.view.ViewGroup;
import android.webkit.WebChromeClient;
import android.webkit.WebSettings;
import android.webkit.WebView;
import android.webkit.WebViewClient;
import android.widget.AdapterView;
import android.widget.ArrayAdapter;
import android.widget.Button;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.ListView;
import android.widget.Spinner;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.OptIn;
import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;
import androidx.media3.common.MediaItem;
import androidx.media3.common.PlaybackException;
import androidx.media3.common.Player;
import androidx.media3.common.util.UnstableApi;
import androidx.media3.datasource.DefaultHttpDataSource;
import androidx.media3.exoplayer.ExoPlayer;
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory;
import androidx.media3.ui.PlayerView;

import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * Téléphone : lecteur en haut, liste en bas (portrait) ou liste + lecteur côte à côte (paysage).
 * Box / TV : liste à gauche, lecteur à droite. OK sur la chaîne en cours = plein écran.
 * En plein écran : haut/bas ou CH+/CH- = changer de chaîne, OK ou Retour = quitter le plein écran.
 */
@OptIn(markerClass = UnstableApi.class)
public class MainActivity extends AppCompatActivity {

    // Playlists publiques de chaînes (projet iptv-org), mises à jour au démarrage.
    private static final String LIST_URL =
            "https://raw.githubusercontent.com/iptv-org/iptv/master/streams/%s.m3u";
    private static final String DEFAULT_UA =
            "Mozilla/5.0 (Linux; Android 9) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/120.0 Mobile Safari/537.36";

    private ExoPlayer player;
    private PlayerView playerView;
    private WebView webView;
    private LinearLayout root;
    private FrameLayout playerBox;
    private View panel;
    private Spinner spinner;
    private EditText search;
    private TextView status;
    private ListView listView;
    private View btnFull;
    private View customView;
    private WebChromeClient.CustomViewCallback customCb;
    private boolean lastLandscape;
    private Button btnPlaylist;

    private final Map<String, List<Channel>> byCountry = new HashMap<>();
    private final List<Channel> shown = new ArrayList<>();
    private ArrayAdapter<Channel> adapter;
    private final List<String> codes = new ArrayList<>(Countries.LABELS.keySet());
    private String currentCode = "ma";

    private Channel current;
    private boolean lastError;
    private boolean fullscreen;

    private final ExecutorService io = Executors.newFixedThreadPool(4);
    private final Handler ui = new Handler(Looper.getMainLooper());

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_main);

        root = findViewById(R.id.root);
        playerBox = findViewById(R.id.playerBox);
        playerView = findViewById(R.id.playerView);
        webView = findViewById(R.id.webView);
        WebSettings ws = webView.getSettings();
        ws.setJavaScriptEnabled(true);
        ws.setDomStorageEnabled(true);
        ws.setMediaPlaybackRequiresUserGesture(false);
        ws.setUserAgentString(DEFAULT_UA);
        webView.setBackgroundColor(0xFF000000);
        webView.setWebViewClient(new WebViewClient());
        webView.setWebChromeClient(new WebChromeClient() {
            @Override
            public void onShowCustomView(View v, CustomViewCallback cb) {
                if (customView != null) { cb.onCustomViewHidden(); return; }
                customView = v;
                customCb = cb;
                ((ViewGroup) getWindow().getDecorView()).addView(v,
                        new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT,
                                ViewGroup.LayoutParams.MATCH_PARENT));
            }

            @Override
            public void onHideCustomView() {
                hideCustomView();
            }
        });
        panel = findViewById(R.id.panel);
        spinner = findViewById(R.id.spinner);
        search = findViewById(R.id.search);
        status = findViewById(R.id.status);
        listView = findViewById(R.id.list);
        btnFull = findViewById(R.id.btnFull);
        btnPlaylist = findViewById(R.id.btnPlaylist);

        player = new ExoPlayer.Builder(this).build();
        playerView.setPlayer(player);
        playerView.setKeepScreenOn(true);
        player.addListener(new Player.Listener() {
            @Override
            public void onPlayerError(PlaybackException error) {
                lastError = true;
                status.setText("Chaîne indisponible pour le moment. Essayez-en une autre.");
                if (fullscreen) {
                    Toast.makeText(MainActivity.this, "Chaîne indisponible", Toast.LENGTH_SHORT).show();
                }
            }

            @Override
            public void onPlaybackStateChanged(int state) {
                if (state == Player.STATE_READY && current != null) {
                    status.setText("▶ " + current.name + "  —  OK : plein écran");
                }
            }
        });

        adapter = new ArrayAdapter<>(this, R.layout.item_channel, R.id.name, shown);
        listView.setAdapter(adapter);
        listView.setOnItemClickListener((parent, view, position, id) -> {
            if (position < 0 || position >= shown.size()) return;
            Channel c = shown.get(position);
            if (c == current && !lastError) {
                enterFullscreen();   // 2e appui sur la chaîne en cours
            } else {
                play(c);
            }
        });

        List<String> labels = new ArrayList<>();
        for (String code : codes) {
            labels.add(Countries.LABELS.get(code));
        }
        ArrayAdapter<String> spAdapter =
                new ArrayAdapter<>(this, android.R.layout.simple_spinner_dropdown_item, labels);
        spinner.setAdapter(spAdapter);
        spinner.setOnItemSelectedListener(new AdapterView.OnItemSelectedListener() {
            @Override
            public void onItemSelected(AdapterView<?> parent, View view, int position, long id) {
                currentCode = codes.get(position);
                refreshList();
            }

            @Override
            public void onNothingSelected(AdapterView<?> parent) {}
        });

        search.addTextChangedListener(new TextWatcher() {
            @Override
            public void beforeTextChanged(CharSequence s, int start, int count, int after) {}

            @Override
            public void onTextChanged(CharSequence s, int start, int before, int count) {}

            @Override
            public void afterTextChanged(Editable s) {
                refreshList();
            }
        });

        // Bouton tactile (téléphone) : plein écran / retour
        btnFull.setOnClickListener(v -> {
            if (fullscreen) exitFullscreen(); else enterFullscreen();
        });

        btnPlaylist.setOnClickListener(v -> askPlaylistUrl());

        lastLandscape = getResources().getConfiguration().orientation
                == Configuration.ORIENTATION_LANDSCAPE;

        loadBundled();
        refreshList();
        refreshFromNetwork();
        String saved = getSharedPreferences("arabtv", MODE_PRIVATE).getString("playlist_url", "");
        if (!saved.isEmpty()) loadPlaylist(saved, false);
        applyLayout();
        listView.requestFocus();
    }

    /** Boîte de dialogue : saisir / effacer le lien de la playlist personnelle. */
    private void askPlaylistUrl() {
        final SharedPreferences sp = getSharedPreferences("arabtv", MODE_PRIVATE);
        final EditText input = new EditText(this);
        input.setHint("https://… .m3u");
        input.setSingleLine(true);
        input.setText(sp.getString("playlist_url", ""));
        new AlertDialog.Builder(this)
                .setTitle("Ma playlist")
                .setMessage("Collez le lien (M3U / M3U8) de votre liste de chaînes.")
                .setView(input)
                .setPositiveButton("Charger", (d, w) -> {
                    String url = input.getText().toString().trim();
                    if (!url.startsWith("http://") && !url.startsWith("https://")) {
                        Toast.makeText(this, "Le lien doit commencer par http:// ou https://",
                                Toast.LENGTH_LONG).show();
                        return;
                    }
                    sp.edit().putString("playlist_url", url).apply();
                    loadPlaylist(url, true);
                })
                .setNeutralButton("Effacer", (d, w) -> {
                    sp.edit().remove("playlist_url").apply();
                    byCountry.put("my", new ArrayList<Channel>());
                    refreshList();
                    Toast.makeText(this, "Playlist effacée", Toast.LENGTH_SHORT).show();
                })
                .setNegativeButton("Annuler", null)
                .show();
    }

    /** Télécharge la playlist personnelle en arrière-plan et l'affiche dans « Ma playlist ». */
    private void loadPlaylist(final String url, final boolean select) {
        if (select) Toast.makeText(this, "Chargement de la playlist…", Toast.LENGTH_SHORT).show();
        io.execute(() -> {
            HttpURLConnection c = null;
            try {
                c = (HttpURLConnection) new URL(url).openConnection();
                c.setConnectTimeout(15000);
                c.setReadTimeout(30000);
                c.setRequestProperty("User-Agent", DEFAULT_UA);
                if (c.getResponseCode() != 200) throw new Exception("HTTP " + c.getResponseCode());
                final List<Channel> list;
                try (InputStream in = c.getInputStream()) {
                    list = M3uParser.parse(in, "my");
                }
                ui.post(() -> {
                    byCountry.put("my", list);
                    if (select) {
                        int i = codes.indexOf("my");
                        if (i >= 0) spinner.setSelection(i);
                    }
                    refreshList();
                    if (select) {
                        Toast.makeText(this, list.isEmpty()
                                ? "Aucune chaîne trouvée dans ce lien"
                                : list.size() + " chaînes chargées", Toast.LENGTH_LONG).show();
                    }
                });
            } catch (Exception e) {
                if (select) {
                    ui.post(() -> Toast.makeText(this,
                            "Impossible de charger la playlist (lien ou connexion)",
                            Toast.LENGTH_LONG).show());
                }
            } finally {
                if (c != null) c.disconnect();
            }
        });
    }

    /** Charge les playlists embarquées dans l'appli (la liste s'affiche même sans internet). */
    private void loadBundled() {
        for (String code : codes) {
            if (Countries.ALL.equals(code)) continue;
            try (InputStream in = getAssets().open("channels/" + code + ".m3u")) {
                byCountry.put(code, M3uParser.parse(in, code));
            } catch (Exception ignored) {
                byCountry.put(code, new ArrayList<Channel>());
            }
        }
    }

    /** Met à jour les listes depuis internet en arrière-plan. */
    private void refreshFromNetwork() {
        for (final String code : codes) {
            if (Countries.ALL.equals(code) || Countries.isCategory(code)) continue;
            io.execute(() -> {
                HttpURLConnection c = null;
                try {
                    c = (HttpURLConnection) new URL(String.format(LIST_URL, code)).openConnection();
                    c.setConnectTimeout(10000);
                    c.setReadTimeout(15000);
                    if (c.getResponseCode() != 200) return;
                    final List<Channel> fresh;
                    try (InputStream in = c.getInputStream()) {
                        fresh = M3uParser.parse(in, code);
                    }
                    if (fresh.isEmpty()) return;
                    ui.post(() -> {
                        byCountry.put(code, fresh);
                        if (code.equals(currentCode) || Countries.ALL.equals(currentCode)) {
                            refreshList();
                        }
                    });
                } catch (Exception ignored) {
                    // hors ligne : on garde la liste embarquée
                } finally {
                    if (c != null) c.disconnect();
                }
            });
        }
    }

    private void refreshList() {
        String q = search.getText().toString().trim().toLowerCase(Locale.ROOT);
        shown.clear();
        if (Countries.ALL.equals(currentCode)) {
            for (String code : codes) {
                if (Countries.isCategory(code)) continue;   // évite les doublons
                addMatching(byCountry.get(code), q);
            }
        } else {
            addMatching(byCountry.get(currentCode), q);
        }
        adapter.notifyDataSetChanged();
    }

    private void addMatching(List<Channel> list, String q) {
        if (list == null) return;
        for (Channel c : list) {
            if (q.isEmpty() || c.name.toLowerCase(Locale.ROOT).contains(q)) {
                shown.add(c);
            }
        }
    }

    private void play(Channel c) {
        current = c;
        lastError = false;
        status.setText("Chargement : " + c.name + " …");
        if (c.url.contains("easybroadcast.io")) {
            // Lecteur officiel (page web) : affiché dans la WebView
            player.stop();
            playerView.setVisibility(View.GONE);
            webView.setVisibility(View.VISIBLE);
            Map<String, String> h = new HashMap<>();
            h.put("Referer", "https://snrtlive.ma/");
            webView.loadUrl(c.url, h);
            status.setText("▶ " + c.name + "  —  OK : plein écran");
            return;
        }
        webView.loadUrl("about:blank");
        webView.setVisibility(View.GONE);
        playerView.setVisibility(View.VISIBLE);
        Map<String, String> headers = new HashMap<>();
        if (c.referrer != null) headers.put("Referer", c.referrer);
        DefaultHttpDataSource.Factory factory = new DefaultHttpDataSource.Factory()
                .setAllowCrossProtocolRedirects(true)
                .setConnectTimeoutMs(10000)
                .setReadTimeoutMs(15000)
                .setUserAgent(c.userAgent != null ? c.userAgent : DEFAULT_UA)
                .setDefaultRequestProperties(headers);
        player.setMediaSource(new DefaultMediaSourceFactory(factory)
                .createMediaSource(MediaItem.fromUri(c.url)));
        player.prepare();
        player.setPlayWhenReady(true);
    }

    /** Chaîne suivante (+1) ou précédente (-1) dans la liste affichée. */
    private void step(int delta) {
        if (shown.isEmpty()) return;
        int i = shown.indexOf(current);
        if (i < 0) {
            i = delta > 0 ? 0 : shown.size() - 1;
        } else {
            i = (i + delta + shown.size()) % shown.size();
        }
        Channel c = shown.get(i);
        listView.setSelection(i);
        play(c);
        if (fullscreen) {
            Toast.makeText(this, c.name, Toast.LENGTH_SHORT).show();
        }
    }

    private void enterFullscreen() {
        fullscreen = true;
        if (getResources().getConfiguration().orientation != Configuration.ORIENTATION_LANDSCAPE) {
            setRequestedOrientation(ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE);
        }
        applyLayout();
    }

    private void exitFullscreen() {
        fullscreen = false;
        setRequestedOrientation(ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED);
        applyLayout();
        listView.requestFocus();
    }

    @Override
    public void onConfigurationChanged(Configuration newConfig) {
        super.onConfigurationChanged(newConfig);
        // Téléphone : tourner en paysage = plein écran, en portrait = retour à la liste
        boolean land = newConfig.orientation == Configuration.ORIENTATION_LANDSCAPE;
        if (land != lastLandscape) {
            lastLandscape = land;
            if (!isTv() && current != null) fullscreen = land;
        }
        applyLayout();
    }

    /**
     * Portrait : lecteur 16:9 en haut, liste dessous.
     * Paysage (TV, box) : liste à gauche, lecteur à droite.
     * Plein écran : lecteur seul.
     */
    private void applyLayout() {
        boolean land = getResources().getConfiguration().orientation
                == Configuration.ORIENTATION_LANDSCAPE;

        root.removeAllViews();
        root.setOrientation(land ? LinearLayout.HORIZONTAL : LinearLayout.VERTICAL);
        if (land) {
            root.addView(panel);
            root.addView(playerBox);
        } else {
            root.addView(playerBox);
            root.addView(panel);
        }

        LinearLayout.LayoutParams pl = (LinearLayout.LayoutParams) playerBox.getLayoutParams();
        LinearLayout.LayoutParams pp = (LinearLayout.LayoutParams) panel.getLayoutParams();
        if (fullscreen) {
            panel.setVisibility(View.GONE);
            pl.width = ViewGroup.LayoutParams.MATCH_PARENT;
            pl.height = ViewGroup.LayoutParams.MATCH_PARENT;
            pl.weight = 0;
        } else if (land) {
            panel.setVisibility(View.VISIBLE);
            pp.width = 0;
            pp.height = ViewGroup.LayoutParams.MATCH_PARENT;
            pp.weight = 2;
            pl.width = 0;
            pl.height = ViewGroup.LayoutParams.MATCH_PARENT;
            pl.weight = 3;
        } else {
            panel.setVisibility(View.VISIBLE);
            pl.width = ViewGroup.LayoutParams.MATCH_PARENT;
            pl.height = (int) (getResources().getDisplayMetrics().widthPixels * 9f / 16f);
            pl.weight = 0;
            pp.width = ViewGroup.LayoutParams.MATCH_PARENT;
            pp.height = 0;
            pp.weight = 1;
        }
        playerBox.setLayoutParams(pl);
        panel.setLayoutParams(pp);

        getWindow().getDecorView().setSystemUiVisibility(fullscreen
                ? (View.SYSTEM_UI_FLAG_FULLSCREEN
                | View.SYSTEM_UI_FLAG_HIDE_NAVIGATION
                | View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY
                | View.SYSTEM_UI_FLAG_LAYOUT_STABLE)
                : View.SYSTEM_UI_FLAG_VISIBLE);
    }

    /** Télécommande : CH+/CH-, haut/bas et OK en plein écran. */
    @Override
    public boolean dispatchKeyEvent(KeyEvent e) {
        if (e.getAction() == KeyEvent.ACTION_DOWN) {
            int k = e.getKeyCode();
            if (k == KeyEvent.KEYCODE_CHANNEL_UP) {
                step(-1);
                return true;
            }
            if (k == KeyEvent.KEYCODE_CHANNEL_DOWN) {
                step(1);
                return true;
            }
            if (fullscreen) {
                if (k == KeyEvent.KEYCODE_DPAD_UP) {
                    step(-1);
                    return true;
                }
                if (k == KeyEvent.KEYCODE_DPAD_DOWN) {
                    step(1);
                    return true;
                }
                if (k == KeyEvent.KEYCODE_DPAD_CENTER
                        || k == KeyEvent.KEYCODE_ENTER
                        || k == KeyEvent.KEYCODE_NUMPAD_ENTER) {
                    exitFullscreen();
                    return true;
                }
            }
        }
        return super.dispatchKeyEvent(e);
    }

    private boolean isTv() {
        int type = getResources().getConfiguration().uiMode & Configuration.UI_MODE_TYPE_MASK;
        return type == Configuration.UI_MODE_TYPE_TELEVISION
                || !getPackageManager().hasSystemFeature(PackageManager.FEATURE_TOUCHSCREEN);
    }

    private void hideCustomView() {
        if (customView == null) return;
        ((ViewGroup) getWindow().getDecorView()).removeView(customView);
        customView = null;
        if (customCb != null) customCb.onCustomViewHidden();
        customCb = null;
    }

    @Override
    @SuppressWarnings("deprecation")
    public void onBackPressed() {
        if (customView != null) {
            hideCustomView();
        } else if (fullscreen) {
            exitFullscreen();
        } else {
            super.onBackPressed();
        }
    }

    @Override
    protected void onStart() {
        super.onStart();
        if (webView != null) webView.onResume();
    }

    @Override
    protected void onStop() {
        super.onStop();
        if (webView != null) webView.onPause();
        if (player != null) player.pause();
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        io.shutdownNow();
        if (webView != null) {
            webView.destroy();
            webView = null;
        }
        if (player != null) {
            player.release();
            player = null;
        }
    }
}
