package it.niedermann.nextcloud.tables.features.table.view.card;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import java.util.List;

import it.niedermann.nextcloud.tables.database.model.FullRow;

/// Displays a row if the view does not use the layout of a table
///
/// @param title       empty if the row has no title
/// @param imageFileId remote ID of a file whose preview should be displayed
public record Card(
        @NonNull FullRow row,
        @NonNull String title,
        @Nullable Long imageFileId,
        @NonNull List<Detail> details
) {
    /// @param label title of the column
    public record Detail(@NonNull String label, @NonNull String value) {
    }
}
