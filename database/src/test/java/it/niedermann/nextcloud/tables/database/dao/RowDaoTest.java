package it.niedermann.nextcloud.tables.database.dao;

import static org.junit.Assert.assertEquals;

import androidx.annotation.Nullable;
import androidx.room.Room;

import org.junit.After;
import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;

import it.niedermann.nextcloud.tables.database.DBStatus;
import it.niedermann.nextcloud.tables.database.TablesDatabase;
import it.niedermann.nextcloud.tables.database.entity.Account;
import it.niedermann.nextcloud.tables.database.entity.Column;
import it.niedermann.nextcloud.tables.database.entity.Row;
import it.niedermann.nextcloud.tables.database.entity.Table;
import it.niedermann.nextcloud.tables.database.model.EDataType;

/// Each table must be returned only once, otherwise all of its changes get pushed multiple times.
@RunWith(RobolectricTestRunner.class)
public class RowDaoTest {

    private TablesDatabase db;
    private long accountId;
    private long tableId;

    @Before
    public void setup() {
        db = Room.inMemoryDatabaseBuilder(RuntimeEnvironment.getApplication(), TablesDatabase.class).allowMainThreadQueries().build();
        accountId = db.getAccountDao().insert(new Account());
        final var table = new Table();
        table.setAccountId(accountId);
        table.setRemoteId(1L);
        table.setTitle("Table");
        tableId = db.getTableDao().insert(table);
    }

    @After
    public void teardown() {
        db.close();
    }

    @Test
    public void tablesWithMultipleChangedRowsAreReturnedOnce() {
        for (long i = 1; i <= 3; i++) {
            insertRow(null, DBStatus.LOCAL_EDITED);
            insertRow(10 + i, DBStatus.LOCAL_EDITED);
            insertRow(20 + i, DBStatus.LOCAL_DELETED);
        }

        assertEquals(1, db.getRowDao().getUnchangedTablesHavingLocallyCreatedRows(accountId).size());
        assertEquals(1, db.getRowDao().getUnchangedTablesHavingLocallyEditedRowsOrChangedOrDeletedData(accountId).size());
        assertEquals(1, db.getRowDao().getUnchangedTablesHavingLocallyDeletedRows(accountId).size());
    }

    @Test
    public void tablesWithMultipleChangedColumnsAreReturnedOnce() {
        for (long i = 1; i <= 3; i++) {
            insertColumn(null, DBStatus.LOCAL_EDITED);
            insertColumn(10 + i, DBStatus.LOCAL_EDITED);
            insertColumn(20 + i, DBStatus.LOCAL_DELETED);
        }

        assertEquals(1, db.getColumnDao().getUnchangedTablesHavingLocallyCreatedColumns(accountId).size());
        assertEquals(1, db.getColumnDao().getUnchangedTablesHavingLocallyEditedColumnsOrChangedOrDeletedSelectionOptions(accountId).size());
        assertEquals(1, db.getColumnDao().getUnchangedTablesHavingLocallyDeletedColumns(accountId).size());
    }

    private void insertRow(@Nullable Long remoteId, DBStatus status) {
        final var row = new Row();
        row.setAccountId(accountId);
        row.setTableId(tableId);
        row.setRemoteId(remoteId);
        row.setStatus(status);
        db.getRowDao().insert(row);
    }

    private void insertColumn(@Nullable Long remoteId, DBStatus status) {
        final var column = new Column();
        column.setAccountId(accountId);
        column.setTableId(tableId);
        column.setRemoteId(remoteId);
        column.setStatus(status);
        column.setDataType(EDataType.TEXT_LINE);
        db.getColumnDao().insert(column);
    }
}
