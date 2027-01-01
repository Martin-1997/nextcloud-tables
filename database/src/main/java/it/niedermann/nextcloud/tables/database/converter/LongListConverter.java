package it.niedermann.nextcloud.tables.database.converter;

import androidx.annotation.Nullable;
import androidx.room.TypeConverter;

import com.google.gson.JsonArray;
import com.google.gson.JsonParser;

import java.util.ArrayList;
import java.util.List;

public class LongListConverter {

    @TypeConverter
    @Nullable
    public static List<Long> longListFromString(@Nullable String value) {
        if (value == null) {
            return null;
        }

        final var result = new ArrayList<Long>();
        JsonParser.parseString(value).getAsJsonArray().forEach(element -> result.add(element.getAsLong()));
        return result;
    }

    @TypeConverter
    @Nullable
    public static String longListToString(@Nullable List<Long> value) {
        if (value == null) {
            return null;
        }

        final var result = new JsonArray();
        value.forEach(result::add);
        return result.toString();
    }
}
