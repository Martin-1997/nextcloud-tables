package it.niedermann.nextcloud.tables.remote.tablesImport;

import androidx.annotation.Nullable;

import com.google.gson.JsonElement;

import java.util.List;

public record ImportPreviewDto(
        @Nullable List<ImportPreviewColumnDto> columns,
        @Nullable List<List<JsonElement>> rows
) {
    /// @param id `null` if the table does not have a column with this title
    public record ImportPreviewColumnDto(
            @Nullable Long id,
            @Nullable String title,
            @Nullable String type,
            @Nullable String subtype
    ) {
    }
}
