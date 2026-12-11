package com.cinema.app;

import android.content.Intent;
import android.content.SharedPreferences;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.util.LruCache;
import android.view.KeyEvent;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.view.inputmethod.EditorInfo;
import android.widget.AdapterView;
import android.widget.ArrayAdapter;
import android.widget.Button;
import android.widget.EditText;
import android.widget.ImageView;
import android.widget.ListView;
import android.widget.Spinner;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;

import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * Catalogue de films (domaine public) classés par langue et par catégorie.
 * Téléphone et box TV : listes, spinners et lecture à la télécommande.
 */
public class MainActivity extends AppCompatActivity {

    private static final int ROWS = 40;

    private static final String[] LANG_LABELS = {"Toutes langues", "Arabe", "Français", "Anglais"};
    private static final String[] LANG_QUERY = {
            null,
            "Arabic OR ara OR ar",
            "French OR fre OR fra OR fr",
            "English OR eng OR en"};

    private static final String[] CAT_LABELS = {
            "Toutes catégories", "Comédie", "Drame", "Action / Aventure", "Horreur",
            "Science-fiction", "Policier / Noir", "Western", "Romance", "Animation",
            "Documentaire", "Famille / Enfants", "Guerre / Histoire", "Musical"};
    private static final String[] CAT_QUERY = {
            null, "comedy", "drama", "action OR adventure", "horror",
            "scifi OR \"science fiction\" OR sci-fi", "crime OR noir OR mystery OR thriller",
            "western", "romance", "animation OR cartoon",
            "documentary", "family OR kids OR children", "war OR history", "musical"};

    private static final String[] SUB_LABELS = {"Sous-titres : Arabe", "Sous-titres : Français",
            "Sous-titres : Anglais", "Sous-titres : aucun"};
    private static final String[] SUB_VALUES = {"ar", "fr", "en", "off"};

    private Spinner spLang;
    private Spinner spCat;
    private Spinner spSub;
    private EditText search;
    private TextView status;
    private ListView listView;
    private Button btnMore;

    private final List<Movie> movies = new ArrayList<>();
    private MovieAdapter adapter;
    private int page = 1;
    private int requestId = 0;
    private boolean loading;

    private final ExecutorService io = Executors.newFixedThreadPool(4);
    private final Handler ui = new Handler(Looper.getMainLooper());
    private final LruCache<String, Bitmap> posters = new LruCache<>(60);

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_main);

        spLang = findViewById(R.id.spLang);
        spCat = findViewById(R.id.spCat);
        spSub = findViewById(R.id.spSub);
        search = findViewById(R.id.search);
        status = findViewById(R.id.status);
        listView = findViewById(R.id.list);

        btnMore = new Button(this);
        btnMore.setText("Charger plus de films");
        btnMore.setAllCaps(false);
        btnMore.setVisibility(View.GONE);
        btnMore.setOnClickListener(v -> loadPage(false));
        listView.addFooterView(btnMore);

        adapter = new MovieAdapter();
        listView.setAdapter(adapter);
        listView.setOnItemClickListener((parent, view, position, id) -> {
            if (position < 0 || position >= movies.size()) return;   // pied de liste
            play(movies.get(position));
        });

        setupSpinner(spLang, LANG_LABELS);
        setupSpinner(spCat, CAT_LABELS);
        setupSpinner(spSub, SUB_LABELS);

        final SharedPreferences sp = getSharedPreferences("cinema", MODE_PRIVATE);
        String saved = sp.getString("sub", "fr");
        for (int i = 0; i < SUB_VALUES.length; i++) {
            if (SUB_VALUES[i].equals(saved)) spSub.setSelection(i);
        }
        spSub.setOnItemSelectedListener(new SimpleSelect() {
            @Override
            void onPick(int position) {
                sp.edit().putString("sub", SUB_VALUES[position]).apply();
            }
        });

        AdapterView.OnItemSelectedListener reload = new SimpleSelect() {
            private boolean first = true;

            @Override
            void onPick(int position) {
                if (first) { first = false; return; }   // évite un rechargement inutile au démarrage
                loadPage(true);
            }
        };
        spLang.setOnItemSelectedListener(reload);
        spCat.setOnItemSelectedListener(new SimpleSelect() {
            private boolean first = true;

            @Override
            void onPick(int position) {
                if (first) { first = false; return; }
                loadPage(true);
            }
        });

        search.setOnEditorActionListener((v, actionId, event) -> {
            if (actionId == EditorInfo.IME_ACTION_SEARCH || actionId == EditorInfo.IME_ACTION_DONE
                    || (event != null && event.getKeyCode() == KeyEvent.KEYCODE_ENTER)) {
                loadPage(true);
                return true;
            }
            return false;
        });

        loadPage(true);
        listView.requestFocus();
    }

    private void setupSpinner(Spinner s, String[] labels) {
        s.setAdapter(new ArrayAdapter<>(this, android.R.layout.simple_spinner_dropdown_item, labels));
    }

    /** Charge la première page (reset=true) ou la suivante. */
    private void loadPage(final boolean reset) {
        if (loading && !reset) return;
        if (reset) {
            page = 1;
            movies.clear();
            adapter.notifyDataSetChanged();
            btnMore.setVisibility(View.GONE);
        }
        loading = true;
        final int myRequest = ++requestId;
        final String lang = LANG_QUERY[spLang.getSelectedItemPosition()];
        final String cat = CAT_QUERY[spCat.getSelectedItemPosition()];
        final String text = search.getText().toString();
        final int pageNo = page;
        status.setText("Chargement…");
        io.execute(() -> {
            try {
                final List<Movie> found = Archive.search(lang, cat, text, pageNo, ROWS);
                ui.post(() -> {
                    if (myRequest != requestId) return;   // résultat périmé
                    loading = false;
                    movies.addAll(found);
                    adapter.notifyDataSetChanged();
                    page = pageNo + 1;
                    btnMore.setVisibility(found.size() >= ROWS ? View.VISIBLE : View.GONE);
                    status.setText(movies.isEmpty()
                            ? "Aucun film trouvé pour ce choix. Essayez une autre langue ou catégorie."
                            : movies.size() + " films");
                });
            } catch (Exception e) {
                ui.post(() -> {
                    if (myRequest != requestId) return;
                    loading = false;
                    status.setText("Connexion impossible. Vérifiez internet puis rechangez de catégorie.");
                });
            }
        });
    }

    private void play(final Movie m) {
        status.setText("Préparation : " + m.title + " …");
        io.execute(() -> {
            try {
                final Archive.Playable p = Archive.resolve(m.id);
                ui.post(() -> {
                    if (p.videoUrl == null) {
                        status.setText("Aucun fichier vidéo lisible pour ce film.");
                        Toast.makeText(this, "Film indisponible", Toast.LENGTH_SHORT).show();
                        return;
                    }
                    Intent i = new Intent(this, PlayerActivity.class);
                    i.putExtra("url", p.videoUrl);
                    int n = p.subs.size();
                    String[] urls = new String[n];
                    String[] langs = new String[n];
                    String[] labels = new String[n];
                    String[] mimes = new String[n];
                    for (int k = 0; k < n; k++) {
                        urls[k] = p.subs.get(k).url;
                        langs[k] = p.subs.get(k).lang;
                        labels[k] = p.subs.get(k).label;
                        mimes[k] = p.subs.get(k).mime;
                    }
                    i.putExtra("subUrls", urls);
                    i.putExtra("subLangs", langs);
                    i.putExtra("subLabels", labels);
                    i.putExtra("subMimes", mimes);
                    i.putExtra("pref", SUB_VALUES[spSub.getSelectedItemPosition()]);
                    status.setText(n == 0 ? "▶ " + m.title + "  (pas de sous-titres pour ce film)"
                            : "▶ " + m.title + "  (" + n + " fichier(s) de sous-titres)");
                    startActivity(i);
                });
            } catch (Exception e) {
                ui.post(() -> status.setText("Impossible de lire ce film pour le moment."));
            }
        });
    }

    /** Affiche l'affiche du film (chargée en arrière-plan, mise en cache). */
    private void loadPoster(final String id, final ImageView target) {
        Bitmap cached = posters.get(id);
        if (cached != null) {
            target.setImageBitmap(cached);
            return;
        }
        target.setImageBitmap(null);
        io.execute(() -> {
            HttpURLConnection c = null;
            try {
                c = (HttpURLConnection) new URL(Archive.posterUrl(id)).openConnection();
                c.setConnectTimeout(10000);
                c.setReadTimeout(15000);
                if (c.getResponseCode() != 200) return;
                BitmapFactory.Options o = new BitmapFactory.Options();
                o.inSampleSize = 2;
                final Bitmap bmp;
                try (InputStream in = c.getInputStream()) {
                    bmp = BitmapFactory.decodeStream(in, null, o);
                }
                if (bmp == null) return;
                posters.put(id, bmp);
                ui.post(() -> {
                    if (id.equals(target.getTag())) target.setImageBitmap(bmp);
                });
            } catch (Exception ignored) {
            } finally {
                if (c != null) c.disconnect();
            }
        });
    }

    private class MovieAdapter extends ArrayAdapter<Movie> {
        MovieAdapter() {
            super(MainActivity.this, 0, movies);
        }

        @Override
        public View getView(int position, View convert, ViewGroup parent) {
            View v = convert != null ? convert
                    : LayoutInflater.from(getContext()).inflate(R.layout.item_movie, parent, false);
            Movie m = getItem(position);
            ((TextView) v.findViewById(R.id.title)).setText(m.title);
            ((TextView) v.findViewById(R.id.year)).setText(m.year);
            ((TextView) v.findViewById(R.id.desc)).setText(m.description);
            ImageView iv = v.findViewById(R.id.poster);
            iv.setTag(m.id);
            loadPoster(m.id, iv);
            return v;
        }
    }

    private abstract static class SimpleSelect implements AdapterView.OnItemSelectedListener {
        abstract void onPick(int position);

        @Override
        public void onItemSelected(AdapterView<?> parent, View view, int position, long id) {
            onPick(position);
        }

        @Override
        public void onNothingSelected(AdapterView<?> parent) {}
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        io.shutdownNow();
    }
}
