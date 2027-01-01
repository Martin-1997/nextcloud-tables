package it.niedermann.nextcloud.tables.repository.sync.changes;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;

import androidx.room.Room;

import org.junit.After;
import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;

import java.util.List;

import it.niedermann.nextcloud.tables.database.TablesDatabase;
import it.niedermann.nextcloud.tables.database.entity.Account;
import it.niedermann.nextcloud.tables.database.entity.Column;
import it.niedermann.nextcloud.tables.database.entity.Row;
import it.niedermann.nextcloud.tables.database.entity.Table;
import it.niedermann.nextcloud.tables.database.entity.UserGroup;
import it.niedermann.nextcloud.tables.database.model.EDataType;
import it.niedermann.nextcloud.tables.database.model.EUserGroupType;
import it.niedermann.nextcloud.tables.database.model.FullData;
import it.niedermann.nextcloud.tables.database.model.TablesVersion;

@RunWith(RobolectricTestRunner.class)
public class RowStoreRelationTest {

    private TablesDatabase db;
    private RowStore rowStore;
    private Row row;
    private Column column;

    @Before
    public void setup() {
        db = Room.inMemoryDatabaseBuilder(RuntimeEnvironment.getApplication(), TablesDatabase.class).allowMainThreadQueries().build();
        rowStore = new RowStore(db);

        final var account = new Account();
        account.setAccountName("alice");
        final long accountId = db.getAccountDao().insert(account);

        final var table = new Table();
        table.setAccountId(accountId);
        table.setTitle("Tasks");
        final long tableId = db.getTableDao().insert(table);

        column = new Column();
        column.setAccountId(accountId);
        column.setTableId(tableId);
        column.setRemoteId(5L);
        column.setDataType(EDataType.RELATION);
        column.setId(db.getColumnDao().insert(column));

        row = new Row();
        row.setAccountId(accountId);
        row.setTableId(tableId);
        row.setRemoteId(6L);
        row.setId(db.getRowDao().insert(row));
    }

    @After
    public void teardown() {
        db.close();
    }

    /// Cells without any value are removed, a linked row is a value
    @Test
    public void linkedRowIsStored() {
        save(7L);
        assertEquals(Long.valueOf(7), db.getDataDao().getColumnIdAndFullData(row.getId()).get(column.getId()).getData().getValue().getRelationRowRemoteId());
        assertEquals(1, db.getLocalChangeDao().getByRow(row.getId()).size());

        save(null);
        assertFalse(db.getDataDao().getColumnIdAndFullData(row.getId()).containsKey(column.getId()));
    }

    /// Users and groups are stored in an own table, they got lost when creating a row
    @Test
    public void newRowKeepsUsers() {
        final var userGroupColumn = new Column();
        userGroupColumn.setAccountId(row.getAccountId());
        userGroupColumn.setTableId(row.getTableId());
        userGroupColumn.setRemoteId(8L);
        userGroupColumn.setDataType(EDataType.USERGROUP);
        userGroupColumn.setId(db.getColumnDao().insert(userGroupColumn));

        final var fullData = new FullData(EDataType.USERGROUP);
        fullData.getData().setColumnId(userGroupColumn.getId());
        fullData.getData().setRemoteColumnId(8L);
        final var bob = new UserGroup("bob", "Bob", EUserGroupType.USER);
        bob.setAccountId(row.getAccountId());
        fullData.setUserGroups(List.of(bob));

        final var newRow = new Row();
        newRow.setAccountId(row.getAccountId());
        newRow.setTableId(row.getTableId());
        rowStore.createLocalRow(newRow, List.of(fullData));

        final var stored = db.getDataDao().getColumnIdAndFullData(newRow.getId()).get(userGroupColumn.getId());
        assertEquals(List.of("bob"), stored.getUserGroups().stream().map(UserGroup::getRemoteId).toList());
    }

    private void save(Long rowRemoteId) {
        final var fullData = new FullData(EDataType.RELATION);
        fullData.getData().setColumnId(column.getId());
        fullData.getData().setRemoteColumnId(5L);
        fullData.getData().getValue().setRelationRowRemoteId(rowRemoteId);
        rowStore.saveLocalEdits(row, List.of(fullData), TablesVersion.V_2_2_1);
    }
}
