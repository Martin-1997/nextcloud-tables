package it.niedermann.nextcloud.tables.database.dao;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;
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
import java.util.Map;
import java.util.Set;

import it.niedermann.nextcloud.tables.database.DBStatus;
import it.niedermann.nextcloud.tables.database.TablesDatabase;
import it.niedermann.nextcloud.tables.database.entity.Account;
import it.niedermann.nextcloud.tables.database.entity.Column;
import it.niedermann.nextcloud.tables.database.entity.Row;
import it.niedermann.nextcloud.tables.database.entity.Table;
import it.niedermann.nextcloud.tables.database.model.EDataType;

@RunWith(RobolectricTestRunner.class)
public class TableAndColumnDaoTest {

    private TablesDatabase db;
    private long alice;
    private long bob;

    @Before
    public void setup() {
        db = Room.inMemoryDatabaseBuilder(RuntimeEnvironment.getApplication(), TablesDatabase.class).allowMainThreadQueries().build();
        alice = insertAccount("alice");
        bob = insertAccount("bob");
    }

    @After
    public void teardown() {
        db.close();
    }

    @Test
    public void findsLocalChangesOfTables() {
        final var unchanged = insertTable(alice, 1L, DBStatus.VOID);
        final var created = insertTable(alice, null, DBStatus.LOCAL_EDITED);
        final var edited = insertTable(alice, 2L, DBStatus.LOCAL_EDITED);
        final var deleted = insertTable(alice, 3L, DBStatus.LOCAL_DELETED);
        insertTable(bob, null, DBStatus.LOCAL_EDITED);

        assertEquals(List.of(created), ids(db.getTableDao().getLocallyCreatedTables(alice)));
        assertEquals(List.of(edited), ids(db.getTableDao().getLocallyEditedTables(alice)));
        assertEquals(List.of(deleted), ids(db.getTableDao().getLocallyDeletedTables(alice)));
        assertEquals(Set.of(unchanged, created, edited, deleted), Set.copyOf(ids(db.getTableDao().getTables(alice))));
    }

    @Test
    public void deletesOnlyTablesWhichAreMissingOnTheServer() {
        final var kept = insertTable(alice, 1L, DBStatus.VOID);
        insertTable(alice, 2L, DBStatus.VOID);
        final var created = insertTable(alice, null, DBStatus.LOCAL_EDITED);
        final var ofOtherAccount = insertTable(bob, 2L, DBStatus.VOID);

        db.getTableDao().deleteExcept(alice, Set.of(1L));

        assertEquals(List.of(kept, created), ids(db.getTableDao().getTables(alice)));
        assertEquals(List.of(ofOtherAccount), ids(db.getTableDao().getTables(bob)));
    }

    @Test
    public void keepsEverythingThatHasNotBeenPushed_ifTheServerIsEmpty() {
        final var created = insertTable(alice, null, DBStatus.LOCAL_EDITED);
        insertTable(alice, 1L, DBStatus.VOID);
        final var createdColumn = insertColumn(created, null, DBStatus.LOCAL_EDITED);
        insertColumn(created, 11L, DBStatus.VOID);

        db.getTableDao().deleteExcept(alice, Set.of());
        db.getColumnDao().deleteExcept(created, Set.of());

        assertEquals(List.of(created), ids(db.getTableDao().getTables(alice)));
        assertEquals(List.of(createdColumn), db.getColumnDao().getNotDeletedColumns(created).stream().map(column -> column.getColumn().getId()).toList());
    }

    @Test
    public void remoteIdsBelongToOneAccount() {
        final var ofAlice = insertTable(alice, 1L, DBStatus.VOID);
        final var ofBob = insertTable(bob, 1L, DBStatus.VOID);

        assertEquals(Map.of(1L, ofAlice), db.getTableDao().getTableRemoteAndLocalIds(alice, Set.of(1L, 2L)));
        assertEquals(Map.of(1L, ofBob), db.getTableDao().getTableRemoteAndLocalIds(bob, Set.of(1L, 2L)));
    }

    @Test
    public void findsLocalChangesOfColumns() {
        final var tableId = insertTable(alice, 1L, DBStatus.VOID);
        final var unchanged = insertColumn(tableId, 11L, DBStatus.VOID);
        final var created = insertColumn(tableId, null, DBStatus.LOCAL_EDITED);
        final var edited = insertColumn(tableId, 12L, DBStatus.LOCAL_EDITED);
        final var deleted = insertColumn(tableId, 13L, DBStatus.LOCAL_DELETED);

        assertEquals(created, db.getColumnDao().getLocallyCreatedColumns(alice, tableId).get(0).getColumn().getId());
        assertEquals(edited, db.getColumnDao().getLocallyEditedColumns(alice, tableId).get(0).getColumn().getId());
        assertEquals(deleted, db.getColumnDao().getLocallyDeletedColumns(alice, tableId).get(0).getColumn().getId());
        assertEquals(Set.of(unchanged, created, edited), Set.copyOf(db.getColumnDao().getNotDeletedColumns(tableId).stream().map(column -> column.getColumn().getId()).toList()));
    }

    @Test
    public void deletesOnlyColumnsWhichAreMissingOnTheServer() {
        final var tableId = insertTable(alice, 1L, DBStatus.VOID);
        insertColumn(tableId, 11L, DBStatus.VOID);
        insertColumn(tableId, 12L, DBStatus.VOID);
        insertColumn(tableId, null, DBStatus.LOCAL_EDITED);

        db.getColumnDao().deleteExcept(tableId, Set.of(11L));

        assertEquals(2, db.getColumnDao().getNotDeletedColumns(tableId).size());
        assertEquals(Set.of(11L), db.getColumnDao().getColumnRemoteAndLocalIds(tableId, Set.of(11L, 12L)).keySet());
    }

    @Test
    public void deletingATableDeletesItsContent() {
        final var tableId = insertTable(alice, 1L, DBStatus.VOID);
        insertColumn(tableId, 11L, DBStatus.VOID);
        final var row = new Row();
        row.setAccountId(alice);
        row.setTableId(tableId);
        final var rowId = db.getRowDao().insert(row);

        db.getTableDao().delete(db.getTableDao().getTable(tableId));

        assertNull(db.getRowDao().get(rowId));
        assertTrue(db.getColumnDao().getColumns().isEmpty());
    }

    private long insertAccount(@NonNull String name) {
        final var account = new Account();
        account.setAccountName(name);
        account.setUserName(name);
        return db.getAccountDao().insert(account);
    }

    private long insertTable(long accountId, @Nullable Long remoteId, @Nullable DBStatus status) {
        final var table = new Table();
        table.setAccountId(accountId);
        table.setRemoteId(remoteId);
        table.setTitle("Table");
        table.setStatus(status);
        return db.getTableDao().insert(table);
    }

    private long insertColumn(long tableId, @Nullable Long remoteId, @Nullable DBStatus status) {
        final var column = new Column();
        column.setAccountId(alice);
        column.setTableId(tableId);
        column.setRemoteId(remoteId);
        column.setTitle("Column");
        column.setDataType(EDataType.TEXT_LINE);
        column.setStatus(status);
        return db.getColumnDao().insert(column);
    }

    @NonNull
    private static List<Long> ids(@NonNull List<Table> tables) {
        return tables.stream().map(Table::getId).toList();
    }
}
