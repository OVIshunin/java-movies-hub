package ru.practicum.moviehub.api;

import com.sun.net.httpserver.HttpExchange;
import com.google.gson.JsonArray;
import com.google.gson.JsonObject;

import java.io.IOException;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;

public class ErrorResponse {
    private final int code;
    private final String error;
    private final List<String> details;

    public ErrorResponse(int code, String error, List<String> details) {
        this.code = code;
        this.error = error;
        this.details = details != null ? details : new ArrayList<>();
    }

    public void send(HttpExchange ex) throws IOException {
        JsonObject jsonObject = new JsonObject();
        jsonObject.addProperty("error", error);

        // Добавляем "details" только если список не пуст
        if (!details.isEmpty()) {
            JsonArray jsonArray = new JsonArray();
            for (String detail : details) {
                jsonArray.add(detail);
            }
            jsonObject.add("details", jsonArray);
        }

        String json = jsonObject.toString();

        byte[] jsonBytes = json.getBytes(StandardCharsets.UTF_8);

        ex.getResponseHeaders().set("Content-Type", "application/json; charset=UTF-8");
        ex.sendResponseHeaders(code, jsonBytes.length);

        try (OutputStream os = ex.getResponseBody()) {
            os.write(jsonBytes);
        }
    }

    public List<String> getDetails() {
        return details;
    }

    public String getError() {
        return error;
    }

}