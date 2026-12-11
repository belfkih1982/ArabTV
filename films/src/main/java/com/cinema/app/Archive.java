package com.cinema.app;

import androidx.media3.common.MimeTypes;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.net.URLEncoder;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/** Accès au catalogue Internet Archive (collection « feature_films » : films du domaine public). */
public final class Archive {
    private Archive() {}

    private static final String UA =
            "Mozilla/5.0 (Linux; Android 9) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/120.0 Mobile Safari/537.36";

    /** Fichier de sous-titres : url, langue (ar/fr/en/und), libellé, type MIME. */
    public static final class Sub {
        public final String url;
        public final String lang;
        public final String label;
        public final String mime;

        Sub(String url, String lang, String label, String mime) {
            this.url = url;
            this.lang = lang;
            this.label = label;
            this.mime = mime;
        }
    }

    public static final class Playable {
        public String videoUrl;
        public final List<Sub> subs = new ArrayList<>();
    }

    static String get(String url) throws IOException {
        HttpURLConnection c = (HttpURLConnection) new URL(url).openConnection();
        c.setConnectTimeout(15000);
        c.setReadTimeout(30000);
        c.setRequestProperty("User-Agent", UA);
        try {
            if (c.getResponseCode() != 200) throw new IOException("HTTP " + c.getResponseCode());
            try (InputStream in = c.getInputStream();
                 ByteArrayOutputStream out = new ByteArrayOutputStream()) {
                byte[] b = new byte[8192];
                int n;
                while ((n = in.read(b)) > 0) out.write(b, 0, n);
                return out.toString("UTF-8");
            }
        } finally {
            c.disconnect();
        }
    }

    private static String str(Object o) {
        if (o == null) return "";
        if (o instanceof JSONArray) {
            JSONArray a = (JSONArray) o;
            return a.length() > 0 ? str(a.opt(0)) : "";
        }
        return String.valueOf(o);
    }

    public static String posterUrl(String id) {
        return "https://archive.org/services/img/" + id;
    }

    /** Recherche par langue, catégorie et texte (tous facultatifs). */
    public static List<Movie> search(String lang, String subject, String text, int page, int rows)
            throws Exception {
        StringBuilder q = new StringBuilder("collection:feature_films AND mediatype:movies");
        if (lang != null) q.append(" AND language:(").append(lang).append(")");
        if (subject != null) q.append(" AND subject:(").append(subject).append(")");
        if (text != null) {
            String t = text.replaceAll("[^\\p{L}\\p{N} ]", " ").trim();
            if (!t.isEmpty()) q.append(" AND title:(").append(t).append(")");
        }
        String url = "https://archive.org/advancedsearch.php?q=" + URLEncoder.encode(q.toString(), "UTF-8")
                + "&fl%5B%5D=identifier&fl%5B%5D=title&fl%5B%5D=year&fl%5B%5D=description"
                + "&sort%5B%5D=downloads+desc&rows=" + rows + "&page=" + page + "&output=json";
        JSONObject r = new JSONObject(get(url)).getJSONObject("response");
        JSONArray docs = r.getJSONArray("docs");
        List<Movie> out = new ArrayList<>();
        for (int i = 0; i < docs.length(); i++) {
            JSONObject o = docs.getJSONObject(i);
            String id = str(o.opt("identifier"));
            if (id.isEmpty()) continue;
            String title = str(o.opt("title"));
            String desc = str(o.opt("description")).replaceAll("<[^>]*>", " ").replaceAll("\\s+", " ").trim();
            out.add(new Movie(id, title.isEmpty() ? id : title, str(o.opt("year")), desc));
        }
        return out;
    }

    private static String encodePath(String name) throws Exception {
        String[] parts = name.split("/");
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < parts.length; i++) {
            if (i > 0) sb.append('/');
            sb.append(URLEncoder.encode(parts[i], "UTF-8").replace("+", "%20"));
        }
        return sb.toString();
    }

    private static String guessLang(String fileName) {
        String[] tokens = fileName.toLowerCase(Locale.ROOT).split("[^a-z]+");
        for (String t : tokens) {
            if (t.equals("ar") || t.equals("ara") || t.equals("arabic") || t.equals("arabe")) return "ar";
            if (t.equals("fr") || t.equals("fre") || t.equals("fra") || t.equals("french")
                    || t.equals("francais")) return "fr";
            if (t.equals("en") || t.equals("eng") || t.equals("english")) return "en";
        }
        return "und";
    }

    private static String langLabel(String lang, String fileName) {
        switch (lang) {
            case "ar": return "Arabe";
            case "fr": return "Français";
            case "en": return "Anglais";
            default: return fileName;
        }
    }

    /** Choisit le meilleur fichier vidéo et les sous-titres d'un film. */
    public static Playable resolve(String id) throws Exception {
        JSONObject m = new JSONObject(get("https://archive.org/metadata/" + id));
        JSONArray files = m.optJSONArray("files");
        Playable p = new Playable();
        if (files == null) return p;
        String base = "https://archive.org/download/" + id + "/";
        int bestRank = -1;
        long bestSize = -1;
        for (int i = 0; i < files.length(); i++) {
            JSONObject f = files.optJSONObject(i);
            if (f == null) continue;
            String name = f.optString("name", "");
            String low = name.toLowerCase(Locale.ROOT);
            String fmt = f.optString("format", "");
            if (low.endsWith(".srt") || low.endsWith(".vtt")) {
                String lang = guessLang(name.substring(name.lastIndexOf('/') + 1));
                String mime = low.endsWith(".vtt") ? MimeTypes.TEXT_VTT : MimeTypes.APPLICATION_SUBRIP;
                p.subs.add(new Sub(base + encodePath(name), lang,
                        langLabel(lang, name.substring(name.lastIndexOf('/') + 1)), mime));
                continue;
            }
            if (!(low.endsWith(".mp4") || low.endsWith(".m4v") || low.endsWith(".webm")
                    || low.endsWith(".mkv"))) continue;
            if (fmt.toLowerCase(Locale.ROOT).contains("thumbnail")) continue;
            int rank = fmt.equalsIgnoreCase("h.264") ? 3 : fmt.contains("MPEG4") ? 2 : 1;
            long size;
            try {
                size = Long.parseLong(f.optString("size", "0"));
            } catch (NumberFormatException e) {
                size = 0;
            }
            if (rank > bestRank || (rank == bestRank && size > bestSize)) {
                bestRank = rank;
                bestSize = size;
                p.videoUrl = base + encodePath(name);
            }
        }
        return p;
    }
}
