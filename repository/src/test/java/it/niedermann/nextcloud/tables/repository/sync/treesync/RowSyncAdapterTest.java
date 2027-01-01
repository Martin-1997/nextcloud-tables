package it.niedermann.nextcloud.tables.repository.sync.treesync;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import android.content.Context;

import androidx.annotation.NonNull;
import androidx.room.Room;

import com.google.gson.JsonElement;
import com.google.gson.JsonNull;
import com.google.gson.JsonParser;
import com.google.gson.JsonPrimitive;

import org.junit.After;
import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;

import java.time.Instant;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.concurrent.CompletableFuture;
import java.util.function.Function;

import it.niedermann.nextcloud.tables.database.DBStatus;
import it.niedermann.nextcloud.tables.database.TablesDatabase;
import it.niedermann.nextcloud.tables.database.entity.Account;
import it.niedermann.nextcloud.tables.database.entity.Column;
import it.niedermann.nextcloud.tables.database.entity.Data;
import it.niedermann.nextcloud.tables.database.entity.LocalChange;
import it.niedermann.nextcloud.tables.database.entity.Row;
import it.niedermann.nextcloud.tables.database.entity.SelectionOption;
import it.niedermann.nextcloud.tables.database.entity.Table;
import it.niedermann.nextcloud.tables.database.model.EDataType;
import it.niedermann.nextcloud.tables.database.model.FullColumn;
import it.niedermann.nextcloud.tables.database.model.FullData;
import it.niedermann.nextcloud.tables.database.model.TablesVersion;
import it.niedermann.nextcloud.tables.remote.RequestHelper;
import it.niedermann.nextcloud.tables.remote.tablesV1.TablesV1API;
import it.niedermann.nextcloud.tables.remote.shared.model.DataResponseDto;
import it.niedermann.nextcloud.tables.remote.tablesV1.model.FetchRowResponseV1Dto;
import it.niedermann.nextcloud.tables.remote.tablesV1.model.UpdateRowRequestV1Dto;
import it.niedermann.nextcloud.tables.remote.tablesV1.model.UpdateRowResponseV1Dto;
import it.niedermann.nextcloud.tables.repository.sync.changes.RowStore;
import okhttp3.ResponseBody;
import retrofit2.Call;
import retrofit2.Response;

/// Runs against a real (in-memory) database and a fake server behaving like Tables 2.5.0:
/// Updates only touch the sent columns, deleted rows are responded with HTTP 404.
@RunWith(RobolectricTestRunner.class)
public class RowSyncAdapterTest {

    private static final TablesVersion VERSION = new TablesVersion("2.5.0", 2, 5, 0);
    private static final long ROW_REMOTE_ID = 100L;
    private static final long TITLE = 11L;
    private static final long NOTE = 12L;
    private static final long TAGS = 13L;
    private static final long MYSTERY = 14L;

    private TablesDatabase db;
    private RowStore rowStore;
    private FakeServer server;
    private RowSyncAdapter adapter;
    private Account account;
    private Table table;

    @Before
    public void setup() {
        final Context context = RuntimeEnvironment.getApplication();
        db = Room.inMemoryDatabaseBuilder(context, TablesDatabase.class).allowMainThreadQueries().build();
        rowStore = new RowStore(db);
        server = new FakeServer(context);
        adapter = new RowSyncAdapter(new SyncEnvironment(context, db, server), null);

        account = new Account();
        account.setAccountName("alice@localhost");
        account.setUserName("alice");
        account.setUrl("http://localhost");
        account.setTablesVersion(VERSION);
        account.setId(db.getAccountDao().insert(account));

        table = new Table();
        table.setAccountId(account.getId());
        table.setRemoteId(1L);
        table.setTitle("Table");
        table.setId(db.getTableDao().insert(table));

        addColumn(TITLE, EDataType.TEXT_LINE);
        addColumn(NOTE, EDataType.TEXT_LINE);
        final var tagsId = addColumn(TAGS, EDataType.SELECTION_MULTI);
        addColumn(MYSTERY, EDataType.UNKNOWN);

        for (long i = 0; i < 2; i++) {
            final var option = new SelectionOption(i, "Option " + i);
            option.setColumnId(tagsId);
            db.getSelectionOptionDao().insert(option);
        }

        server.put(ROW_REMOTE_ID, TITLE, "\"title\"");
        server.put(ROW_REMOTE_ID, NOTE, "\"note\"");
        server.put(ROW_REMOTE_ID, TAGS, "[0,1]");
        server.put(ROW_REMOTE_ID, MYSTERY, "{\"foo\":[1,2]}");
        pull();
    }

    @After
    public void teardown() {
        db.close();
    }

    @Test
    public void pushesOnlyTheChangedCell() {
        edit(TITLE, "mine");
        sync();

        assertEquals(List.of(Map.of(TITLE, new JsonPrimitive("mine"))), server.updates);
        assertSynchronized();
    }

    @Test
    public void savingWithoutChangesPushesNothing() {
        rowStore.saveLocalEdits(row(), data().values(), VERSION);

        assertSynchronized();
        sync();
        assertTrue(server.updates.isEmpty());
    }

    @Test
    public void mergesChangesOfDifferentCells() {
        edit(TITLE, "mine");
        server.put(ROW_REMOTE_ID, NOTE, "\"theirs\"");
        sync();

        assertEquals("\"mine\"", server.get(ROW_REMOTE_ID, TITLE));
        assertEquals("\"theirs\"", server.get(ROW_REMOTE_ID, NOTE));
        assertEquals("mine", text(TITLE));
        assertEquals("theirs", text(NOTE));
        assertSynchronized();
    }

    @Test
    public void sameCellChangedOnBothSides_nothingIsOverwritten() {
        edit(TITLE, "mine");
        edit(NOTE, "my note");
        server.put(ROW_REMOTE_ID, TITLE, "\"theirs\"");
        sync();

        assertEquals("\"theirs\"", server.get(ROW_REMOTE_ID, TITLE));
        assertEquals("mine", text(TITLE));
        assertEquals("Other cells of the same row must not be blocked", "\"my note\"", server.get(ROW_REMOTE_ID, NOTE));

        final var conflict = onlyChange();
        assertTrue(conflict.isConflict());
        assertEquals("\"theirs\"", conflict.getServerValue());
        assertEquals(DBStatus.LOCAL_EDITED, row().getStatus());

        sync();
        assertEquals("Still undecided", "\"theirs\"", server.get(ROW_REMOTE_ID, TITLE));
        assertEquals("mine", text(TITLE));
    }

    @Test
    public void conflict_keepLocalValue() {
        edit(TITLE, "mine");
        server.put(ROW_REMOTE_ID, TITLE, "\"theirs\"");
        sync();

        rowStore.keepLocalValue(account.getId(), onlyChange(), column(TITLE), VERSION);
        sync();

        assertEquals("\"mine\"", server.get(ROW_REMOTE_ID, TITLE));
        assertEquals("mine", text(TITLE));
        assertSynchronized();
    }

    @Test
    public void conflict_keepLocalValue_asksAgainIfServerChangedAgain() {
        edit(TITLE, "mine");
        server.put(ROW_REMOTE_ID, TITLE, "\"theirs\"");
        sync();

        rowStore.keepLocalValue(account.getId(), onlyChange(), column(TITLE), VERSION);
        server.put(ROW_REMOTE_ID, TITLE, "\"theirs, again\"");
        sync();

        assertEquals("\"theirs, again\"", server.get(ROW_REMOTE_ID, TITLE));
        assertTrue(onlyChange().isConflict());
    }

    @Test
    public void conflict_useServerValue() {
        edit(TITLE, "mine");
        server.put(ROW_REMOTE_ID, TITLE, "\"theirs\"");
        sync();

        rowStore.useServerValue(account.getId(), onlyChange(), column(TITLE), VERSION);

        assertEquals("theirs", text(TITLE));
        assertSynchronized();
        sync();
        assertTrue(server.updates.isEmpty());
    }

    @Test
    public void conflict_outdatedDecisionIsIgnored() {
        edit(TITLE, "mine");
        server.put(ROW_REMOTE_ID, TITLE, "\"theirs\"");
        sync();
        final var displayed = onlyChange();

        server.put(ROW_REMOTE_ID, TITLE, "\"something else\"");
        sync();
        rowStore.useServerValue(account.getId(), displayed, column(TITLE), VERSION);

        assertEquals("mine", text(TITLE));
        assertTrue(onlyChange().isConflict());
    }

    @Test
    public void sameChangeOnBothSidesIsNoConflict() {
        edit(TITLE, "same");
        server.put(ROW_REMOTE_ID, TITLE, "\"same\"");
        sync();

        assertTrue(server.updates.isEmpty());
        assertSynchronized();
    }

    @Test
    public void clearedCellIsPushed() {
        edit(TITLE, null);
        sync();

        assertEquals(List.of(Map.of(TITLE, JsonNull.INSTANCE)), server.updates);
        assertNull(text(TITLE));
        assertSynchronized();
    }

    @Test
    public void orderOfSelectionOptionsIsNoChange() {
        final var tags = data().get(column(TAGS).getColumn().getId());
        tags.setSelectionOptions(List.of(tags.getSelectionOptions().get(1), tags.getSelectionOptions().get(0)));
        rowStore.saveLocalEdits(row(), List.of(tags), VERSION);

        assertSynchronized();
    }

    @Test
    public void unsupportedTypesAreNeverSent() {
        edit(MYSTERY, "broken");
        edit(TITLE, "mine");
        sync();

        assertEquals(List.of(Map.of(TITLE, new JsonPrimitive("mine"))), server.updates);
        assertEquals("{\"foo\":[1,2]}", server.get(ROW_REMOTE_ID, MYSTERY));
    }

    @Test
    public void editWhilePushingIsNotLost() {
        edit(TITLE, "first");
        server.beforeUpdateReturns = () -> edit(TITLE, "second");
        sync();

        assertEquals("\"first\"", server.get(ROW_REMOTE_ID, TITLE));
        assertEquals("second", text(TITLE));
        assertEquals(DBStatus.LOCAL_EDITED, row().getStatus());

        server.beforeUpdateReturns = () -> {
        };
        sync();

        assertEquals("\"second\"", server.get(ROW_REMOTE_ID, TITLE));
        assertSynchronized();
    }

    @Test
    public void editWhilePullingIsNotLost() {
        server.beforeRowsReturn = () -> edit(TITLE, "mine");
        pull();
        server.beforeRowsReturn = () -> {
        };

        assertEquals("mine", text(TITLE));
        assertEquals(DBStatus.LOCAL_EDITED, row().getStatus());
        sync();
        assertEquals("\"mine\"", server.get(ROW_REMOTE_ID, TITLE));
    }

    @Test
    public void rowCreatedWhilePullingIsNotLost() {
        final var created = new Row();
        created.setAccountId(account.getId());
        created.setTableId(table.getId());
        created.setStatus(DBStatus.LOCAL_EDITED);
        created.setCreatedAt(Instant.now());
        server.beforeRowsReturn = () -> created.setId(db.getRowDao().insert(created));
        pull();

        assertNotNull(db.getRowDao().get(created.getId()));
    }

    @Test
    public void uneditedRowDeletedOnServerIsRemoved() {
        final var id = row().getId();
        server.rows.clear();
        sync();

        assertNull(db.getRowDao().get(id));
    }

    @Test
    public void editedRowDeletedOnServer_isKeptUntilTheUserDecides() {
        edit(TITLE, "mine");
        final var id = row().getId();
        server.rows.clear();
        sync();

        assertEquals("mine", text(TITLE));
        assertTrue(onlyChange().isRowDeletedOnServer());
        assertTrue(server.updates.isEmpty());

        rowStore.discardDeletedRow(id);
        assertNull(db.getRowDao().get(id));
    }

    @Test
    public void editedRowDeletedOnServer_restore() {
        edit(TITLE, "mine");
        final var id = row().getId();
        server.rows.clear();
        sync();

        rowStore.restoreDeletedRow(id);

        final var toCreate = db.getRowDao().getLocallyCreatedRows(account.getId(), table.getId());
        assertEquals(1, toCreate.size());
        assertEquals(id, toCreate.get(0).getRow().getId());
        assertEquals(4, toCreate.get(0).getFullData().size());
        assertTrue(db.getLocalChangeDao().getByRow(id).isEmpty());
    }

    @Test
    public void editWhileCreatingIsNotLost() {
        final var row = new Row();
        row.setAccountId(account.getId());
        row.setTableId(table.getId());
        row.setStatus(DBStatus.LOCAL_EDITED);
        row.setId(db.getRowDao().insert(row));
        final var title = newData(TITLE, "before");
        rowStore.saveLocalEdits(row, List.of(title), VERSION);

        final var creation = rowStore.prepareCreation(row.getId(), VERSION);
        assertNotNull(creation);
        rowStore.saveLocalEdits(row, List.of(newData(TITLE, "after")), VERSION);
        rowStore.creationSucceeded(row.getId(), 200L, creation);

        assertEquals(DBStatus.LOCAL_EDITED, db.getRowDao().get(row.getId()).getStatus());
        server.put(200L, TITLE, "\"before\"");
        sync();

        assertEquals("No false conflict with the value we created ourselves", "\"after\"", server.get(200L, TITLE));
        assertEquals(DBStatus.VOID, db.getRowDao().get(row.getId()).getStatus());
    }

    @Test
    public void cellMissingOnServerIsRemoved() {
        server.rows.get(ROW_REMOTE_ID).remove(NOTE);
        pull();

        assertFalse(data().containsKey(column(NOTE).getColumn().getId()));
        assertEquals("title", text(TITLE));
    }

    private long addColumn(long remoteId, @NonNull EDataType dataType) {
        final var column = new Column();
        column.setAccountId(account.getId());
        column.setTableId(table.getId());
        column.setRemoteId(remoteId);
        column.setTitle("Column " + remoteId);
        column.setDataType(dataType);
        return db.getColumnDao().insert(column);
    }

    private void sync() {
        adapter.pushLocalUpdates(account, table).join();
        pull();
    }

    private void pull() {
        adapter.pullRemoteChanges(account, table).join();
    }

    private void edit(long columnRemoteId, String value) {
        rowStore.saveLocalEdits(row(), List.of(newData(columnRemoteId, value)), VERSION);
    }

    private FullData newData(long columnRemoteId, String value) {
        final var column = column(columnRemoteId).getColumn();
        final var fullData = new FullData(column.getDataType());
        final Data data = fullData.getData();
        data.setColumnId(column.getId());
        data.setRemoteColumnId(columnRemoteId);
        data.getValue().setStringValue(value);
        return fullData;
    }

    private FullColumn column(long remoteId) {
        return db.getColumnDao().getNotDeletedColumnRemoteIdsAndFullColumns(table.getId()).get(remoteId);
    }

    private Row row() {
        return db.getRowDao().get(db.getRowDao().getRowId(table.getId(), ROW_REMOTE_ID));
    }

    private Map<Long, FullData> data() {
        return db.getDataDao().getColumnIdAndFullData(row().getId());
    }

    private String text(long columnRemoteId) {
        final var fullData = data().get(column(columnRemoteId).getColumn().getId());
        return fullData == null ? null : fullData.getData().getValue().getStringValue();
    }

    private LocalChange onlyChange() {
        final var changes = db.getLocalChangeDao().getByRow(row().getId());
        assertEquals(1, changes.size());
        return changes.get(0);
    }

    private void assertSynchronized() {
        assertTrue(db.getLocalChangeDao().getByRow(row().getId()).isEmpty());
        assertEquals(DBStatus.VOID, row().getStatus());
    }

    private static class FakeServer extends RequestHelper {

        private final Map<Long, Map<Long, JsonElement>> rows = new TreeMap<>();
        private final List<Map<Long, JsonElement>> updates = new ArrayList<>();
        private final TablesV1API api = mock(TablesV1API.class);
        private Runnable beforeUpdateReturns = () -> {
        };
        private Runnable beforeRowsReturn = () -> {
        };

        private FakeServer(@NonNull Context context) {
            super(context);

            when(api.getRow(anyLong())).thenAnswer(invocation -> {
                final long id = invocation.getArgument(0);
                return rows.containsKey(id) ? respond(Response.success(toDto(id))) : respond(notFound());
            });

            when(api.getRows(anyLong(), anyInt(), anyInt())).thenAnswer(invocation -> {
                final var body = rows.keySet().stream().map(this::toDto).toList();
                beforeRowsReturn.run();
                return respond(Response.success(body));
            });

            when(api.updateRow(anyLong(), any())).thenAnswer(invocation -> {
                final long id = invocation.getArgument(0);
                final UpdateRowRequestV1Dto request = invocation.getArgument(1);
                updates.add(request.data());
                rows.get(id).putAll(request.data());
                beforeUpdateReturns.run();
                return respond(Response.success(new UpdateRowResponseV1Dto(id)));
            });
        }

        private void put(long rowId, long columnId, String json) {
            rows.computeIfAbsent(rowId, id -> new TreeMap<>()).put(columnId, JsonParser.parseString(json));
        }

        private String get(long rowId, long columnId) {
            return rows.get(rowId).get(columnId).toString();
        }

        private FetchRowResponseV1Dto toDto(long id) {
            final Collection<DataResponseDto> data = rows.get(id).entrySet().stream()
                    .map(entry -> new DataResponseDto(entry.getKey(), entry.getValue()))
                    .toList();
            return new FetchRowResponseV1Dto(id, "alice", Instant.EPOCH, "alice", Instant.EPOCH, List.copyOf(data));
        }

        private static <T> Response<T> notFound() {
            return Response.error(404, ResponseBody.create("{}", null));
        }

        @SuppressWarnings("unchecked")
        private static <T> Call<T> respond(@NonNull Response<T> response) throws Exception {
            final Call<T> call = mock(Call.class);
            when(call.execute()).thenReturn(response);
            return call;
        }

        @NonNull
        @Override
        public <T> CompletableFuture<Response<T>> executeTablesV1Request(@NonNull Account account,
                                                                         @NonNull Function<TablesV1API, Call<T>> callFactory) {
            try {
                return CompletableFuture.completedFuture(callFactory.apply(api).execute());
            } catch (Exception e) {
                return CompletableFuture.failedFuture(e);
            }
        }
    }
}
