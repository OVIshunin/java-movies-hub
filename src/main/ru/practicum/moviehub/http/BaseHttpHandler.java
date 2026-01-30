package ru.practicum.moviehub.http;

import com.google.gson.Gson;
import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpHandler;
import ru.practicum.moviehub.api.ErrorResponse;

import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;

public abstract class BaseHttpHandler implements HttpHandler {

    protected static final String CT_JSON = "application/json; charset=UTF-8";
    protected final Gson gson = new Gson();

    protected void sendJson(HttpExchange ex, int status, Object data) throws IOException {
        String json = gson.toJson(data);
        ex.getResponseHeaders().set("Content-Type", CT_JSON);
        ex.sendResponseHeaders(status, json.length());

        try (OutputStream os = ex.getResponseBody()) {
            os.write(json.getBytes(StandardCharsets.UTF_8));
        }
        ex.close();
    }

    protected void sendError(HttpExchange ex, ErrorResponse error) throws IOException {
        error.send(ex);
    }

    protected String readBody(HttpExchange ex) throws IOException {
        InputStream is = ex.getRequestBody();
        StringBuilder body = new StringBuilder();
        int b;
        while ((b = is.read()) != -1) {
            body.append((char) b);
        }
        return body.toString();
    }
}