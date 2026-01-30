package ru.practicum.moviehub.model;

public class Movie {


    private long id;
    private String title;
    private int year;

    // Конструктор
    public Movie(long id, String title, int year) {
        this.id = id;
        this.title = title;
        this.year = year;
    }

    public String getTitle() {
        return title;
    }

    public int getYear() {
        return year;
    }

    public long getId() {
        return id;
    }
}