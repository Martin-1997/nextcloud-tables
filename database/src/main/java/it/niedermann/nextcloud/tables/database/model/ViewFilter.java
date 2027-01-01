package it.niedermann.nextcloud.tables.database.model;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.google.gson.JsonParseException;
import com.google.gson.JsonParser;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/// Converts filters of views. They are stored as received from the server, so conditions which are not supported by
/// this app are not lost as long as the filter is not changed.
public class ViewFilter {

    private ViewFilter() {
        throw new UnsupportedOperationException("Do not instantiate this util class");
    }

    /// @return groups of rules. A row has to match all rules of at least one group. Unsupported rules are omitted.
    @NonNull
    public static List<List<FilterRule>> parse(@Nullable String json) {
        final var groups = new ArrayList<List<FilterRule>>();
        if (json == null || json.isEmpty()) {
            return groups;
        }

        try {
            for (final var group : JsonParser.parseString(json).getAsJsonArray()) {
                final var rules = new ArrayList<FilterRule>();
                for (final var element : group.getAsJsonArray()) {
                    parseRule(element.getAsJsonObject()).ifPresent(rules::add);
                }
                if (!rules.isEmpty()) {
                    groups.add(rules);
                }
            }
            return groups;
        } catch (JsonParseException | IllegalStateException | UnsupportedOperationException | NumberFormatException e) {
            return new ArrayList<>();
        }
    }

    @NonNull
    private static Optional<FilterRule> parseRule(@NonNull JsonObject rule) {
        final var columnId = rule.get("columnId");
        final var operator = rule.get("operator");
        final var value = rule.get("value");

        if (columnId == null || operator == null || !operator.isJsonPrimitive()) {
            return Optional.empty();
        }

        return FilterOperator.findByRemoteId(operator.getAsString())
                .map(filterOperator -> new FilterRule(
                        columnId.getAsLong(),
                        filterOperator,
                        value == null || !value.isJsonPrimitive() ? "" : value.getAsString()));
    }

    /// @return whether [#parse(String)] omits conditions
    public static boolean hasUnsupportedRules(@Nullable String json) {
        final var supported = parse(json).stream().mapToInt(List::size).sum();
        try {
            int all = 0;
            for (final var group : parseGroups(json)) {
                all += group.getAsJsonArray().size();
            }
            return all != supported;
        } catch (JsonParseException | IllegalStateException e) {
            return true;
        }
    }

    /// @return filter which additionally requires all given rules. Conditions which are not supported by this app are kept.
    @NonNull
    public static String and(@Nullable String json, @NonNull List<FilterRule> rules) {
        final var additional = JsonParser.parseString(toJson(List.of(rules))).getAsJsonArray();
        final var groups = parseGroups(json);
        if (additional.isEmpty()) {
            return groups.toString();
        } else if (groups.isEmpty()) {
            return additional.toString();
        }
        groups.forEach(group -> group.getAsJsonArray().addAll(additional.get(0).getAsJsonArray().deepCopy()));
        return groups.toString();
    }

    /// @return groups with at least one rule
    @NonNull
    private static JsonArray parseGroups(@Nullable String json) {
        final var result = new JsonArray();
        if (json != null && !json.isEmpty()) {
            for (final var group : JsonParser.parseString(json).getAsJsonArray()) {
                if (!group.getAsJsonArray().isEmpty()) {
                    result.add(group);
                }
            }
        }
        return result;
    }

    @NonNull
    public static String toJson(@NonNull List<List<FilterRule>> groups) {
        final var result = new JsonArray();
        groups.stream().filter(group -> !group.isEmpty()).forEach(group -> {
            final var rules = new JsonArray();
            group.forEach(filterRule -> {
                final var rule = new JsonObject();
                rule.addProperty("columnId", filterRule.columnRemoteId());
                rule.addProperty("operator", filterRule.operator().remoteId);
                rule.addProperty("value", filterRule.value());
                rules.add(rule);
            });
            result.add(rules);
        });
        return result.toString();
    }
}
