package it.niedermann.nextcloud.tables.database.converter;

import androidx.annotation.Nullable;
import androidx.room.TypeConverter;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;

import java.util.ArrayList;
import java.util.List;

import it.niedermann.nextcloud.tables.database.model.ViewColumn;

public class ViewColumnsConverter {

    private static final String KEY_COLUMN = "columnId";
    private static final String KEY_READONLY = "readonly";
    private static final String KEY_MANDATORY = "mandatory";

    @TypeConverter
    @Nullable
    public static List<ViewColumn> viewColumnsFromString(@Nullable String value) {
        if (value == null) {
            return null;
        }

        final var result = new ArrayList<ViewColumn>();
        for (final var element : JsonParser.parseString(value).getAsJsonArray()) {
            final var column = element.getAsJsonObject();
            result.add(new ViewColumn(
                    column.get(KEY_COLUMN).getAsLong(),
                    column.get(KEY_READONLY).getAsBoolean(),
                    column.get(KEY_MANDATORY).getAsBoolean()));
        }
        return result;
    }

    @TypeConverter
    @Nullable
    public static String viewColumnsToString(@Nullable List<ViewColumn> value) {
        if (value == null) {
            return null;
        }

        final var result = new JsonArray();
        for (final var viewColumn : value) {
            final var column = new JsonObject();
            column.addProperty(KEY_COLUMN, viewColumn.columnRemoteId());
            column.addProperty(KEY_READONLY, viewColumn.readonly());
            column.addProperty(KEY_MANDATORY, viewColumn.mandatory());
            result.add(column);
        }
        return result.toString();
    }
}
