package it.niedermann.nextcloud.tables.repository.scheme;

import androidx.annotation.NonNull;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonNull;
import com.google.gson.JsonObject;

import java.util.List;
import java.util.Optional;
import java.util.stream.Stream;
import java.util.stream.StreamSupport;

/// What would happen to an existing table if a scheme gets applied
///
/// @param request     has to be sent for applying the changes
/// @param properties  whether the title, emoji or description of the table change
/// @param arrangement whether the order of the columns or the sorting change
public record SchemeChanges(
        @NonNull JsonObject request,
        @NonNull List<String> addedColumns,
        @NonNull List<String> modifiedColumns,
        @NonNull List<String> removedColumns,
        @NonNull List<String> addedViews,
        @NonNull List<String> modifiedViews,
        @NonNull List<String> removedViews,
        boolean properties,
        boolean arrangement
) {

    /// @param preview the response of the server
    @NonNull
    public static SchemeChanges of(@NonNull TableScheme scheme, @NonNull JsonObject preview) {
        final var columns = preview.getAsJsonObject("columns");
        final var views = preview.getAsJsonObject("views");
        final var columnOrder = getArrangement(scheme, preview, "columnOrder", "columnOrderChanges");
        final var sort = getArrangement(scheme, preview, "sort", "sortChanges");

        final var request = new JsonObject();
        for (final var property : List.of("title", "emoji", "description")) {
            request.add(property, scheme.json().get(property));
        }
        request.add("columns", columns);
        request.add("views", views);
        request.add("columnOrder", columnOrder);
        request.add("sort", sort);

        return new SchemeChanges(
                request,
                getTitles(columns, "addColumns"),
                getTitles(columns, "modifyColumns"),
                getTitles(columns, "removeColumns"),
                getTitles(views, "addViews"),
                getTitles(views, "modifyViews"),
                getTitles(views, "removeViews"),
                Stream.of("title", "emoji", "description").anyMatch(property -> isPropertyChanged(preview, property)),
                isArrangementChanged(preview, "columnOrderChanges", "order") || isArrangementChanged(preview, "sortChanges", "mode"));
    }

    public boolean isEmpty() {
        return !properties && !arrangement && Stream
                .of(addedColumns, modifiedColumns, removedColumns, addedViews, modifiedViews, removedViews)
                .allMatch(List::isEmpty);
    }

    /// The server describes the default as sorting by every column. Applying that would sort the table.
    @NonNull
    private static JsonArray getArrangement(@NonNull TableScheme scheme, @NonNull JsonObject preview, @NonNull String property, @NonNull String changes) {
        return scheme.json().getAsJsonArray(property).isEmpty()
                ? new JsonArray()
                : preview.getAsJsonObject(changes).getAsJsonArray("to");
    }

    private static boolean isPropertyChanged(@NonNull JsonObject preview, @NonNull String property) {
        final var change = preview.getAsJsonObject(property);
        return !getText(change.get("from")).equals(getText(change.get("to")));
    }

    private static boolean isArrangementChanged(@NonNull JsonObject preview, @NonNull String property, @NonNull String value) {
        final var change = preview.getAsJsonObject(property);
        return !getArrangement(change.getAsJsonArray("from"), value).equals(getArrangement(change.getAsJsonArray("to"), value));
    }

    @NonNull
    private static List<String> getArrangement(@NonNull JsonArray rules, @NonNull String value) {
        return StreamSupport.stream(rules.spliterator(), false)
                .map(JsonElement::getAsJsonObject)
                .map(rule -> getText(rule.get("columnUuid")) + ":" + getText(rule.get(value)))
                .toList();
    }

    /// PHP sends an empty object as array
    @NonNull
    private static List<String> getTitles(@NonNull JsonObject changes, @NonNull String property) {
        final var items = changes.get(property);
        final var stream = items.isJsonObject()
                ? items.getAsJsonObject().entrySet().stream().map(java.util.Map.Entry::getValue)
                : StreamSupport.stream(items.getAsJsonArray().spliterator(), false);
        return stream.map(SchemeChanges::getTitle).toList();
    }

    /// @param item a column, a view or a change of them
    @NonNull
    static String getTitle(@NonNull JsonElement item) {
        final var object = item.getAsJsonObject();
        return object.has("from") && object.has("to")
                ? getTitle(object.get("from"))
                : getText(object.get("title"));
    }

    @NonNull
    private static String getText(JsonElement element) {
        return Optional.ofNullable(element).filter(e -> !e.equals(JsonNull.INSTANCE)).map(JsonElement::getAsString).orElse("");
    }
}
