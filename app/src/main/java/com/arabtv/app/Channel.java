package com.arabtv.app;

/** Une chaîne TV : nom, URL du flux, pays et en-têtes HTTP éventuels. */
public final class Channel {
    public final String name;
    public final String url;
    public final String country;
    public final String referrer;   // peut être null
    public final String userAgent;  // peut être null

    public Channel(String name, String url, String country, String referrer, String userAgent) {
        this.name = name;
        this.url = url;
        this.country = country;
        this.referrer = referrer;
        this.userAgent = userAgent;
    }

    @Override
    public String toString() {
        return name;
    }
}
