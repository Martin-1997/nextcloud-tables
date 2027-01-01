package it.niedermann.nextcloud.tables.remote.tablesImport;

import androidx.annotation.Nullable;

/// @param async  `true` if the server imports a large file in background and sends a notification when it is done
/// @param result `null` if [#async]
public record ImportResponseDto(
        boolean async,
        @Nullable ImportResultDto result
) {
    public record ImportResultDto(
            int foundColumnsCount,
            int matchingColumnsCount,
            int createdColumnsCount,
            int insertedRowsCount,
            int updatedRowsCount,
            int errorsParsingCount,
            int errorsCount
    ) {
    }
}
