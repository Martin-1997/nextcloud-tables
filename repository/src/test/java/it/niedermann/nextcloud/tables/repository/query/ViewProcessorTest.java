package it.niedermann.nextcloud.tables.repository.query;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.Before;
import org.junit.Test;

import java.util.List;

import it.niedermann.nextcloud.tables.database.entity.Account;
import it.niedermann.nextcloud.tables.database.entity.Column;
import it.niedermann.nextcloud.tables.database.entity.OnSharePermission;
import it.niedermann.nextcloud.tables.database.entity.SavedView;
import it.niedermann.nextcloud.tables.database.entity.Table;
import it.niedermann.nextcloud.tables.database.model.EDataType;
import it.niedermann.nextcloud.tables.database.model.FilterOperator;
import it.niedermann.nextcloud.tables.database.model.FilterRule;
import it.niedermann.nextcloud.tables.database.model.FullColumn;
import it.niedermann.nextcloud.tables.database.model.FullData;
import it.niedermann.nextcloud.tables.database.model.FullRow;
import it.niedermann.nextcloud.tables.database.model.FullTable;
import it.niedermann.nextcloud.tables.database.model.SortRule;
import it.niedermann.nextcloud.tables.database.model.ViewColumn;
import it.niedermann.nextcloud.tables.database.model.ViewFilter;

@org.junit.runner.RunWith(org.robolectric.RobolectricTestRunner.class)
public class ViewProcessorTest {

    private final ViewProcessor processor = new ViewProcessor();
    private FullTable fullTable;
    private SavedView view;

    @Before
    public void setup() {
        fullTable = new FullTable();
        fullTable.setAccount(new Account("", "", "alice"));
        final var table = new Table();
        table.setTitle("Table");
        fullTable.setTable(table);
        fullTable.setColumns(List.of(column(1), column(2), column(3)));
        fullTable.setRows(List.of(row(1, "a"), row(2, "b"), row(3, "c")));

        view = new SavedView();
        view.setId(7);
        view.setTitle("View");
    }

    @Test
    public void emptyViewDisplaysEverything() {
        final var result = processor.apply(fullTable, view);

        assertEquals("View", result.getTable().getTitle());
        assertEquals("Table", fullTable.getTable().getTitle());
        assertEquals(List.of(1L, 2L, 3L), rowIds(result));
        assertEquals(3, result.getColumns().size());
        assertTrue(result.getTable().hasManagePermission());
    }

    @Test
    public void filtersAndSortsByColumnsWhichAreNotDisplayed() {
        view.setColumns(List.of(new ViewColumn(3), new ViewColumn(-1), new ViewColumn(99), new ViewColumn(2)));
        view.setFilter(ViewFilter.toJson(List.of(
                List.of(new FilterRule(1, FilterOperator.IS_EQUAL, "a")),
                List.of(new FilterRule(1, FilterOperator.IS_EQUAL, "c")))));
        view.setSort(List.of(new SortRule(1, true)));

        final var result = processor.apply(fullTable, view);

        assertEquals(List.of(3L, 2L), result.getColumns().stream().map(column -> column.getColumn().getRemoteId()).toList());
        assertEquals(List.of(3L, 1L), rowIds(result));
        assertEquals(2, result.getRowCount());
    }

    @Test
    public void usesTheRowsOfTheServerIfTheFilterIsHidden() {
        final var createdInView = row(4, "d");
        createdInView.getRow().setRemoteId(null);
        createdInView.getRow().setCreatedInView(7L);
        final var createdInTable = row(5, "e");
        createdInTable.getRow().setRemoteId(null);
        fullTable.setRows(List.of(row(1, "a"), row(2, "b"), createdInView, createdInTable));
        view.setRowRemoteIds(List.of(2L, 99L));

        assertEquals(List.of(2L, 4L), rowIds(processor.apply(fullTable, view)));
    }

    @Test
    public void permissionsOfTheViewAreUsed() {
        final var permission = new OnSharePermission();
        permission.setRead(true);
        permission.setUpdate(true);
        permission.setManage(false);
        view.setShared(true);
        view.setOnSharePermission(permission);
        fullTable.getTable().setShared(true);
        fullTable.getTable().setViewOnly(true);

        final var table = processor.apply(fullTable, view).getTable();

        assertTrue(table.hasReadPermission());
        assertTrue(table.hasUpdatePermission());
        assertFalse(table.hasCreatePermission());
        assertFalse(table.hasDeletePermission());
        assertFalse(table.hasManagePermission());
    }

    @Test
    public void columnsCanNotBeManagedWithoutAccessToTheTable() {
        final var permission = new OnSharePermission();
        permission.setManage(true);
        view.setShared(true);
        view.setOnSharePermission(permission);
        fullTable.getTable().setShared(true);
        fullTable.getTable().setViewOnly(true);

        final var table = processor.apply(fullTable, view).getTable();

        assertTrue(table.hasCreatePermission());
        assertFalse(table.hasManagePermission());
    }

    @Test
    public void unsupportedFiltersAreIgnored() {
        assertEquals(List.of(), ViewFilter.parse(null));
        assertEquals(List.of(), ViewFilter.parse("not json"));
        assertEquals(List.of(), ViewFilter.parse("[[{\"columnId\":1,\"operator\":\"from-the-future\",\"value\":\"x\"}]]"));
        assertEquals(List.of(List.of(new FilterRule(1, FilterOperator.IS_EMPTY, ""))), ViewFilter.parse("[[{\"columnId\":1,\"operator\":\"is-empty\",\"value\":null}]]"));
    }

    private static List<Long> rowIds(FullTable fullTable) {
        return fullTable.getRows().stream().map(row -> row.getRow().getId()).toList();
    }

    private static FullColumn column(long id) {
        final var column = new Column();
        column.setId(id);
        column.setRemoteId(id);
        column.setDataType(EDataType.TEXT_LINE);
        return new FullColumn(column);
    }

    private static FullRow row(long id, String value) {
        final var data = new FullData(EDataType.TEXT_LINE);
        data.getData().setColumnId(1);
        data.getData().getValue().setStringValue(value);
        final var row = new FullRow();
        row.getRow().setId(id);
        row.getRow().setRemoteId(id);
        row.setFullData(List.of(data));
        return row;
    }
}
