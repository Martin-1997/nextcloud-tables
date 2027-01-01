package it.niedermann.nextcloud.tables.repository.sync.treesync;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertThrows;
import static org.junit.Assert.assertTrue;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.room.Room;

import org.junit.After;
import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;

import java.util.List;
import java.util.concurrent.CompletionException;

import it.niedermann.nextcloud.tables.database.DBStatus;
import it.niedermann.nextcloud.tables.database.TablesDatabase;
import it.niedermann.nextcloud.tables.database.entity.Account;
import it.niedermann.nextcloud.tables.database.entity.Column;
import it.niedermann.nextcloud.tables.database.entity.Row;
import it.niedermann.nextcloud.tables.database.entity.SelectionOption;
import it.niedermann.nextcloud.tables.database.entity.Table;
import it.niedermann.nextcloud.tables.database.model.EDataType;
import it.niedermann.nextcloud.tables.database.model.FullData;
import it.niedermann.nextcloud.tables.database.model.TablesVersion;
import it.niedermann.nextcloud.tables.repository.sync.changes.RowStore;

/// Synchronizes tables including their columns and rows
@RunWith(RobolectricTestRunner.class)
public class TableSyncAdapterTest {

    private static final TablesVersion VERSION = new TablesVersion("2.5.0", 2, 5, 0);

    private final FakeHttpServer server = new FakeHttpServer();
    private TablesDatabase db;
    private TableSyncAdapter adapter;
    private Account account;

    @Before
    public void setup() {
        final var context = RuntimeEnvironment.getApplication();
        db = Room.inMemoryDatabaseBuilder(context, TablesDatabase.class).allowMainThreadQueries().build();
        adapter = new TableSyncAdapter(new SyncEnvironment(context, db, server.createRequestHelper(context)), null);

        account = new Account();
        account.setAccountName("alice@localhost");
        account.setUserName("alice");
        account.setUrl("http://localhost");
        account.setTablesVersion(VERSION);
        account.setId(db.getAccountDao().insert(account));

        server.onV2("GET tables", 200, "[" + table(1, "Groceries") + "]");
        server.onV2("GET columns/table/1", 200, """
                [
                  {"id":11,"title":"Name","type":"text","subtype":"line","mandatory":true},
                  {"id":12,"title":"Shop","type":"selection","subtype":"","selectionOptions":[{"id":0,"label":"Market"},{"id":1,"label":"Bakery"}]}
                ]""");
        server.onV1("GET tables/1/rows", 200, """
                [
                  {"id":101,"createdBy":"alice","data":[{"columnId":11,"value":"Bread"},{"columnId":12,"value":1}]},
                  {"id":102,"createdBy":"bob","data":[{"columnId":11,"value":"Apples"},{"columnId":12,"value":0}]}
                ]""");
    }

    @After
    public void teardown() {
        db.close();
    }

    @Test
    public void pullsTablesWithColumnsAndRows() {
        pull();

        final var table = onlyTable();
        assertEquals("Groceries", table.getTitle());
        assertEquals(DBStatus.VOID, table.getStatus());

        final var columns = db.getColumnDao().getNotDeletedColumnRemoteIdsAndFullColumns(table.getId());
        assertEquals(2, columns.size());
        assertEquals("Name", columns.get(11L).getColumn().getTitle());
        assertTrue(columns.get(11L).getColumn().isMandatory());
        assertEquals(List.of("Bakery", "Market"), columns.get(12L).getSelectionOptions().stream().map(SelectionOption::getLabel).sorted().toList());

        final var bread = data(101, 11);
        assertEquals("Bread", bread.getData().getValue().getStringValue());
        assertEquals("Bakery", data(101, 12).getSelectionOptions().get(0).getLabel());
        assertEquals("Apples", data(102, 11).getData().getValue().getStringValue());
    }

    @Test
    public void pullingAgainUpdatesAndRemoves_butKeepsLocalIds() {
        pull();
        final var tableId = onlyTable().getId();
        final var rowId = rowId(101);

        server.onV2("GET tables", 200, "[" + table(1, "Shopping") + "]");
        server.onV2("GET columns/table/1", 200, "[{\"id\":11,\"title\":\"Product\",\"type\":\"text\",\"subtype\":\"line\"}]");
        server.onV1("GET tables/1/rows", 200, "[{\"id\":101,\"data\":[{\"columnId\":11,\"value\":\"Rolls\"}]}]");
        pull();

        assertEquals("Shopping", onlyTable().getTitle());
        assertEquals(tableId, onlyTable().getId());
        final var columns = db.getColumnDao().getNotDeletedColumns(tableId);
        assertEquals(1, columns.size());
        assertEquals("Product", columns.get(0).getColumn().getTitle());
        assertEquals(List.of(rowId), db.getRowDao().getIdsOfPushedRows(tableId));
        assertEquals("Rolls", data(101, 11).getData().getValue().getStringValue());
    }

    @Test
    public void tablesDeletedOnTheServerAreRemoved_butNotThoseCreatedLocally() {
        pull();
        final var local = new Table();
        local.setAccountId(account.getId());
        local.setTitle("Not pushed yet");
        local.setStatus(DBStatus.LOCAL_EDITED);
        db.getTableDao().insert(local);

        server.onV2("GET tables", 200, "[]");
        pull();

        assertEquals("Not pushed yet", onlyTable().getTitle());
    }

    @Test
    public void nothingIsDeletedIfTheServerCanNotAnswer() {
        pull();

        for (final int code : List.of(401, 404, 500, 503)) {
            server.onV2("GET tables", code, "[]");
            assertThrows(CompletionException.class, this::pull);
            assertEquals("HTTP " + code, 2, db.getRowDao().getIdsOfPushedRows(onlyTable().getId()).size());
        }

        server.onV2("GET tables", 200, "[" + table(1, "Groceries") + "]");
        server.onV2("GET columns/table/1", 500, "[]");
        assertThrows(CompletionException.class, this::pull);
        assertEquals(2, db.getColumnDao().getNotDeletedColumns(onlyTable().getId()).size());
        assertEquals(2, db.getRowDao().getIdsOfPushedRows(onlyTable().getId()).size());
    }

    @Test
    public void createsTableThenColumnsThenRows() {
        final var table = new Table();
        table.setAccountId(account.getId());
        table.setTitle("Books");
        table.setEmoji("📚");
        table.setStatus(DBStatus.LOCAL_EDITED);
        table.setId(db.getTableDao().insert(table));
        final var column = addColumn(table, null, DBStatus.LOCAL_EDITED);
        final var row = addRow(table, null, DBStatus.LOCAL_EDITED);
        final var title = new FullData(EDataType.TEXT_LINE);
        title.getData().setColumnId(column.getId());
        title.getData().getValue().setStringValue("Momo");
        new RowStore(db).saveLocalEdits(row, List.of(title), VERSION);

        server.onV2("POST tables", 200, table(7, "Books"));
        server.onV2("POST columns/text", 200, "{\"id\":71}");
        server.onV2("POST tables/7/rows", 200, "{\"id\":701,\"data\":[]}");
        adapter.pushLocalCreations(account, account).join();

        assertEquals(List.of("POST tables", "POST columns/text", "POST tables/7/rows"), server.getChanges());
        assertEquals("Books", server.getOnly("POST tables").url().queryParameter("title"));
        final var columnRequest = server.getOnly("POST columns/text").json().getAsJsonObject();
        assertEquals(7, columnRequest.get("baseNodeId").getAsLong());
        assertEquals("Name", columnRequest.get("title").getAsString());
        assertEquals("{\"data\":{\"71\":\"Momo\"}}", server.getOnly("POST tables/7/rows").body());

        assertEquals(Long.valueOf(7), onlyTable().getRemoteId());
        assertEquals(DBStatus.VOID, onlyTable().getStatus());
        assertEquals(Long.valueOf(701), db.getRowDao().get(row.getId()).getRemoteId());

        server.forgetRequests();
        adapter.pushLocalCreations(account, account).join();
        adapter.pushChildChangesWithoutChangedParent(account).join();
        assertEquals("Nothing may be created twice", List.of(), server.getChanges());
    }

    @Test
    public void failedCreationIsTriedAgain() {
        final var table = new Table();
        table.setAccountId(account.getId());
        table.setTitle("Books");
        table.setStatus(DBStatus.LOCAL_EDITED);
        db.getTableDao().insert(table);
        addColumn(onlyTable(), null, DBStatus.LOCAL_EDITED);

        server.onV2("POST tables", 500, "[]");
        assertThrows(CompletionException.class, () -> adapter.pushLocalCreations(account, account).join());

        assertEquals("Children can not be created without the table", List.of("POST tables"), server.getChanges());
        assertEquals(1, db.getTableDao().getLocallyCreatedTables(account.getId()).size());
    }

    @Test
    public void pushesEditedTable() {
        pull();
        final var table = onlyTable();
        table.setTitle("Shopping");
        table.setFavorite(true);
        table.setStatus(DBStatus.LOCAL_EDITED);
        db.getTableDao().update(table);

        server.onV2("POST favorites/0/1", 200, "{}");
        server.onV2("PUT tables/1", 500, "[]");
        assertThrows(CompletionException.class, () -> adapter.pushLocalUpdates(account, account).join());
        assertEquals("The change must not get lost", DBStatus.LOCAL_EDITED, onlyTable().getStatus());

        server.forgetRequests();
        server.onV2("PUT tables/1", 200, table(1, "Shopping"));
        adapter.pushLocalUpdates(account, account).join();
        assertEquals(List.of("POST favorites/0/1", "PUT tables/1"), server.getChanges());
        assertEquals("Shopping", server.getOnly("PUT tables/1").url().queryParameter("title"));
        assertEquals(DBStatus.VOID, onlyTable().getStatus());
    }

    @Test
    public void pushesDeletedTable() {
        pull();
        final var table = onlyTable();
        table.setStatus(DBStatus.LOCAL_DELETED);
        db.getTableDao().update(table);

        server.onV2("DELETE tables/1", 403, "[]");
        assertThrows(CompletionException.class, () -> adapter.pushLocalDeletions(account, account).join());
        assertEquals(DBStatus.LOCAL_DELETED, onlyTable().getStatus());

        server.onV2("DELETE tables/1", 404, "[]");
        adapter.pushLocalDeletions(account, account).join();
        assertTrue("Somebody else has already deleted it", db.getTableDao().getTables(account.getId()).isEmpty());
    }

    @Test
    public void tableDeletedBeforeItWasPushedIsNeverSent() {
        final var table = new Table();
        table.setAccountId(account.getId());
        table.setStatus(DBStatus.LOCAL_DELETED);
        db.getTableDao().insert(table);

        adapter.pushLocalDeletions(account, account).join();

        assertEquals(List.of(), server.getChanges());
        assertTrue(db.getTableDao().getTables(account.getId()).isEmpty());
    }

    @Test
    public void pushesColumnsOfUnchangedTable() {
        pull();
        final var table = onlyTable();
        final var edited = db.getColumnDao().getNotDeletedColumnRemoteIdsAndFullColumns(table.getId()).get(11L).getColumn();
        edited.setTitle("Product");
        edited.setStatus(DBStatus.LOCAL_EDITED);
        db.getColumnDao().update(edited);
        final var deleted = db.getColumnDao().getNotDeletedColumnRemoteIdsAndFullColumns(table.getId()).get(12L).getColumn();
        deleted.setStatus(DBStatus.LOCAL_DELETED);
        db.getColumnDao().update(deleted);
        final var created = addColumn(table, null, DBStatus.LOCAL_EDITED);

        server.onV1("DELETE columns/12", 200, "{\"id\":12}");
        server.onV2("POST columns/text", 200, "{\"id\":13}");
        server.onV1("GET columns/11", 200, "{\"id\":11,\"textUnique\":true,\"customSettings\":{\"width\":200}}");
        server.onV1("PUT columns/11", 200, "{\"id\":11}");
        adapter.pushChildChangesWithoutChangedParent(account).join();

        assertEquals(List.of("DELETE columns/12", "POST columns/text", "PUT columns/11"), server.getChanges());
        final var request = server.getOnly("PUT columns/11").json().getAsJsonObject();
        assertEquals("Product", request.get("title").getAsString());
        assertTrue("Settings unknown to the app must be kept", request.get("textUnique").getAsInt() == 1);
        assertEquals(200, request.getAsJsonObject("customSettings").get("width").getAsInt());

        final var columns = db.getColumnDao().getNotDeletedColumnRemoteIdsAndFullColumns(table.getId());
        assertEquals(2, columns.size());
        assertEquals(DBStatus.VOID, columns.get(11L).getColumn().getStatus());
        assertEquals(created.getId(), columns.get(13L).getColumn().getId());
    }

    @Test
    public void rejectedColumnStaysChanged() {
        pull();
        final var table = onlyTable();
        final var column = addColumn(table, null, DBStatus.LOCAL_EDITED);

        server.onV2("POST columns/text", 400, "{\"message\":\"Title is missing.\"}");
        assertThrows(CompletionException.class, () -> adapter.pushChildChangesWithoutChangedParent(account).join());

        final var locallyCreated = db.getColumnDao().getLocallyCreatedColumns(account.getId(), table.getId());
        assertEquals(1, locallyCreated.size());
        assertEquals(column.getId(), locallyCreated.get(0).getColumn().getId());
    }

    @Test
    public void pushesDeletedRows() {
        pull();
        for (final var remoteId : List.of(101L, 102L)) {
            final var row = db.getRowDao().get(rowId(remoteId));
            row.setStatus(DBStatus.LOCAL_DELETED);
            db.getRowDao().update(row);
        }

        server.onV1("DELETE rows/101", 200, "{\"id\":101}");
        // Somebody else has already deleted this row
        server.onV1("DELETE rows/102", 500, "{}");
        server.onV1("GET rows/102", 404, "{}");
        adapter.pushChildChangesWithoutChangedParent(account).join();

        assertEquals(List.of(), db.getRowDao().getIdsOfPushedRows(onlyTable().getId()));
    }

    private void pull() {
        adapter.pullRemoteChanges(account, account).join();
    }

    @NonNull
    private static String table(long id, String title) {
        return "{\"id\":" + id + ",\"title\":\"" + title + "\",\"emoji\":\"\",\"ownership\":\"alice\",\"isShared\":false,\"favorite\":false,\"archived\":false}";
    }

    @NonNull
    private Table onlyTable() {
        final var tables = db.getTableDao().getTables(account.getId());
        assertEquals(1, tables.size());
        return tables.get(0);
    }

    private long rowId(long remoteId) {
        final var rowId = db.getRowDao().getRowId(onlyTable().getId(), remoteId);
        assertNotNull(rowId);
        return rowId;
    }

    @NonNull
    private FullData data(long rowRemoteId, long columnRemoteId) {
        final var column = db.getColumnDao().getNotDeletedColumnRemoteIdsAndFullColumns(onlyTable().getId()).get(columnRemoteId);
        final var data = db.getDataDao().getColumnIdAndFullData(rowId(rowRemoteId)).get(column.getColumn().getId());
        assertNotNull(data);
        return data;
    }

    @NonNull
    private Column addColumn(@NonNull Table table, @Nullable Long remoteId, DBStatus status) {
        final var column = new Column();
        column.setAccountId(account.getId());
        column.setTableId(table.getId());
        column.setRemoteId(remoteId);
        column.setTitle("Name");
        column.setDataType(EDataType.TEXT_LINE);
        column.setStatus(status);
        column.setId(db.getColumnDao().insert(column));
        return column;
    }

    @NonNull
    private Row addRow(@NonNull Table table, @Nullable Long remoteId, DBStatus status) {
        final var row = new Row();
        row.setAccountId(account.getId());
        row.setTableId(table.getId());
        row.setRemoteId(remoteId);
        row.setStatus(status);
        row.setId(db.getRowDao().insert(row));
        return row;
    }
}
