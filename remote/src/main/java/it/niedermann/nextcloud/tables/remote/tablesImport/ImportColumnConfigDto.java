package it.niedermann.nextcloud.tables.remote.tablesImport;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import java.util.List;

/// Describes what to do with one column of the file
public record ImportColumnConfigDto(
        @NonNull String action,
        @Nullable ExistingColumnDto existColumn,
        @Nullable String title,
        @Nullable String type,
        @Nullable String subtype,
        @Nullable Boolean mandatory,
        @Nullable List<Long> selectedViewIds
) {

    @NonNull
    public static ImportColumnConfigDto ignore() {
        return new ImportColumnConfigDto("ignore", null, null, null, null, null, null);
    }

    /// @param title is used by the server to find the column
    @NonNull
    public static ImportColumnConfigDto existing(long remoteId, @NonNull String title) {
        return new ImportColumnConfigDto("exist", new ExistingColumnDto(remoteId, title), null, null, null, null, null);
    }

    @NonNull
    public static ImportColumnConfigDto create(@NonNull String title, @NonNull String type, @NonNull String subtype) {
        return new ImportColumnConfigDto("new", null, title, type, subtype, false, List.of());
    }

    public record ExistingColumnDto(long id, @NonNull String label) {
    }
}
