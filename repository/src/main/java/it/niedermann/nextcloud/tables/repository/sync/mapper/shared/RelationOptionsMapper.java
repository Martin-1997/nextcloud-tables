package it.niedermann.nextcloud.tables.repository.sync.mapper.shared;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import com.google.gson.JsonElement;

import java.util.Comparator;
import java.util.List;

import it.niedermann.nextcloud.tables.database.entity.RelationOption;

public class RelationOptionsMapper {

    private RelationOptionsMapper() {
        throw new UnsupportedOperationException("Do not instantiate this util class");
    }

    /// @param relations response for the whole table
    /// @return rows which can be linked by the given column
    @NonNull
    public static List<RelationOption> toOptions(@Nullable JsonElement relations, long columnId, long columnRemoteId) {
        if (relations == null || !relations.isJsonObject()) {
            return List.of();
        }

        final var options = relations.getAsJsonObject().get(String.valueOf(columnRemoteId));
        if (options == null || !options.isJsonObject()) {
            return List.of();
        }

        return options.getAsJsonObject().entrySet().stream()
                .map(entry -> new RelationOption(columnId, Long.parseLong(entry.getKey()), getLabel(entry.getValue())))
                .sorted(Comparator.comparingLong(RelationOption::getRowRemoteId))
                .toList();
    }

    @Nullable
    private static String getLabel(@NonNull JsonElement option) {
        final var label = option.isJsonObject() ? option.getAsJsonObject().get("label") : null;
        if (label == null || label.isJsonNull()) {
            return null;
        }
        return label.isJsonPrimitive() ? label.getAsString() : label.toString();
    }
}
