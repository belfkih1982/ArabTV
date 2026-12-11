package com.arabtv.app;

import java.util.LinkedHashMap;
import java.util.Map;

/** Pays arabes proposés (le Maroc en premier). Clé = code pays de la playlist. */
public final class Countries {
    private Countries() {}

    public static final String ALL = "all";

    public static final Map<String, String> LABELS = new LinkedHashMap<>();

    static {
        LABELS.put("ma", "Maroc");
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
