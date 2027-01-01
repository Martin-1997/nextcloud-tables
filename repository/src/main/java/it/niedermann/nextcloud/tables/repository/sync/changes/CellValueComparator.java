package it.niedermann.nextcloud.tables.repository.sync.changes;

import static java.util.stream.Collectors.joining;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonParser;

import java.util.stream.StreamSupport;

import it.niedermann.nextcloud.tables.database.model.EDataType;
import it.niedermann.nextcloud.tables.database.model.FullColumn;
import it.niedermann.nextcloud.tables.database.model.FullData;
import it.niedermann.nextcloud.tables.database.model.TablesVersion;
import it.niedermann.nextcloud.tables.repository.sync.mapper.tablesV1.TypeRemoteV1MapperServiceRegistry;

/// Brings local and remote cell values into the same textual form to be able to compare them.
public class CellValueComparator {

    private final TypeRemoteV1MapperServiceRegistry registry = new TypeRemoteV1MapperServiceRegistry();

    /// @param fullData `null` if the cell is not present at all, which is treated like an empty cell
    /// @return `null` for empty values
    @Nullable
    public String toComparable(@Nullable FullData fullData,
                               @NonNull EDataType dataType,
                               @NonNull TablesVersion version) {
        if (fullData == null) {
            return null;
        }

        final var remoteValue = registry.getService(dataType).toRemoteValue(fullData, dataType, version);

        if (isEmpty(remoteValue)) {
            return null;
        }

        if (remoteValue.isJsonArray()) {
            // The database does not guarantee any order
            return StreamSupport.stream(remoteValue.getAsJsonArray().spliterator(), false)
                    .map(JsonElement::toString)
                    .sorted()
                    .collect(joining(",", "[", "]"));
        }

        if (dataType == EDataType.TEXT_LINK) {
            // Providers that are not available on this device are not stored, so they can not be compared.
            final var link = JsonParser.parseString(remoteValue.getAsString()).getAsJsonObject();
            link.remove("providerId");
            return link.toString();
        }

        return remoteValue.toString();
    }

    /// @param remoteValue raw value as sent by the server
    @Nullable
    public String toComparable(long accountId,
                               @Nullable JsonElement remoteValue,
                               @NonNull FullColumn fullColumn,
                               @NonNull TablesVersion version) {
        return toComparable(
                toFullData(accountId, remoteValue, fullColumn, version),
                fullColumn.getColumn().getDataType(),
                version);
    }

    /// @param remoteValue raw value as sent by the server
    @NonNull
    public FullData toFullData(long accountId,
                               @Nullable JsonElement remoteValue,
                               @NonNull FullColumn fullColumn,
                               @NonNull TablesVersion version) {
        return registry
                .getService(fullColumn.getColumn().getDataType())
                .toFullData(accountId, remoteValue, fullColumn, version);
    }

    /// @return value as it has to be sent to the server
    @NonNull
    public JsonElement toRemoteValue(@NonNull FullData fullData,
                                     @NonNull EDataType dataType,
                                     @NonNull TablesVersion version) {
        return registry.getService(dataType).toRemoteValue(fullData, dataType, version);
    }

    private boolean isEmpty(@NonNull JsonElement value) {
        return value.isJsonNull()
                || (value instanceof JsonArray array && array.isEmpty())
                || (value.isJsonPrimitive() && value.getAsString().isEmpty());
    }
}
