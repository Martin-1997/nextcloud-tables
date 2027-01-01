package it.niedermann.nextcloud.tables.repository.importer;

import androidx.annotation.NonNull;

import java.util.List;

import it.niedermann.nextcloud.tables.database.model.EDataType;

/// Defines where the values of one column of the file belong to
public sealed interface ColumnMapping {

    /// Types which can be created without any further settings
    List<EDataType> TYPES_FOR_NEW_COLUMNS = List.of(
            EDataType.TEXT_LINE,
            EDataType.NUMBER,
            EDataType.DATETIME,
            EDataType.DATETIME_DATE,
            EDataType.DATETIME_TIME,
            EDataType.SELECTION_CHECK);

    record Ignore() implements ColumnMapping {
    }

    record Existing(long remoteId, @NonNull String title) implements ColumnMapping {
    }

    record Create(@NonNull String title, @NonNull EDataType dataType) implements ColumnMapping {
    }

    /// @param canCreateColumns whether the user is allowed to change the structure of the table
    /// @return the mapping which is most likely wanted
    @NonNull
    static ColumnMapping suggest(@NonNull ImportColumn column, boolean canCreateColumns) {
        if (column.existingRemoteId() != null) {
            return new Existing(column.existingRemoteId(), column.title());
        }

        return canCreateColumns
                ? new Create(column.title(), TYPES_FOR_NEW_COLUMNS.contains(column.dataType()) ? column.dataType() : EDataType.TEXT_LINE)
                : new Ignore();
    }

    /// @return whether multiple columns of the file would be written to the same column of the table
    static boolean hasDuplicates(@NonNull List<ColumnMapping> mappings) {
        final var remoteIds = mappings.stream()
                .filter(Existing.class::isInstance)
                .map(mapping -> ((Existing) mapping).remoteId())
                .toList();
        return remoteIds.stream().distinct().count() != remoteIds.size();
    }
}
