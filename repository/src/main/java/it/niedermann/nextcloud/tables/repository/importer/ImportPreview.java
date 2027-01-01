package it.niedermann.nextcloud.tables.repository.importer;

import androidx.annotation.NonNull;

import java.util.List;

/// @param rows the first rows of the file, each with one value for each column
public record ImportPreview(
        @NonNull List<ImportColumn> columns,
        @NonNull List<List<String>> rows
) {
    /// @return some values of the column at the given position, without empty ones
    @NonNull
    public List<String> getExamples(int column) {
        return rows.stream()
                .filter(row -> column < row.size())
                .map(row -> row.get(column))
                .filter(value -> !value.isBlank())
                .limit(3)
                .toList();
    }
}
