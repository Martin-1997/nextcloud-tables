package it.niedermann.nextcloud.tables.repository.importer;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import it.niedermann.nextcloud.tables.database.model.EDataType;

/// A column of the file
///
/// @param dataType         of the existing column, otherwise a guess of the server
/// @param existingRemoteId the column of the table with the same title, `null` if there is none
public record ImportColumn(
        @NonNull String title,
        @NonNull EDataType dataType,
        @Nullable Long existingRemoteId
) {
}
