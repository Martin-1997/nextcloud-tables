package it.niedermann.nextcloud.tables.features.application;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import java.util.ArrayList;
import java.util.List;
import java.util.stream.Stream;

import it.niedermann.nextcloud.tables.database.entity.SavedView;
import it.niedermann.nextcloud.tables.database.entity.Table;
import it.niedermann.nextcloud.tables.database.model.ApplicationNode;

/// Locally available table or view
///
/// @param viewId           `null` if this is a table
/// @param managePermission required to add it to an application
public record ApplicationItem(
        @NonNull ApplicationNode node,
        @NonNull String title,
        @NonNull String emoji,
        long tableId,
        @Nullable Long viewId,
        boolean managePermission
) {

    /// @return everything which is known to the server
    @NonNull
    public static List<ApplicationItem> of(@NonNull List<Table> tables, @NonNull List<SavedView> views) {
        final var result = new ArrayList<ApplicationItem>();
        tables.stream()
                .filter(table -> table.getRemoteId() != null)
                .map(table -> new ApplicationItem(
                        new ApplicationNode(table.getRemoteId(), false, ApplicationNode.DEFAULT_PERMISSIONS),
                        table.getTitle(), table.getEmoji(), table.getId(), null, table.hasManagePermission()))
                .forEach(result::add);
        views.stream()
                .filter(view -> view.getRemoteId() != null)
                .map(view -> new ApplicationItem(
                        new ApplicationNode(view.getRemoteId(), true, ApplicationNode.DEFAULT_PERMISSIONS),
                        view.getTitle(), view.getEmoji(), view.getTableId(), view.getId(), view.hasManagePermission()))
                .forEach(result::add);
        return result;
    }

    /// @return accessible items in the order of the `nodes`
    @NonNull
    public static List<ApplicationItem> select(@NonNull List<ApplicationNode> nodes, @NonNull List<ApplicationItem> items) {
        return nodes.stream()
                .flatMap(node -> Stream.ofNullable(find(node, items)))
                .toList();
    }

    @Nullable
    public static ApplicationItem find(@NonNull ApplicationNode node, @NonNull List<ApplicationItem> items) {
        return items.stream().filter(item -> item.node().isSameNode(node)).findFirst().orElse(null);
    }
}
