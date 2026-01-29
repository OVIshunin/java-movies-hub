package ru.practicum.moviehub.http;

import com.sun.net.httpserver.HttpExchange;
import com.google.gson.Gson;
import ru.practicum.moviehub.api.ErrorResponse;
import ru.practicum.moviehub.model.Movie;
import ru.practicum.moviehub.store.MoviesStore;

import java.io.IOException;
import java.time.Year;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

public class MoviesHandler extends BaseHttpHandler {
    private final MoviesStore store;
    private final Gson gson = new Gson();

    public MoviesHandler(MoviesStore store) {
        this.store = store;
    }

    @Override
    public void handle(HttpExchange ex) throws IOException {
        String method = ex.getRequestMethod();
        String path = ex.getRequestURI().getPath();
        String query = ex.getRequestURI().getQuery();

        try {
            switch (method) {
                case "GET" -> handleGet(ex, path, query);
                case "POST" -> handlePost(ex, path);
                case "DELETE" -> handleDelete(ex, path);
                default ->
                        sendError(ex, new ErrorResponse(405, "Method Not Allowed", List.of("Метод не поддерживается")));
            }
        } catch (Exception e) {
            sendError(ex, new ErrorResponse(500, "Internal Server Error", List.of(e.getMessage())));
        }
    }

    private void handleGet(HttpExchange ex, String path, String query) throws IOException {
        if (path.equals("/movies")) {
            if (query != null && query.startsWith("year=")) {
                try {
                    int year = Integer.parseInt(query.substring(5));
                    List<Movie> movies = store.findByYear(year);
                    sendJson(ex, 200, movies);
                } catch (NumberFormatException e) {
                    sendError(ex, new ErrorResponse(400, "Bad Request", List.of("Некорректный параметр запроса — 'year'")));
                }
            } else {
                List<Movie> movies = store.getAll();
                sendJson(ex, 200, movies);
            }
        } else if (path.matches("/movies/.+")) {
            try {
                long id = Long.parseLong(path.substring(8));
                Optional<Movie> movie = store.getById(id);
                if (movie.isPresent()) {
                    sendJson(ex, 200, movie.get());
                } else {
                    sendError(ex, new ErrorResponse(404, "Not Found", List.of("Фильм не найден")));
                }
            } catch (NumberFormatException e) {
                sendError(ex, new ErrorResponse(400, "Bad Request", List.of("Некорректный ID")));
            }
        } else {
            sendError(ex, new ErrorResponse(404, "Not Found", List.of("Путь не найден")));
        }
    }

    private void handlePost(HttpExchange ex, String path) throws IOException {
        if (!path.equals("/movies")) {
            sendError(ex, new ErrorResponse(404, "Not Found", List.of("Путь не найден")));
            return;
        }

        String contentType = ex.getRequestHeaders().getFirst("Content-Type");
        if (contentType == null || !contentType.equals("application/json")) {
            sendError(ex, new ErrorResponse(415, "Unsupported Media Type", List.of("Требуется Content-Type: application/json")));
            return;
        }

        String body = readBody(ex);
        Movie movie;
        try {
            movie = gson.fromJson(body, Movie.class);
        } catch (Exception e) {
            sendError(ex, new ErrorResponse(422, "Unprocessable Entity", List.of("Неверный формат JSON")));
            return;
        }

        List<String> errors = validateMovie(movie);
        if (!errors.isEmpty()) {
            sendError(ex, new ErrorResponse(422, "Unprocessable Entity", errors));
            return;
        }

        Movie savedMovie = store.add(movie);
        sendJson(ex, 201, savedMovie);
    }

    private void handleDelete(HttpExchange ex, String path) throws IOException {
        if (!path.matches("/movies/.+")) {
            sendError(ex, new ErrorResponse(404, "Not Found", List.of("Путь не найден")));
            return;
        }

        try {
            long id = Long.parseLong(path.substring(8));
            if (store.remove(id)) {
                ex.sendResponseHeaders(204, -1); // No Content
                ex.close();
            } else {
                sendError(ex, new ErrorResponse(404, "Not Found", List.of("Фильм не найден")));
            }
        } catch (NumberFormatException e) {
            sendError(ex, new ErrorResponse(400, "Bad Request", List.of("Некорректный ID")));
        }
    }

    private List<String> validateMovie(Movie movie) {
        List<String> errors = new ArrayList<>();

        if (movie.getTitle() == null || movie.getTitle().trim().isEmpty()) {
            errors.add("название не должно быть пустым");
        } else if (movie.getTitle().length() > 100) {
            errors.add("длина названия не должна превышать 100 символов");
        }

        int currentYear = Year.now().getValue();
        if (movie.getYear() < 1888 || movie.getYear() > currentYear + 1) {
            errors.add("год должен быть между 1888 и " + (currentYear + 1));
        }

        return errors;
    }

}

