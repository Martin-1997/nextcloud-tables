package it.niedermann.nextcloud.tables.repository.scheme;

import androidx.annotation.NonNull;

import com.google.gson.GsonBuilder;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParseException;
import com.google.gson.JsonParser;

import java.util.List;
import java.util.stream.StreamSupport;

/// The title, columns and views of a table without its rows
public record TableScheme(@NonNull JsonObject json) {

    public static final String MIME_TYPE = "application/json";

    /// @throws InvalidSchemeException if this is not a scheme of a table
    @NonNull
    public static TableScheme parse(@NonNull String content) {
        try {
            final var json = JsonParser.parseString(content).getAsJsonObject();
            if (!json.get("title").isJsonPrimitive()
                    || !json.get("columns").isJsonArray()
                    || !StreamSupport.stream(json.getAsJsonArray("columns").spliterator(), false).allMatch(JsonElement::isJsonObject)) {
                throw new InvalidSchemeException();
            }

            // Not part of older schemes, but required by the server
            for (final var property : List.of("views", "columnOrder", "sort")) {
                if (!json.has(property) || !json.get(property).isJsonArray()) {
                    json.add(property, new JsonArray());
                }
            }
            for (final var property : List.of("emoji", "description")) {
                if (!json.has(property) || json.get(property).isJsonNull()) {
                    json.addProperty(property, "");
                }
            }
            return new TableScheme(json);
        } catch (JsonParseException | IllegalStateException | NullPointerException e) {
            throw new InvalidSchemeException();
        }
    }

    @NonNull
    public String getTitle() {
        return json.get("title").getAsString();
    }

    @NonNull
    public List<String> getColumns() {
        return getTitles("columns");
    }

    @NonNull
    public List<String> getViews() {
        return getTitles("views");
    }

    @NonNull
    private List<String> getTitles(@NonNull String property) {
        return StreamSupport.stream(json.getAsJsonArray(property).spliterator(), false)
                .map(SchemeChanges::getTitle)
                .toList();
    }

    /// @return the content of a file which can be read by this app and the web app
    @NonNull
    public String toFileContent() {
        return new GsonBuilder().setPrettyPrinting().serializeNulls().disableHtmlEscaping().create().toJson(json);
    }

    public static class InvalidSchemeException extends RuntimeException {
    }
}
