package it.niedermann.nextcloud.tables.repository.query;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.ZoneId;
import java.util.List;
import java.util.Locale;
import java.util.function.Consumer;
import java.util.stream.Stream;

import it.niedermann.nextcloud.tables.database.entity.Column;
import it.niedermann.nextcloud.tables.database.entity.RelationOption;
import it.niedermann.nextcloud.tables.database.entity.SelectionOption;
import it.niedermann.nextcloud.tables.database.entity.UserGroup;
import it.niedermann.nextcloud.tables.database.model.EDataType;
import it.niedermann.nextcloud.tables.database.model.EUserGroupType;
import it.niedermann.nextcloud.tables.database.model.FilterOperator;
import it.niedermann.nextcloud.tables.database.model.FilterPlaceholder;
import it.niedermann.nextcloud.tables.database.model.FilterRule;
import it.niedermann.nextcloud.tables.database.model.FullColumn;
import it.niedermann.nextcloud.tables.database.model.FullData;
import it.niedermann.nextcloud.tables.database.model.FullRow;
import it.niedermann.nextcloud.tables.database.model.SortRule;
import it.niedermann.nextcloud.tables.database.model.Value;

public class RowFilterTest {

    private static final ZoneId ZONE = ZoneId.of("Europe/Berlin");
    /// A Thursday
    private final Clock clock = Clock.fixed(Instant.parse("2026-12-24T17:30:00Z"), ZONE);
    private final RowFilter filter = new RowFilter("alice", "Alice A.", clock, Locale.GERMANY);

    @Test
    public void text() {
        final var rows = rows(EDataType.TEXT_LINE, text("Hello World"), text("world"), text(null), text("alice"));

        assertEquals(List.of(1L, 2L), find(rows, EDataType.TEXT_LINE, FilterOperator.CONTAINS, "WORLD"));
        assertEquals(List.of(4L), find(rows, EDataType.TEXT_LINE, FilterOperator.DOES_NOT_CONTAIN, "world"));
        assertEquals(List.of(1L), find(rows, EDataType.TEXT_LINE, FilterOperator.BEGINS_WITH, "hello"));
        assertEquals(List.of(1L, 2L), find(rows, EDataType.TEXT_LINE, FilterOperator.ENDS_WITH, "world"));
        assertEquals(List.of(2L), find(rows, EDataType.TEXT_LINE, FilterOperator.IS_EQUAL, "World"));
        assertEquals(List.of(1L, 4L), find(rows, EDataType.TEXT_LINE, FilterOperator.IS_NOT_EQUAL, "World"));
        assertEquals(List.of(4L), find(rows, EDataType.TEXT_LINE, FilterOperator.IS_EQUAL, "@me"));
        assertEquals(List.of(3L), find(rows, EDataType.TEXT_LINE, FilterOperator.IS_EMPTY, ""));
        assertEquals(List.of(1L, 2L, 4L), find(rows, EDataType.TEXT_LINE, FilterOperator.IS_NOT_EMPTY, ""));
    }

    @Test
    public void numbers() {
        final var rows = rows(EDataType.NUMBER, number(1.5), number(2d), number(null), number(10d));

        assertEquals(List.of(1L), find(rows, EDataType.NUMBER, FilterOperator.IS_EQUAL, "1,5"));
        assertEquals(List.of(2L, 3L, 4L), find(rows, EDataType.NUMBER, FilterOperator.IS_NOT_EQUAL, "1.5"));
        assertEquals(List.of(4L), find(rows, EDataType.NUMBER, FilterOperator.IS_GREATER_THAN, "2"));
        assertEquals(List.of(2L, 4L), find(rows, EDataType.NUMBER, FilterOperator.IS_GREATER_THAN_OR_EQUAL, "2"));
        assertEquals(List.of(1L), find(rows, EDataType.NUMBER, FilterOperator.IS_LOWER_THAN, "2"));
        assertEquals(List.of(1L, 2L), find(rows, EDataType.NUMBER, FilterOperator.IS_LOWER_THAN_OR_EQUAL, "2"));
        assertEquals(List.of(3L), find(rows, EDataType.NUMBER, FilterOperator.IS_EMPTY, ""));
        assertEquals(List.of(2L), find(rows, EDataType.NUMBER_STARS, FilterOperator.IS_EQUAL, "@stars-2"));
    }

    @Test
    public void dates() {
        final var rows = rows(EDataType.DATETIME_DATE, date("2026-12-24"), date("2026-12-21"), date("2026-12-20"), date("2025-12-31"), date(null));

        assertEquals(List.of(1L), find(rows, EDataType.DATETIME_DATE, FilterOperator.IS_EQUAL, "@datetime-date-today"));
        // The week starts on Monday in Germany
        assertEquals(List.of(1L, 2L), find(rows, EDataType.DATETIME_DATE, FilterOperator.IS_GREATER_THAN_OR_EQUAL, "@datetime-date-start-of-week"));
        assertEquals(List.of(1L, 2L, 3L), find(rows, EDataType.DATETIME_DATE, FilterOperator.IS_GREATER_THAN_OR_EQUAL, "@datetime-date-start-of-month"));
        assertEquals(List.of(4L), find(rows, EDataType.DATETIME_DATE, FilterOperator.IS_LOWER_THAN, "@datetime-date-start-of-year"));
        assertEquals(List.of(2L), find(rows, EDataType.DATETIME_DATE, FilterOperator.IS_EQUAL, "@datetime-days-ago:3"));
        assertEquals(List.of(1L, 2L, 3L, 4L), find(rows, EDataType.DATETIME_DATE, FilterOperator.IS_LOWER_THAN, "@datetime-days-ahead:1"));
        assertEquals(List.of(3L), find(rows, EDataType.DATETIME_DATE, FilterOperator.IS_EQUAL, "@datetime-exact-date:2026-12-20"));
        assertEquals(List.of(3L), find(rows, EDataType.DATETIME_DATE, FilterOperator.IS_EQUAL, "2026-12-20"));
    }

    /// Values are stored in UTC, but the user expects local times
    @Test
    public void dateTimes() {
        final var rows = rows(EDataType.DATETIME, dateTime("2026-12-23T23:30:00Z"), dateTime("2026-12-24T17:30:59Z"), dateTime("2026-12-24T23:30:00Z"), dateTime(null));

        assertEquals(List.of(1L, 2L), find(rows, EDataType.DATETIME, FilterOperator.IS_EQUAL, "@datetime-date-today"));
        assertEquals(List.of(2L), find(rows, EDataType.DATETIME, FilterOperator.IS_EQUAL, "@datetime-now"));
        assertEquals(List.of(1L), find(rows, EDataType.DATETIME, FilterOperator.IS_LOWER_THAN, "2026-12-24 18:30"));
        assertEquals(List.of(3L), find(rows, EDataType.DATETIME, FilterOperator.IS_GREATER_THAN, "@datetime-now"));
    }

    @Test
    public void times() {
        final var rows = rows(EDataType.DATETIME_TIME, time("18:30"), time("08:00"), time(null));

        assertEquals(List.of(1L), find(rows, EDataType.DATETIME_TIME, FilterOperator.IS_EQUAL, "@datetime-time-now"));
        assertEquals(List.of(2L), find(rows, EDataType.DATETIME_TIME, FilterOperator.IS_LOWER_THAN, "8:01"));
    }

    @Test
    public void checkboxes() {
        final var rows = rows(EDataType.SELECTION_CHECK, checked(true), checked(false), checked(null));

        assertEquals(List.of(1L), find(rows, EDataType.SELECTION_CHECK, FilterOperator.IS_EQUAL, "@checked"));
        assertEquals(List.of(2L, 3L), find(rows, EDataType.SELECTION_CHECK, FilterOperator.IS_EQUAL, "@unchecked"));
        assertEquals(List.of(2L, 3L), find(rows, EDataType.SELECTION_CHECK, FilterOperator.IS_NOT_EQUAL, "true"));
    }

    @Test
    public void selections() {
        final var rows = rows(EDataType.SELECTION_MULTI, options(1, 2), options(1), options());

        assertEquals(List.of(1L, 2L), find(rows, EDataType.SELECTION_MULTI, FilterOperator.CONTAINS, "@selection-id-1"));
        assertEquals(List.of(1L), find(rows, EDataType.SELECTION_MULTI, FilterOperator.CONTAINS, "option 2"));
        assertEquals(List.of(2L), find(rows, EDataType.SELECTION_MULTI, FilterOperator.IS_EQUAL, "@selection-id-1"));
        assertEquals(List.of(2L, 3L), find(rows, EDataType.SELECTION_MULTI, FilterOperator.DOES_NOT_CONTAIN, "@selection-id-2"));
        assertEquals(List.of(3L), find(rows, EDataType.SELECTION_MULTI, FilterOperator.IS_EMPTY, ""));
    }

    @Test
    public void usersAndGroups() {
        final Consumer<FullData> me = data -> data.setUserGroups(List.of(new UserGroup("alice", "Alice A.", EUserGroupType.USER)));
        final Consumer<FullData> groupWithSameId = data -> data.setUserGroups(List.of(new UserGroup("alice", "Fans", EUserGroupType.GROUP)));
        final Consumer<FullData> both = data -> data.setUserGroups(List.of(new UserGroup("bob", "Bob", EUserGroupType.USER), new UserGroup("alice", "Alice A.", EUserGroupType.USER)));
        final var rows = rows(EDataType.USERGROUP, me, groupWithSameId, both);

        assertEquals(List.of(1L, 3L), find(rows, EDataType.USERGROUP, FilterOperator.CONTAINS, "@me"));
        assertEquals(List.of(1L), find(rows, EDataType.USERGROUP, FilterOperator.IS_EQUAL, "@me"));
        assertEquals(List.of(1L), find(rows, EDataType.USERGROUP, FilterOperator.IS_EQUAL, "@my-name"));
        assertEquals(List.of(2L), find(rows, EDataType.USERGROUP, FilterOperator.CONTAINS, "fans"));
    }

    @Test
    public void relations() {
        final var column = column(EDataType.RELATION);
        column.setRelationOptions(List.of(new RelationOption(1, 7, "Ada"), new RelationOption(1, 8, "Bob")));
        final var rows = rows(EDataType.RELATION, value(v -> v.setRelationRowRemoteId(7L)), value(v -> v.setRelationRowRemoteId(8L)), value(v -> {
        }));

        assertEquals(List.of(1L), ids(filter.filter(rows, List.of(column), List.of(List.of(new FilterRule(101, FilterOperator.CONTAINS, "ad"))))));
        assertEquals(List.of(2L), ids(filter.filter(rows, List.of(column), List.of(List.of(new FilterRule(101, FilterOperator.IS_EQUAL, "@relation-id-8"))))));
        assertEquals(List.of(2L), ids(filter.search(rows, List.of(column), "bob")));
    }

    @Test
    public void groupsAndMetaColumns() {
        final var rows = rows(EDataType.TEXT_LINE, text("a"), text("b"), text("c"));
        rows.get(0).getRow().setCreatedBy("alice");
        rows.get(1).getRow().setCreatedBy("bob");
        rows.get(2).getRow().setCreatedAt(Instant.parse("2026-12-24T10:00:00Z"));
        final var columns = List.of(column(EDataType.TEXT_LINE));

        final var createdByMe = new FilterRule(SortRule.META_CREATED_BY, FilterOperator.IS_EQUAL, "@my-name");
        final var createdToday = new FilterRule(SortRule.META_CREATED_AT, FilterOperator.IS_EQUAL, "@datetime-date-today");
        final var isB = new FilterRule(101, FilterOperator.IS_EQUAL, "b");
        final var unknownColumn = new FilterRule(999, FilterOperator.IS_EQUAL, "b");

        assertEquals(List.of(1L), ids(filter.filter(rows, columns, List.of(List.of(createdByMe)))));
        assertEquals(List.of(), ids(filter.filter(rows, columns, List.of(List.of(createdByMe, isB)))));
        assertEquals(List.of(1L, 2L, 3L), ids(filter.filter(rows, columns, List.of(List.of(createdByMe), List.of(isB), List.of(createdToday)))));
        assertEquals(List.of(2L), ids(filter.filter(rows, columns, List.of(List.of(isB, unknownColumn)))));
        assertEquals(List.of(1L, 2L, 3L), ids(filter.filter(rows, columns, List.of(List.of()))));
    }

    @Test
    public void searchesInAllTypes() {
        final var columns = List.of(column(EDataType.NUMBER));
        final var rows = rows(EDataType.NUMBER, number(42d), number(1.5), number(null));
        assertEquals(List.of(1L), ids(filter.search(rows, columns, " 42 ")));
        assertEquals(List.of(1L, 2L, 3L), ids(filter.search(rows, columns, "  ")));

        final var dateTimes = rows(EDataType.DATETIME, dateTime("2026-12-24T23:30:00Z"));
        assertEquals(List.of(1L), ids(filter.search(dateTimes, List.of(column(EDataType.DATETIME)), "2026-12-25 00:30")));
    }

    @Test
    public void validation() {
        assertTrue(filter.isValid(EDataType.NUMBER, FilterOperator.IS_EQUAL, "-1,5"));
        assertFalse(filter.isValid(EDataType.NUMBER, FilterOperator.IS_EQUAL, "foo"));
        assertTrue(filter.isValid(EDataType.DATETIME, FilterOperator.IS_EQUAL, "2026-12-24 8:00"));
        assertFalse(filter.isValid(EDataType.DATETIME, FilterOperator.IS_EQUAL, "24.12.2026"));
        assertFalse(filter.isValid(EDataType.DATETIME_DATE, FilterOperator.IS_EQUAL, "@datetime-days-ago:"));
        assertFalse(filter.isValid(EDataType.DATETIME_TIME, FilterOperator.IS_EQUAL, "25:00"));
        assertFalse(filter.isValid(EDataType.TEXT_LINE, FilterOperator.CONTAINS, " "));
        assertTrue(filter.isValid(EDataType.TEXT_LINE, FilterOperator.IS_EMPTY, ""));

        // Everything that is offered must work
        for (final var dataType : EDataType.values()) {
            for (final var placeholder : FilterPlaceholder.getSupportedPlaceholders(dataType)) {
                final var value = switch (placeholder.parameter) {
                    case NONE -> placeholder.toValue();
                    case DATE -> placeholder.toValue("2026-12-24");
                    case NUMBER -> placeholder.toValue("3");
                };
                assertTrue(dataType + " " + value, filter.isValid(dataType, FilterOperator.IS_EQUAL, value));
            }
        }
    }

    @Test
    public void query() {
        final var rule = new FilterRule(101, FilterOperator.IS_EMPTY, "");
        var query = new TableQuery(1);
        assertTrue(query.isEmpty());

        query = query.withNextSorting(101);
        assertEquals(List.of(new SortRule(101, false)), query.sort());
        query = query.withNextSorting(101);
        assertEquals(List.of(new SortRule(101, true)), query.sort());
        assertEquals(List.of(new SortRule(102, false)), query.withNextSorting(102).sort());
        assertFalse(query.isRestricting());
        query = query.withNextSorting(101);
        assertTrue(query.isEmpty());

        query = query.withFilter(rule).withFilter(rule).withSearch("foo");
        assertEquals(List.of(rule), query.filters());
        assertTrue(query.isRestricting());
        assertTrue(query.withoutFilter(rule).withSearch("").isEmpty());
    }

    private List<Long> find(List<FullRow> rows, EDataType dataType, FilterOperator operator, String value) {
        return ids(filter.filter(rows, List.of(column(dataType)), List.of(List.of(new FilterRule(101, operator, value)))));
    }

    private List<Long> ids(List<FullRow> rows) {
        return rows.stream().map(row -> row.getRow().getId()).toList();
    }

    private FullColumn column(EDataType dataType) {
        final var column = new Column();
        column.setId(1);
        column.setRemoteId(101L);
        column.setDataType(dataType);
        return new FullColumn(column);
    }

    @SafeVarargs
    private List<FullRow> rows(EDataType dataType, Consumer<FullData>... cells) {
        final var ids = new long[]{0};
        return Stream.of(cells).map(cell -> {
            final var fullData = new FullData(dataType);
            fullData.getData().setColumnId(1);
            cell.accept(fullData);
            final var row = new FullRow();
            row.getRow().setId(++ids[0]);
            row.setFullData(List.of(fullData));
            return row;
        }).toList();
    }

    private Consumer<FullData> value(Consumer<Value> consumer) {
        return data -> consumer.accept(data.getData().getValue());
    }

    private Consumer<FullData> text(String text) {
        return value(v -> v.setStringValue(text));
    }

    private Consumer<FullData> number(Double number) {
        return value(v -> v.setDoubleValue(number));
    }

    private Consumer<FullData> date(String date) {
        return value(v -> v.setDateValue(date == null ? null : LocalDate.parse(date)));
    }

    private Consumer<FullData> dateTime(String instant) {
        return value(v -> v.setInstantValue(instant == null ? null : Instant.parse(instant)));
    }

    private Consumer<FullData> time(String time) {
        return value(v -> v.setTimeValue(time == null ? null : LocalTime.parse(time)));
    }

    private Consumer<FullData> checked(Boolean checked) {
        return value(v -> v.setBooleanValue(checked));
    }

    private Consumer<FullData> options(long... ids) {
        return data -> data.setSelectionOptions(java.util.Arrays.stream(ids).mapToObj(id -> new SelectionOption(id, "Option " + id)).toList());
    }
}
