package it.niedermann.nextcloud.tables.repository.query;

import static java.util.Comparator.naturalOrder;
import static java.util.Comparator.nullsFirst;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import java.text.Collator;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.function.Function;
import java.util.stream.Collectors;

import it.niedermann.nextcloud.tables.database.entity.LinkValue;
import it.niedermann.nextcloud.tables.database.entity.SelectionOption;
import it.niedermann.nextcloud.tables.database.entity.UserGroup;
import it.niedermann.nextcloud.tables.database.model.FullColumn;
import it.niedermann.nextcloud.tables.database.model.FullData;
import it.niedermann.nextcloud.tables.database.model.FullRow;
import it.niedermann.nextcloud.tables.database.model.LinkValueWithProviderId;
import it.niedermann.nextcloud.tables.database.model.SortRule;
import it.niedermann.nextcloud.tables.database.model.Value;

/// Sorts rows by their values. Empty values are the smallest ones, like in the web app.
public class RowSorter {

    private final Collator collator;

    public RowSorter() {
        this(Collator.getInstance());
    }

    RowSorter(@NonNull Collator collator) {
        this.collator = collator;
    }

    /// Rows which are equal according to all rules keep their order. Rules for unknown columns are ignored.
    @NonNull
    public List<FullRow> sort(@NonNull List<FullRow> rows,
                              @NonNull List<FullColumn> columns,
                              @Nullable List<SortRule> sortRules) {
        final var comparator = Optional.ofNullable(sortRules).orElseGet(Collections::emptyList).stream()
                .map(rule -> Optional.ofNullable(getComparator(columns, rule.columnRemoteId()))
                        .map(c -> rule.descending() ? c.reversed() : c)
                        .orElse(null))
                .filter(Objects::nonNull)
                .reduce(Comparator::thenComparing);

        final var result = new ArrayList<>(rows);
        comparator.ifPresent(result::sort);
        return result;
    }

    @Nullable
    private Comparator<FullRow> getComparator(@NonNull List<FullColumn> columns, long columnRemoteId) {
        if (columnRemoteId == SortRule.META_ID) {
            // Rows without remote ID are the newest ones
            return Comparator.comparing(row -> row.getRow().getRemoteId(), Comparator.nullsLast(naturalOrder()));
        } else if (columnRemoteId == SortRule.META_CREATED_BY) {
            return byText(row -> row.getRow().getCreatedBy());
        } else if (columnRemoteId == SortRule.META_LAST_EDIT_BY) {
            return byText(row -> row.getRow().getLastEditBy());
        } else if (columnRemoteId == SortRule.META_CREATED_AT) {
            return byValue(row -> row.getRow().getCreatedAt());
        } else if (columnRemoteId == SortRule.META_LAST_EDIT_AT) {
            return byValue(row -> row.getRow().getLastEditAt());
        }

        return columns.stream()
                .filter(fullColumn -> Objects.equals(fullColumn.getColumn().getRemoteId(), columnRemoteId))
                .findAny()
                .map(this::getComparator)
                .orElse(null);
    }

    @NonNull
    private Comparator<FullRow> getComparator(@NonNull FullColumn fullColumn) {
        final var column = fullColumn.getColumn();
        return switch (column.getDataType()) {
            case NUMBER, NUMBER_PROGRESS, NUMBER_STARS ->
                    byValue(value(column.getId(), Value::getDoubleValue));
            case DATETIME -> byValue(value(column.getId(), Value::getInstantValue));
            case DATETIME_DATE -> byValue(value(column.getId(), Value::getDateValue));
            case DATETIME_TIME -> byValue(value(column.getId(), Value::getTimeValue));
            case SELECTION_CHECK ->
                    byValue(row -> Boolean.TRUE.equals(value(column.getId(), Value::getBooleanValue).apply(row)));
            case TEXT_LINK -> byText(cell(column.getId(), RowSorter::getLinkTitle));
            case SELECTION, SELECTION_MULTI -> byText(cell(column.getId(), data -> data
                    .getSelectionOptions().stream()
                    .map(SelectionOption::getLabel)
                    .filter(Objects::nonNull)
                    .collect(Collectors.joining(", "))));
            case USERGROUP -> byText(cell(column.getId(), data -> data
                    .getUserGroups().stream()
                    .map(RowSorter::getName)
                    .filter(Objects::nonNull)
                    .collect(Collectors.joining(", "))));
            case RELATION -> byText(value(column.getId(), v -> fullColumn
                    .getRelationLabel(v.getRelationRowRemoteId())
                    .orElse(null)));
            case TEXT_LONG, TEXT_LINE, TEXT_RICH, UNKNOWN ->
                    byText(value(column.getId(), Value::getStringValue));
        };
    }

    @Nullable
    private static String getLinkTitle(@NonNull FullData data) {
        final var linkValue = Optional.ofNullable(data.getLinkValueWithProviderRemoteId())
                .map(LinkValueWithProviderId::getLinkValue);
        return linkValue.map(LinkValue::getTitle)
                .or(() -> linkValue.map(LinkValue::getValue).map(Object::toString))
                .orElse(null);
    }

    @Nullable
    private static String getName(@NonNull UserGroup userGroup) {
        return userGroup.getDisplayName() == null ? userGroup.getRemoteId() : userGroup.getDisplayName();
    }

    @NonNull
    private static <T> Function<FullRow, T> value(long columnId, @NonNull Function<Value, T> getter) {
        return cell(columnId, data -> getter.apply(data.getData().getValue()));
    }

    @NonNull
    private static <T> Function<FullRow, T> cell(long columnId, @NonNull Function<FullData, T> getter) {
        return row -> row.getFullData().stream()
                .filter(data -> data.getData().getColumnId() == columnId)
                .findAny()
                .map(getter)
                .orElse(null);
    }

    @NonNull
    private static <T extends Comparable<? super T>> Comparator<FullRow> byValue(@NonNull Function<FullRow, T> getter) {
        return Comparator.comparing(getter, nullsFirst(naturalOrder()));
    }

    @NonNull
    private Comparator<FullRow> byText(@NonNull Function<FullRow, String> getter) {
        return Comparator.comparing(row -> Optional.ofNullable(getter.apply(row)).orElse(""), collator::compare);
    }
}
