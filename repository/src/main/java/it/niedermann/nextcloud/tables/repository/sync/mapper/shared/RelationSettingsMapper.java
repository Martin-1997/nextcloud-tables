package it.niedermann.nextcloud.tables.repository.sync.mapper.shared;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;

import java.util.Optional;

import it.niedermann.nextcloud.tables.database.entity.attributes.RelationAttributes;

/// Relations are described by the custom settings of a column
public class RelationSettingsMapper {

    private static final String RELATION_TYPE = "relationType";
    private static final String TARGET_ID = "targetId";
    private static final String LABEL_COLUMN = "labelColumn";

    private RelationSettingsMapper() {
        throw new UnsupportedOperationException("Do not instantiate this util class");
    }

    @NonNull
    public static JsonObject toCustomSettings(@NonNull RelationAttributes attributes) {
        final var result = new JsonObject();
        result.addProperty(RELATION_TYPE, attributes.relationTargetType());
        result.addProperty(TARGET_ID, attributes.relationTargetRemoteId());
        result.addProperty(LABEL_COLUMN, attributes.relationLabelColumnRemoteId());
        return result;
    }

    @NonNull
    public static RelationAttributes toAttributes(@Nullable JsonElement customSettings) {
        if (customSettings == null || !customSettings.isJsonObject()) {
            return new RelationAttributes();
        }

        final var settings = customSettings.getAsJsonObject();
        return new RelationAttributes(
                get(settings, RELATION_TYPE).map(JsonElement::getAsString).orElse(null),
                get(settings, TARGET_ID).map(JsonElement::getAsLong).orElse(null),
                get(settings, LABEL_COLUMN).map(JsonElement::getAsLong).orElse(null)
        );
    }

    @NonNull
    private static Optional<JsonElement> get(@NonNull JsonObject settings, @NonNull String key) {
        return Optional.ofNullable(settings.get(key))
                .filter(JsonElement::isJsonPrimitive)
                .filter(value -> !value.getAsString().isBlank());
    }
}
