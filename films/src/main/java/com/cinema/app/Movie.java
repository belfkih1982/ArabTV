package com.cinema.app;

/** Un film du catalogue. */
public final class Movie {
    public final String id;
    public final String title;
    public final String year;
    public final String description;

    public Movie(String id, String title, String year, String description) {
        this.id = id;
        this.title = title;
        this.year = year;
        this.description = description;
    }

    @Override
    public String toString() {
        return title;
    }
}
