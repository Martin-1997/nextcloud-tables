package it.niedermann.nextcloud.tables.repository.importer;

/// @param inBackground the server is still working and will send a notification, all counters are `0`
/// @param parsingErrors count of values which did not match the type of their column and have been left empty
/// @param errors       count of rows or columns which could not be imported
public record ImportResult(
        boolean inBackground,
        int createdColumns,
        int insertedRows,
        int updatedRows,
        int parsingErrors,
        int errors
) {
}
