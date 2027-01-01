package it.niedermann.nextcloud.tables.database.converter;

import androidx.annotation.Nullable;
import androidx.room.TypeConverter;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;

import java.util.ArrayList;
import java.util.List;

import it.niedermann.nextcloud.tables.database.model.SortRule;

public class SortRulesConverter {

    private static final String KEY_COLUMN = "columnId";
    private static final String KEY_DESCENDING = "descending";

    @TypeConverter
    @Nullable
    public static List<SortRule> sortRulesFromString(@Nullable String value) {
        if (value == null) {
            return null;
        }

        final var result = new ArrayList<SortRule>();
        for (final var element : JsonParser.parseString(value).getAsJsonArray()) {
            final var rule = element.getAsJsonObject();
            result.add(new SortRule(rule.get(KEY_COLUMN).getAsLong(), rule.get(KEY_DESCENDING).getAsBoolean()));
        }
        return result;
    }

    @TypeConverter
    @Nullable
    public static String sortRulesToString(@Nullable List<SortRule> value) {
        if (value == null) {
            return null;
        }

        final var result = new JsonArray();
        for (final var sortRule : value) {
            final var rule = new JsonObject();
            rule.addProperty(KEY_COLUMN, sortRule.columnRemoteId());
            rule.addProperty(KEY_DESCENDING, sortRule.descending());
            result.add(rule);
        }
        return result.toString();
    }
}
