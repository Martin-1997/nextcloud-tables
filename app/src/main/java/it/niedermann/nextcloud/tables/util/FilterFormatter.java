package it.niedermann.nextcloud.tables.util;

import androidx.annotation.StringRes;
import android.content.Context;

import androidx.annotation.NonNull;

import java.util.List;
import java.util.Objects;
import java.util.Optional;

import it.niedermann.nextcloud.tables.R;
import it.niedermann.nextcloud.tables.database.model.EDataType;
import it.niedermann.nextcloud.tables.database.model.FilterPlaceholder;
import it.niedermann.nextcloud.tables.database.model.FilterRule;
import it.niedermann.nextcloud.tables.database.model.FullColumn;
import it.niedermann.nextcloud.tables.database.model.SortRule;

/// Describes filters and sorting in the language of the user
public class FilterFormatter {

    private final Context context;

    public FilterFormatter(@NonNull Context context) {
        this.context = context;
    }

    @NonNull
    public String format(@NonNull SortRule rule, @NonNull List<FullColumn> columns) {
        return getTitle(rule.columnRemoteId(), columns) + (rule.descending() ? " ↓" : " ↑");
    }

    @NonNull
    public String format(@NonNull FilterRule rule, @NonNull List<FullColumn> columns) {
        final var condition = getTitle(rule.columnRemoteId(), columns) + " " + context.getString(rule.operator().label);
        return rule.operator().needsValue
                ? condition + " " + findColumn(rule.columnRemoteId(), columns)
                .map(column -> formatValue(rule.value(), column))
                .orElse(rule.value())
                : condition;
    }

    @NonNull
    public String formatValue(@NonNull String value, @NonNull FullColumn column) {
        return FilterPlaceholder.getItemId(value)
                .map(itemId -> getItemLabel(itemId, column))
                .or(() -> FilterPlaceholder.findByValue(value).map(placeholder -> switch (placeholder.parameter) {
                    case NONE -> context.getString(placeholder.label);
                    case DATE -> FilterPlaceholder.getParameter(value);
                    case NUMBER ->
                            context.getString(placeholder.label) + ": " + FilterPlaceholder.getParameter(value);
                }))
                .orElse(value);
    }

    @NonNull
    private String getItemLabel(long itemId, @NonNull FullColumn column) {
        if (column.getColumn().getDataType() == EDataType.RELATION) {
            return String.valueOf(CellValueFormatter.formatRelation(context, column, itemId));
        }

        return column.getSelectionOptions().stream()
                .filter(option -> Objects.equals(option.getRemoteId(), itemId))
                .map(option -> option.getLabel())
                .filter(Objects::nonNull)
                .findAny()
                .orElse(String.valueOf(itemId));
    }

    @NonNull
    public String getTitle(long columnRemoteId, @NonNull List<FullColumn> columns) {
        return findColumn(columnRemoteId, columns)
                .map(column -> column.getColumn().getTitle())
                .orElseGet(() -> context.getString(getMetaTitle(columnRemoteId)));
    }

    @StringRes
    private static int getMetaTitle(long columnRemoteId) {
        if (columnRemoteId == SortRule.META_ID) {
            return R.string.meta_id;
        } else if (columnRemoteId == SortRule.META_CREATED_BY) {
            return R.string.meta_created_by;
        } else if (columnRemoteId == SortRule.META_LAST_EDIT_BY) {
            return R.string.meta_last_edit_by;
        } else if (columnRemoteId == SortRule.META_CREATED_AT) {
            return R.string.meta_created_at;
        } else if (columnRemoteId == SortRule.META_LAST_EDIT_AT) {
            return R.string.meta_last_edit_at;
        }
        return R.string.unknown_column;
    }

    @NonNull
    private static Optional<FullColumn> findColumn(long columnRemoteId, @NonNull List<FullColumn> columns) {
        return columns.stream().filter(column -> Objects.equals(column.getColumn().getRemoteId(), columnRemoteId)).findAny();
    }
}
