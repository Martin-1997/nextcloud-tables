package it.niedermann.nextcloud.tables.repository.importer;

import androidx.annotation.NonNull;

/// @param name     including its extension
/// @param mimeType for example `text/csv`
public record ImportFile(
        @NonNull String name,
        @NonNull String mimeType,
        @NonNull byte[] content
) {
    /// The whole file has to be kept in memory for handing it over to the Nextcloud Files app
    public static final int MAX_SIZE = 20 * 1024 * 1024;

    /// @return the name without its extension, for example to be used as title of a table
    @NonNull
    public String getTitle() {
        final var extension = name.lastIndexOf('.');
        return (extension > 0 ? name.substring(0, extension) : name).trim();
    }
}
