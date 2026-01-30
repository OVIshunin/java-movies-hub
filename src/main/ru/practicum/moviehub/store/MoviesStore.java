package ru.practicum.moviehub.store;

import ru.practicum.moviehub.model.Movie;

import java.util.*;
import java.util.HashMap;
import java.util.stream.Collectors;

public class MoviesStore {
    private final Map<Long, Movie> movies = new HashMap<>();

    public Movie add(Movie movie) {
        movies.put(movie.getId(), movie);
        return movie;
    }

    public Optional<Movie> getById(long id) {
        return Optional.ofNullable(movies.get(id));
    }

    public List<Movie> getAll() {
        return new ArrayList<>(movies.values());
    }

    public boolean remove(long id) {
        return movies.remove(id) != null;
    }

    public List<Movie> findByYear(int year) {
        return movies.values().stream()
                .filter(movie -> movie.getYear() == year)
                .collect(Collectors.toList());
    }

    //очистка списка - для тестов
    public void clearMoviesList() {
        movies.clear();
    }

}