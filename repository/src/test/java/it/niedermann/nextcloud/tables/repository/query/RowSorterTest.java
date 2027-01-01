package it.niedermann.nextcloud.tables.repository.query;

import static org.junit.Assert.assertEquals;

import org.junit.Test;

import java.text.Collator;
import java.time.Instant;
import java.util.List;
import java.util.Locale;
import java.util.function.Consumer;
import java.util.stream.IntStream;

import it.niedermann.nextcloud.tables.database.entity.Column;
import it.niedermann.nextcloud.tables.database.entity.RelationOption;
import it.niedermann.nextcloud.tables.database.entity.SelectionOption;
import it.niedermann.nextcloud.tables.database.model.EDataType;
import it.niedermann.nextcloud.tables.database.model.FullColumn;
import it.niedermann.nextcloud.tables.database.model.FullData;
import it.niedermann.nextcloud.tables.database.model.FullRow;
import it.niedermann.nextcloud.tables.database.model.SortRule;

public class RowSorterTest {

    private static final long REMOTE_ID_OFFSET = 100;
    private final RowSorter sorter = new RowSorter(Collator.getInstance(Locale.ENGLISH));

    @Test
    public void emptyValuesAreTheSmallest() {
        final var columns = List.of(column(1, EDataType.NUMBER));
        final var rows = List.of(
                row(1, data(1, EDataType.NUMBER, d -> d.getData().getValue().setDoubleValue(10d))),
                row(2),
                row(3, data(1, EDataType.NUMBER, d -> d.getData().getValue().setDoubleValue(-2d))));

        assertEquals(List.of(2L, 3L, 1L), sort(rows, columns, rule(1, false)));
        assertEquals(List.of(1L, 3L, 2L), sort(rows, columns, rule(1, true)));
    }

    @Test
    public void textIgnoresCase() {
        final var columns = List.of(column(1, EDataType.TEXT_LINE));
        final var rows = List.of(row(1, text(1, "b")), row(2, text(1, "C")), row(3, text(1, "a")), row(4, text(1, "ä")));

        assertEquals(List.of(3L, 4L, 1L, 2L), sort(rows, columns, rule(1, false)));
    }

    @Test
    public void followingRulesApplyToEqualValues() {
        final var columns = List.of(column(1, EDataType.TEXT_LINE), column(2, EDataType.SELECTION));
        final var rows = List.of(
                row(1, text(1, "a"), selection(2, "x")),
                row(2, text(1, "a"), selection(2, "z")),
                row(3, text(1, "b"), selection(2, "y")));

        assertEquals(List.of(3L, 2L, 1L), sort(rows, columns, rule(1, true), rule(2, true)));
        assertEquals(List.of(2L, 1L, 3L), sort(rows, columns, rule(1, false), rule(2, true)));
    }

    @Test
    public void metaColumnsAndUnknownColumns() {
        final var first = row(1);
        first.getRow().setRemoteId(7L);
        first.getRow().setCreatedAt(Instant.ofEpochSecond(1));
        final var second = row(2);
        second.getRow().setRemoteId(5L);
        second.getRow().setCreatedAt(Instant.ofEpochSecond(2));
        final var notPushed = row(3);
        final var rows = List.of(first, second, notPushed);

        assertEquals(List.of(2L, 1L, 3L), sort(rows, List.of(), new SortRule(SortRule.META_ID, false)));
        assertEquals(List.of(2L, 1L, 3L), sort(rows, List.of(), new SortRule(SortRule.META_CREATED_AT, true)));
        assertEquals(List.of(1L, 2L, 3L), sort(rows, List.of(), rule(99, true)));
        assertEquals(rows, sorter.sort(rows, List.of(), null));
    }

    @Test
    public void allTypesCanBeSorted() {
        for (final var dataType : EDataType.values()) {
            final var rows = List.of(row(1, data(1, dataType, d -> {
            })), row(2));
            assertEquals(dataType.name(), List.of(1L, 2L), sort(rows, List.of(column(1, dataType)), rule(1, false)));
        }
    }

    @Test
    public void columnOrder() {
        final var columns = IntStream.rangeClosed(1, 4).mapToObj(id -> column(id, EDataType.TEXT_LINE)).toList();
        columns.get(3).getColumn().setRemoteId(null);

        assertEquals(List.of(3L, 1L, 2L, 4L), ids(ColumnOrder.apply(columns, List.of(103L, 101L, 999L))));
        assertEquals(List.of(1L, 2L, 3L, 4L), ids(ColumnOrder.apply(columns, null)));
        assertEquals(List.of(102L, 101L), ColumnOrder.toRemoteIds(columns, List.of(4L, 2L, 1L)));
    }

    @Test
    public void relationsAreSortedByLabel() {
        final var column = column(1, EDataType.RELATION);
        column.setRelationOptions(List.of(new RelationOption(1, 7, "b"), new RelationOption(1, 8, "a")));
        final var rows = List.of(
                row(1, data(1, EDataType.RELATION, d -> d.getData().getValue().setRelationRowRemoteId(7L))),
                row(2, data(1, EDataType.RELATION, d -> d.getData().getValue().setRelationRowRemoteId(8L))),
                row(3));

        assertEquals(List.of(3L, 2L, 1L), sort(rows, List.of(column), rule(1, false)));
    }

    private List<Long> ids(List<FullColumn> columns) {
        return columns.stream().map(column -> column.getColumn().getId()).toList();
    }

    private List<Long> sort(List<FullRow> rows, List<FullColumn> columns, SortRule... rules) {
        return sorter.sort(rows, columns, List.of(rules)).stream().map(row -> row.getRow().getId()).toList();
    }

    private SortRule rule(long columnId, boolean descending) {
        return new SortRule(columnId + REMOTE_ID_OFFSET, descending);
    }

    private FullColumn column(long id, EDataType dataType) {
        final var column = new Column();
        column.setId(id);
        column.setRemoteId(id + REMOTE_ID_OFFSET);
        column.setDataType(dataType);
        return new FullColumn(column);
    }

    private FullRow row(long id, FullData... data) {
        final var row = new FullRow();
        row.getRow().setId(id);
        row.setFullData(List.of(data));
        return row;
    }

    private FullData text(long columnId, String value) {
        return data(columnId, EDataType.TEXT_LINE, data -> data.getData().getValue().setStringValue(value));
    }

    private FullData selection(long columnId, String label) {
        return data(columnId, EDataType.SELECTION, data -> data.setSelectionOptions(List.of(new SelectionOption(1L, label))));
    }

    private FullData data(long columnId, EDataType dataType, Consumer<FullData> init) {
        final var data = new FullData(dataType);
        data.getData().setColumnId(columnId);
        init.accept(data);
        return data;
    }
}
