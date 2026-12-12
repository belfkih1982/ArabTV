package com.arabtv.app;

import java.util.LinkedHashMap;
import java.util.Map;

/** Pays arabes proposés (le Maroc en premier). Clé = code pays de la playlist. */
public final class Countries {
    private Countries() {}

    public static final String ALL = "all";

    /** Catégories (et non des pays) : listes embarquées, non mises à jour depuis internet. */
    public static boolean isCategory(String code) {
        return code.equals("world") || code.equals("snrt") || code.equals("my") || code.equals("sport") || code.startsWith("kids_");
    }

    public static final Map<String, String> LABELS = new LinkedHashMap<>();

    static {
        LABELS.put("ma", "Maroc");
        LABELS.put("snrt", "🇲🇦 SNRT officiel (Al Aoula, Laâyoune…)");
        LABELS.put("world", "🌍 Monde (liste importée)");
        LABELS.put("my", "📺 Ma playlist");
        LABELS.put("sport", "⚽ Sport (beIN Sports, ESPN…)");
        LABELS.put("kids_ar", "🧸 Dessins animés - Arabe (MBC 3, Majid…)");
        LABELS.put("kids_fr", "🧸 Dessins animés - Français");
        LABELS.put("kids_en", "🧸 Dessins animés - Anglais");
        LABELS.put("dz", "Algérie");
        LABELS.put("tn", "Tunisie");
        LABELS.put("eg", "Égypte");
        LABELS.put("sa", "Arabie saoudite");
        LABELS.put("ae", "Émirats arabes unis");
        LABELS.put("qa", "Qatar");
        LABELS.put("kw", "Koweït");
        LABELS.put("bh", "Bahreïn");
        LABELS.put("om", "Oman");
        LABELS.put("jo", "Jordanie");
        LABELS.put("lb", "Liban");
        LABELS.put("sy", "Syrie");
        LABELS.put("iq", "Irak");
        LABELS.put("ly", "Libye");
        LABELS.put("ye", "Yémen");
        LABELS.put("ps", "Palestine");
        LABELS.put("sd", "Soudan");
        LABELS.put("mr", "Mauritanie");
        LABELS.put(ALL, "Tous les pays");
    }
}
