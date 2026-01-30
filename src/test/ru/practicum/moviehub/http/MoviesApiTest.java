package ru.practicum.moviehub.http;

import org.junit.jupiter.api.*;
import ru.practicum.moviehub.api.ErrorResponse;
import ru.practicum.moviehub.store.MoviesStore;
import ru.practicum.moviehub.model.Movie;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.time.Year;
import java.util.List;
import com.google.gson.Gson;

import static org.junit.jupiter.api.Assertions.*;

public class MoviesApiTest {

    private static final String BASE = "http://localhost:8080";
    private static MoviesServer server;
    private static HttpClient client;
    private static Gson gson = new Gson();

    @BeforeAll
    static void beforeAll() {
        server = new MoviesServer(new MoviesStore(), 8080);
        server.start();

        client = HttpClient.newBuilder()
                .connectTimeout(Duration.ofSeconds(2))
                .build();
    }

    @AfterAll
    static void afterAll() {
        server.stop();
    }

    @BeforeEach
    void beforeEach() {
        //по рекомендации из ТЗ - чистим список перед каждым тестом
        server.clearMoviesList();
    }

    //GET

    @Test
    void getMovies_whenEmpty() throws Exception {
        HttpRequest req = HttpRequest.newBuilder()
                .uri(URI.create(BASE + "/movies"))
                .GET()
                .build();

        HttpResponse<String> resp = client.send(req, HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));

        assertEquals(200, resp.statusCode(), "GET /movies должен вернуть 200");
        assertContentTypeJsonUtf8(resp);
        assertEquals("[]", resp.body().trim(), "Ожидается пустой JSON-массив");
    }

    @Test
    void getMovies_withFilms() throws Exception {
        // Добавляем фильм
        Movie movie = new Movie(1L, "Inception", 2010);
        String json = new Gson().toJson(movie);
        HttpRequest postReq = HttpRequest.newBuilder()
                .uri(URI.create(BASE + "/movies"))
                .POST(HttpRequest.BodyPublishers.ofString(json))
                .header("Content-Type", "application/json")
                .build();
        client.send(postReq, HttpResponse.BodyHandlers.discarding());

        // Получаем список
        HttpRequest getReq = HttpRequest.newBuilder()
                .uri(URI.create(BASE + "/movies"))
                .GET()
                .build();
        HttpResponse<String> resp = client.send(getReq, HttpResponse.BodyHandlers.ofString());

        assertEquals(200, resp.statusCode());
        assertContentTypeJsonUtf8(resp);

        List<Movie> movies = new Gson().fromJson(
                resp.body(),
                new ListOfMoviesTypeToken().getType()
        );

        assertEquals(1, movies.size());
        assertEquals("Inception", movies.get(0).getTitle());
        assertEquals(2010, movies.get(0).getYear());
    }

    //POST

    @Test
    void postMovie_validData() throws Exception {
        Movie movie = new Movie(456, "Interstellar", 2014);
        String json = new Gson().toJson(movie);

        HttpRequest req = HttpRequest.newBuilder()
                .uri(URI.create(BASE + "/movies"))
                .POST(HttpRequest.BodyPublishers.ofString(json))
                .header("Content-Type", "application/json")
                .build();

        HttpResponse<String> resp = client.send(req, HttpResponse.BodyHandlers.ofString());

        assertEquals(201, resp.statusCode(), "POST должен вернуть 201 Created");
        assertContentTypeJsonUtf8(resp);

        Movie createdMovie = new Gson().fromJson(
                resp.body(),
                Movie.class);

        assertEquals("Interstellar", createdMovie.getTitle());
        assertEquals(2014, createdMovie.getYear());
        assertNotNull(createdMovie.getId());
    }

    @Test
    void postMovie_emptyTitle() throws Exception {
        Movie movie = new Movie(2, "", 2020);
        String json = gson.toJson(movie);

        HttpRequest req = HttpRequest.newBuilder()
                .uri(URI.create(BASE + "/movies"))
                .POST(HttpRequest.BodyPublishers.ofString(json))
                .header("Content-Type", "application/json")
                .build();

        HttpResponse<String> resp = client.send(req, HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));

        assertEquals(422, resp.statusCode());
        assertContentTypeJsonUtf8(resp);
        ErrorResponse error = new Gson().fromJson(resp.body(), ErrorResponse.class);
        assertEquals("Unprocessable Entity", error.getError());
        assertEquals(List.of("название не должно быть пустым"), error.getDetails());
     }

    @Test
    void postMovie_longTitle() throws Exception {
        String longTitle = "A".repeat(101); // 101 символ
        Movie movie = new Movie(3, longTitle, 2020);
        String json = gson.toJson(movie);

        HttpRequest req = HttpRequest.newBuilder()
                .uri(URI.create(BASE + "/movies"))
                .POST(HttpRequest.BodyPublishers.ofString(json))
                .header("Content-Type", "application/json")
                .build();

        HttpResponse<String> resp = client.send(req, HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));

        assertEquals(422, resp.statusCode());
        assertContentTypeJsonUtf8(resp);
        ErrorResponse error = new Gson().fromJson(resp.body(), ErrorResponse.class);
        assertEquals("Unprocessable Entity", error.getError());
        assertEquals(List.of("длина названия не должна превышать 100 символов"), error.getDetails());
    }

    @Test
    void postMovie_invalidYear() throws Exception {
        int invalidYear = 1800; // < 1888
        Movie movie = new Movie(4, "Old Film", invalidYear);
        String json = gson.toJson(movie);

        HttpRequest req = HttpRequest.newBuilder()
                .uri(URI.create(BASE + "/movies"))
                .POST(HttpRequest.BodyPublishers.ofString(json))
                .header("Content-Type", "application/json")
                .build();

        HttpResponse<String> resp = client.send(req, HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));

        assertEquals(422, resp.statusCode());
        assertContentTypeJsonUtf8(resp);
        ErrorResponse error = new Gson().fromJson(resp.body(), ErrorResponse.class);
        assertEquals("Unprocessable Entity", error.getError());
        assertEquals(List.of("год должен быть между 1888 и " + (Year.now().getValue() + 1)),
                error.getDetails());

    }

    @Test
    void postMovie_wrongContentType() throws Exception {
        HttpRequest req = HttpRequest.newBuilder()
                .uri(URI.create(BASE + "/movies"))
                .POST(HttpRequest.BodyPublishers.noBody())
                .header("Content-Type", "text/plain")
                .build();

        HttpResponse<String> resp = client.send(req, HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));

        assertEquals(415, resp.statusCode());
        assertContentTypeJsonUtf8(resp);
        ErrorResponse error = new Gson().fromJson(resp.body(), ErrorResponse.class);
        assertEquals("Unsupported Media Type", error.getError());
        assertEquals(List.of("Требуется Content-Type: application/json"), error.getDetails());
    }

    @Test
    void postMovie_invalidJson() throws Exception {
        HttpRequest req = HttpRequest.newBuilder()
                .uri(URI.create(BASE + "/movies"))
                .POST(HttpRequest.BodyPublishers.ofString("{invalid json}"))
                .header("Content-Type", "application/json")
                .build();

        HttpResponse<String> resp = client.send(req, HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));

        assertEquals(422, resp.statusCode());
        assertContentTypeJsonUtf8(resp);

        ErrorResponse error = new Gson().fromJson(resp.body(), ErrorResponse.class);
        assertEquals("Unprocessable Entity", error.getError());
        assertEquals(List.of("Неверный формат JSON"), error.getDetails());
    }

    //GET /movies/{id}

    @Test
    void getMovie_byExistingId() throws Exception {
        // Добавляем фильм
        Movie movie = new Movie(999L, "The Matrix", 1999);
        String json = new Gson().toJson(movie);
        HttpRequest postReq = HttpRequest.newBuilder()
                .uri(URI.create(BASE + "/movies"))
                .POST(HttpRequest.BodyPublishers.ofString(json))
                .header("Content-Type", "application/json")
                .build();
        client.send(postReq, HttpResponse.BodyHandlers.discarding());

        // Получаем фильм по ID
        HttpRequest getReq = HttpRequest.newBuilder()
                .uri(URI.create(BASE + "/movies/999"))
                .GET()
                .build();

        HttpResponse<String> resp = client.send(getReq, HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));

        assertEquals(200, resp.statusCode());
        assertContentTypeJsonUtf8(resp);

        Movie retrievedMovie = new Gson().fromJson(resp.body(), Movie.class);

        assertEquals(999L, retrievedMovie.getId());
        assertEquals("The Matrix", retrievedMovie.getTitle());
        assertEquals(1999, retrievedMovie.getYear());
    }

    @Test
    void getMovie_byNonExistingId() throws Exception {
        HttpRequest req = HttpRequest.newBuilder()
                .uri(URI.create(BASE + "/movies/999999"))
                .GET()
                .build();

        HttpResponse<String> resp = client.send(req, HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));

        assertEquals(404, resp.statusCode());

        ErrorResponse error = new Gson().fromJson(resp.body(), ErrorResponse.class);

        assertContentTypeJsonUtf8(resp);
        assertEquals("Not Found", error.getError());
        assertEquals(List.of("Фильм не найден"), error.getDetails());
    }

    @Test
    void getMovie_byInvalidIdFormat() throws Exception {
        HttpRequest req = HttpRequest.newBuilder()
                .uri(URI.create(BASE + "/movies/abc"))
                .GET()
                .build();

        HttpResponse<String> resp = client.send(req, HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));

        assertEquals(400, resp.statusCode());
        assertContentTypeJsonUtf8(resp);

        ErrorResponse error = new Gson().fromJson(resp.body(), ErrorResponse.class);

        assertEquals("Bad Request", error.getError());
        assertEquals(List.of("Некорректный ID"), error.getDetails());

    }

    //DELETE

    @Test
    void deleteMovie_byExistingId() throws Exception {
        // Добавляем фильм
        Movie movie = new Movie(888L, "Inception", 2010);
        String json = gson.toJson(movie);
        HttpRequest postReq = HttpRequest.newBuilder()
                .uri(URI.create(BASE + "/movies"))
                .POST(HttpRequest.BodyPublishers.ofString(json))
                .header("Content-Type", "application/json")
                .build();
        client.send(postReq, HttpResponse.BodyHandlers.discarding());


        // Удаляем фильм
        HttpRequest deleteReq = HttpRequest.newBuilder()
                .uri(URI.create(BASE + "/movies/888"))
                .DELETE()
                .build();

        HttpResponse<String> resp = client.send(deleteReq, HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));


        assertEquals(204, resp.statusCode());
        assertEquals("", resp.body().trim()); // No Content
    }

    @Test
    void deleteMovie_byNonExistingId() throws Exception {
        HttpRequest req = HttpRequest.newBuilder()
                .uri(URI.create(BASE + "/movies/999999"))
                .DELETE()
                .build();

        HttpResponse<String> resp = client.send(req, HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));

        assertEquals(404, resp.statusCode());
        assertContentTypeJsonUtf8(resp);

        ErrorResponse error = new Gson().fromJson(resp.body(), ErrorResponse.class);

        assertEquals("Not Found", error.getError());
        assertEquals(List.of("Фильм не найден"), error.getDetails());
     }

    @Test
    void deleteMovie_byInvalidIdFormat() throws Exception {
        HttpRequest req = HttpRequest.newBuilder()
                .uri(URI.create(BASE + "/movies/xyz"))
                .DELETE()
                .build();

        HttpResponse<String> resp = client.send(req, HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));
        assertEquals(400, resp.statusCode());
        assertContentTypeJsonUtf8(resp);

        ErrorResponse error = new Gson().fromJson(resp.body(), ErrorResponse.class);

        assertEquals("Bad Request", error.getError());
        assertEquals(List.of("Некорректный ID"), error.getDetails());

    }

    //GET /movies?year

    @Test
    void getMovies_byValidYear() throws Exception {
        // Добавляем фильмы
        Movie m1 = new Movie(1001, "Movie 2020", 2020);
        Movie m2 = new Movie(1002, "Another 2020", 2020);
        for (Movie movie : List.of(m1, m2)) {
            String json = new Gson().toJson(movie);
            HttpRequest postReq = HttpRequest.newBuilder()
                    .uri(URI.create(BASE + "/movies"))
                    .POST(HttpRequest.BodyPublishers.ofString(json))
                    .header("Content-Type", "application/json")
                    .build();
            client.send(postReq, HttpResponse.BodyHandlers.discarding());
        }

        HttpRequest req = HttpRequest.newBuilder()
                .uri(URI.create(BASE + "/movies?year=2020"))
                .GET()
                .build();
        HttpResponse<String> resp = client.send(req, HttpResponse.BodyHandlers.ofString());

        assertEquals(200, resp.statusCode());
        assertContentTypeJsonUtf8(resp);

        List<Movie> filteredMovies = new Gson().fromJson(
                resp.body(),
                new ListOfMoviesTypeToken().getType()
        );

        assertEquals(2, filteredMovies.size());
        assertTrue(filteredMovies.stream()
                .allMatch(m -> m.getYear() == 2020)
        );
    }

    @Test
    void getMovies_byInvalidYearParam() throws Exception {
        HttpRequest req = HttpRequest.newBuilder()
                .uri(URI.create(BASE + "/movies?year=abc"))
                .GET()
                .build();

        HttpResponse<String> resp = client.send(req, HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));

        assertEquals(400, resp.statusCode());
        assertContentTypeJsonUtf8(resp);

        ErrorResponse error = new Gson().fromJson(resp.body(), ErrorResponse.class);

        assertEquals("Bad Request", error.getError());
        assertEquals(List.of("Некорректный параметр запроса — 'year'"), error.getDetails());

    }

    //Общие проверки

    @Test
    void unsupportedMethod() throws Exception {
        HttpRequest req = HttpRequest.newBuilder()
                .uri(URI.create(BASE + "/movies"))
                .PUT(HttpRequest.BodyPublishers.noBody()) // PUT не поддерживается
                .build();

        HttpResponse<String> resp = client.send(req, HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));

        assertEquals(405, resp.statusCode());
        assertContentTypeJsonUtf8(resp);

        ErrorResponse error = new Gson().fromJson(resp.body(), ErrorResponse.class);
        assertEquals("Method Not Allowed", error.getError());
    }

    // Вспомогательный метод для проверки Content-Type
    private void assertContentTypeJsonUtf8(HttpResponse<String> resp) {
        String contentType = resp.headers().firstValue("Content-Type")
                .orElse("");
        assertTrue(contentType.contains("application/json"),
                "Content-Type должен содержать application/json");
        assertTrue(contentType.contains("charset=UTF-8"),
                "Content-Type должен указывать charset=UTF-8");
    }
}