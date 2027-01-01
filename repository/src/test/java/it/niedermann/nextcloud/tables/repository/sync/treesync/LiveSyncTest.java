package it.niedermann.nextcloud.tables.repository.sync.treesync;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;
import static org.junit.Assume.assumeNotNull;

import androidx.annotation.NonNull;
import androidx.room.Room;

import org.junit.After;
import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;

import java.util.List;
import java.util.Objects;

import it.niedermann.nextcloud.tables.database.DBStatus;
import it.niedermann.nextcloud.tables.database.TablesDatabase;
import it.niedermann.nextcloud.tables.database.entity.Account;
import it.niedermann.nextcloud.tables.database.entity.Column;
import it.niedermann.nextcloud.tables.database.entity.Row;
import it.niedermann.nextcloud.tables.database.entity.Table;
import it.niedermann.nextcloud.tables.database.model.EDataType;
import it.niedermann.nextcloud.tables.database.model.FullData;
import it.niedermann.nextcloud.tables.repository.sync.changes.RowStore;

/// Two devices of the same user synchronize with a real server.
///
/// Only runs if the environment variables `TABLES_LIVE_TEST_URL`, `TABLES_LIVE_TEST_USER` and
/// `TABLES_LIVE_TEST_PASSWORD` point to a **test** instance.
@RunWith(RobolectricTestRunner.class)
public class LiveSyncTest {

    private Device phone;
    private Device tablet;
    private String tableTitle;

    @Before
    public void setup() {
        assumeNotNull(System.getenv("TABLES_LIVE_TEST_URL"));
        phone = new Device();
        tablet = new Device();
        tableTitle = "Live test " + System.nanoTime();

        // Capabilities must be known before something can be pushed
        phone.sync();

        final var table = new Table();
        table.setAccountId(phone.account().getId());
        table.setTitle(tableTitle);
        table.setEmoji("");
        table.setStatus(DBStatus.LOCAL_EDITED);
        phone.db.getTableDao().insert(table);
        phone.addColumn("A", EDataType.TEXT_LINE);
        phone.addColumn("B", EDataType.TEXT_LINE);
        phone.sync();
    }

    @After
    public void teardown() {
        if (phone != null) {
            final var table = phone.table();
            table.setStatus(DBStatus.LOCAL_DELETED);
            phone.db.getTableDao().update(table);
            phone.sync();
            phone.db.close();
            tablet.db.close();
        }
    }

    @Test
    public void synchronizesTwoDevices() {
        phone.createRow("a", "b");
        phone.sync();
        tablet.sync();
        assertEquals("a", tablet.text("A"));
        assertEquals("b", tablet.text("B"));

        // Different cells
        phone.edit("A", "a phone");
        tablet.edit("B", "b tablet");
        phone.sync();
        tablet.sync();
        phone.sync();
        for (final var device : List.of(phone, tablet)) {
            assertEquals("a phone", device.text("A"));
            assertEquals("b tablet", device.text("B"));
            assertEquals(DBStatus.VOID, device.row().getStatus());
        }

        // Clear a cell
        phone.edit("B", null);
        phone.sync();
        tablet.sync();
        assertNull(tablet.text("B"));

        // Same cell
        phone.edit("A", "phone wins?");
        tablet.edit("A", "tablet wins?");
        phone.sync();
        tablet.sync();
        phone.sync();
        assertEquals("phone wins?", phone.text("A"));
        assertEquals("tablet wins?", tablet.text("A"));

        final var conflict = tablet.db.getLocalChangeDao().getByRow(tablet.row().getId()).get(0);
        assertTrue(conflict.isConflict());
        tablet.rowStore.keepLocalValue(tablet.account().getId(), conflict, tablet.column("A"), tablet.account().getTablesVersion());
        tablet.sync();
        phone.sync();
        assertEquals("tablet wins?", phone.text("A"));

        // Row deleted on the other device while being edited
        final var tabletRow = tablet.row();
        tablet.edit("A", "edited");
        final var phoneRow = phone.row();
        phoneRow.setStatus(DBStatus.LOCAL_DELETED);
        phone.db.getRowDao().update(phoneRow);
        phone.sync();
        tablet.sync();
        assertTrue(tablet.db.getLocalChangeDao().getByRow(tabletRow.getId()).get(0).isRowDeletedOnServer());

        tablet.rowStore.restoreDeletedRow(tabletRow.getId());
        tablet.sync();
        phone.sync();
        assertEquals("edited", phone.text("A"));
        assertFalse(Objects.equals(tabletRow.getRemoteId(), tablet.row().getRemoteId()));
    }

    @Test
    public void rowsCreatedOfflineAreNotDuplicated() {
        phone.createRow("1", "1");
        phone.createRow("2", "2");
        phone.createRow("3", "3");
        phone.sync();
        tablet.sync();

        assertEquals(3, phone.db.getRowDao().getIdsOfPushedRows(phone.table().getId()).size());
        assertEquals(3, tablet.db.getRowDao().getIdsOfPushedRows(tablet.table().getId()).size());
    }

    @Test
    public void deletedColumnDisappearsOnTheOtherDevice() {
        tablet.sync();
        assertEquals(2, tablet.db.getColumnDao().getNotDeletedColumns(tablet.table().getId()).size());

        final var column = phone.column("B").getColumn();
        column.setStatus(DBStatus.LOCAL_DELETED);
        phone.db.getColumnDao().update(column);
        phone.sync();
        tablet.sync();

        assertEquals(1, tablet.db.getColumnDao().getNotDeletedColumns(tablet.table().getId()).size());
    }

    @Test
    public void rowDeletedOnBothDevicesDoesNotBlockTheSynchronization() {
        phone.createRow("a", "b");
        phone.sync();
        tablet.sync();

        for (final var device : List.of(phone, tablet)) {
            final var row = device.row();
            row.setStatus(DBStatus.LOCAL_DELETED);
            device.db.getRowDao().update(row);
        }
        phone.sync();
        tablet.sync();

        assertTrue(tablet.db.getRowDao().getIdsOfPushedRows(tablet.table().getId()).isEmpty());
    }

    private class Device {

        private final TablesDatabase db = Room.inMemoryDatabaseBuilder(RuntimeEnvironment.getApplication(), TablesDatabase.class).allowMainThreadQueries().build();
        private final RowStore rowStore = new RowStore(db);
        private final AccountSyncAdapter adapter;
        private final long accountId;

        private Device() {
            final var user = System.getenv("TABLES_LIVE_TEST_USER");
            final var url = System.getenv("TABLES_LIVE_TEST_URL");
            final var context = RuntimeEnvironment.getApplication();
            adapter = new AccountSyncAdapter(new SyncEnvironment(context, db, new LiveRequestHelper(context, url, user, System.getenv("TABLES_LIVE_TEST_PASSWORD"))), null);

            final var account = new Account();
            account.setAccountName(user);
            account.setUserName(user);
            account.setUrl(url);
            accountId = db.getAccountDao().insert(account);
        }

        /// Same order as in [TreeSyncScheduler]
        private void sync() {
            final var account = account();
            if (account.getTablesVersion() != null) {
                adapter.pushLocalDeletions(account, account).join();
                adapter.pushLocalCreations(account, account).join();
                adapter.pushLocalUpdates(account, account).join();
                adapter.pushChildChangesWithoutChangedParent(account).join();
            }
            adapter.pullRemoteChanges(account, account).join();
        }

        private Account account() {
            return db.getAccountDao().getAccountById(accountId);
        }

        private Table table() {
            try (final var cursor = db.getOpenHelper().getReadableDatabase().query("SELECT id FROM `Table` WHERE title = '" + tableTitle + "'")) {
                assertTrue(cursor.moveToFirst());
                return db.getTableDao().getTable(cursor.getLong(0));
            }
        }

        private void addColumn(@NonNull String title, @NonNull EDataType dataType) {
            final var column = new Column();
            column.setAccountId(accountId);
            column.setTableId(table().getId());
            column.setTitle(title);
            column.setDescription("");
            column.setDataType(dataType);
            column.setStatus(DBStatus.LOCAL_EDITED);
            db.getColumnDao().insert(column);
        }

        private it.niedermann.nextcloud.tables.database.model.FullColumn column(@NonNull String title) {
            return db.getColumnDao().getNotDeletedColumns(table().getId()).stream()
                    .filter(column -> title.equals(column.getColumn().getTitle()))
                    .findAny().orElseThrow();
        }

        private void createRow(String a, String b) {
            final var row = new Row();
            row.setAccountId(accountId);
            row.setTableId(table().getId());
            row.setStatus(DBStatus.LOCAL_EDITED);
            row.setId(db.getRowDao().insert(row));
            rowStore.saveLocalEdits(row, List.of(data("A", a), data("B", b)), account().getTablesVersion());
        }

        private FullData data(@NonNull String title, String value) {
            final var column = column(title).getColumn();
            final var fullData = new FullData(column.getDataType());
            fullData.getData().setColumnId(column.getId());
            fullData.getData().setRemoteColumnId(column.getRemoteId());
            fullData.getData().getValue().setStringValue(value);
            return fullData;
        }

        private void edit(@NonNull String title, String value) {
            rowStore.saveLocalEdits(row(), List.of(data(title, value)), account().getTablesVersion());
        }

        private Row row() {
            final var ids = db.getRowDao().getIdsOfPushedRows(table().getId());
            assertEquals(1, ids.size());
            return db.getRowDao().get(ids.get(0));
        }

        private String text(@NonNull String title) {
            final var fullData = db.getDataDao().getColumnIdAndFullData(row().getId()).get(column(title).getColumn().getId());
            return fullData == null ? null : fullData.getData().getValue().getStringValue();
        }
    }
}
