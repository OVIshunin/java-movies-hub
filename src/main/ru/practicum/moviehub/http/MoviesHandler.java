package ru.practicum.moviehub.http;

import com.sun.net.httpserver.HttpExchange;
import com.google.gson.Gson;
import ru.practicum.moviehub.api.ErrorResponse;
import ru.practicum.moviehub.model.Movie;
import ru.practicum.moviehub.store.MoviesStore;

import java.io.IOException;
import java.time.Year;
import java.util.*;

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
            //вызовем метод для обработки параметров запроса
            Map<String, String> queryParams = parseQuery(query);
            //проверяем наличие параметра - признак фильтрации по году
            if (queryParams.containsKey("year")) {
                try {
                    int year = Integer.parseInt(queryParams.get("year"));
                    List<Movie> movies = store.findByYear(year);
                    sendJson(ex, 200, movies);
                } catch (NumberFormatException e) {
                    sendError(ex, new ErrorResponse(400, "Bad Request", List.of("Некорректный параметр запроса — 'year'")));
                }
            } else {
                List<Movie> movies = store.getAll();
                sendJson(ex, 200, movies);
            }
        } else {
            //реализован отдельный метод для извлечения ID
            Optional<Long> idOpt = extractId(ex, path);
            if (!idOpt.isPresent()) {
                return;
            }

            long id = idOpt.get();
            Optional<Movie> movie = store.getById(id);
            if (movie.isPresent()) {
                sendJson(ex, 200, movie.get());
            } else {
                sendError(ex, new ErrorResponse(404, "Not Found", List.of("Фильм не найден")));
            }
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
        //реализован отдельный метод для извлечения ID
        Optional<Long> idOpt = extractId(ex, path);

        // Если ID нет, или это не число, или вообще не верный путь
        // для DELETE метода - выходим (ошибку отправили в extractId)
        if (!idOpt.isPresent()) {
            return;
        }

        //тут уже обработка только в зависимости от того, найден ли фильм по ID
        long id = idOpt.get();
        if (store.remove(id)) {
            ex.sendResponseHeaders(204, -1); // No Content
            ex.close();
        } else {
            sendError(ex, new ErrorResponse(404, "Not Found", List.of("Фильм не найден")));
        }
    }

    private Optional<Long> extractId(HttpExchange ex, String path) throws IOException {
        final String PREFIX = "/movies/";

        //Явно проверяем префикс /movies/
        if (!path.startsWith(PREFIX)) {
            sendError(ex, new ErrorResponse(404, "Not Found", List.of("Путь не найден")));
            return Optional.empty();
        }

        // Получаем часть после /movies/
        String idPart = path.substring(PREFIX.length());

        // Если после /movies/ ничего нет
        if (idPart.isEmpty()) {
            sendError(ex, new ErrorResponse(404, "Not Found", List.of("Путь не найден")));
            return Optional.empty();
        }

        // Пытаемся преобразовать в число
        try {
            long id = Long.parseLong(idPart);
            return Optional.of(id);
        } catch (NumberFormatException e) {
            sendError(ex, new ErrorResponse(400, "Bad Request", List.of("Некорректный ID")));
            return Optional.empty();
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

    //Вспомогательный метод, который разбивает строку параметров сначала на массив,
    //а затем на пары ключ-значение(если пары есть) - оттуда уже будем брать значение для года
    private Map<String, String> parseQuery(String query) {
        Map<String, String> params = new HashMap<>();
        if (query == null || query.isEmpty()) {
            return params;
        }

        String[] pairs = query.split("&");
        for (String pair : pairs) {
            if (pair.isEmpty()) continue;

            int eqIdx = pair.indexOf('=');
            if (eqIdx == -1) {
                // Если не-парный параметр, не ключ-значение
                params.put(pair, "");
            } else {
                String key = pair.substring(0, eqIdx);
                String value = pair.substring(eqIdx + 1);
                params.put(key, value);
            }
        }
        return params;
    }

}

