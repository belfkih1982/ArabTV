package com.arabtv.app;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.util.ArrayList;
import java.util.List;

/** Lecteur minimal de playlists M3U (format IPTV). Aucune dépendance Android. */
public final class M3uParser {
    private M3uParser() {}

    public static List<Channel> parse(InputStream in, String country) throws IOException {
        List<Channel> out = new ArrayList<>();
        BufferedReader r = new BufferedReader(new InputStreamReader(in, "UTF-8"));
        String line;
        String name = null;
        String referrer = null;
        String userAgent = null;
        while ((line = r.readLine()) != null) {
            line = line.replace("﻿", "").trim();
            if (line.isEmpty()) continue;
            if (line.startsWith("#EXTINF")) {
                int i = line.lastIndexOf(',');
                name = (i >= 0 && i + 1 < line.length()) ? line.substring(i + 1).trim() : "Chaîne";
                referrer = null;
                userAgent = null;
            } else if (line.startsWith("#EXTVLCOPT:http-referrer=")) {
                referrer = line.substring("#EXTVLCOPT:http-referrer=".length()).trim();
            } else if (line.startsWith("#EXTVLCOPT:http-user-agent=")) {
                userAgent = line.substring("#EXTVLCOPT:http-user-agent=".length()).trim();
            } else if (line.startsWith("#")) {
                // autre directive : ignorée
            } else if (name != null) {
                out.add(new Channel(name, line, country, referrer, userAgent));
                name = null;
                referrer = null;
                userAgent = null;
            }
        }
        r.close();
        return out;
    }
}
