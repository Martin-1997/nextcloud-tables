package it.niedermann.nextcloud.tables.database;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;

import android.content.Context;
import android.database.sqlite.SQLiteDatabase;

import com.google.gson.JsonParser;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

import it.niedermann.nextcloud.tables.database.entity.LocalChange;
import it.niedermann.nextcloud.tables.database.entity.UserGroup;
import it.niedermann.nextcloud.tables.database.model.EUserGroupType;

/// Opens databases of former app versions the same way the app does
@RunWith(RobolectricTestRunner.class)
public class MigrationTest {

    private static final Path SCHEMAS = Path.of("schemas", "it.niedermann.nextcloud.tables.database.TablesDatabase");

    private final Context context = RuntimeEnvironment.getApplication();

    @Test
    public void from6To7_keepsEditedRowsAndMarksTheirCellsAsChanged() throws IOException {
        final var name = "migration-6-7.sqlite";

        try (final var old = createDatabase(name, 6)) {
            old.execSQL("PRAGMA foreign_keys = OFF");
            insert(old, "Row", "id, accountId, tableId, remoteId, status", "1, 1, 1, 100, 'LOCAL_EDITED'");
            insert(old, "Row", "id, accountId, tableId, remoteId, status", "2, 1, 1, 200, NULL");
            insert(old, "Row", "id, accountId, tableId, remoteId, status", "3, 1, 1, NULL, 'LOCAL_EDITED'");
            insert(old, "Data", "id, rowId, columnId, remoteColumnId, stringValue", "1, 1, 1, 11, 'edited'");
            insert(old, "Data", "id, rowId, columnId, remoteColumnId, stringValue", "2, 2, 1, 11, 'synchronized'");
            insert(old, "Data", "id, rowId, columnId, remoteColumnId, stringValue", "3, 3, 1, 11, 'created'");
        }

        final var db = TablesDatabase.create(context, name);
        try (final var cursor = db.getOpenHelper().getReadableDatabase().query("SELECT stringValue FROM Data ORDER BY id")) {
            cursor.moveToFirst();
            assertEquals("Nothing must get lost", 3, cursor.getCount());
            assertEquals("edited", cursor.getString(0));
        }

        final List<LocalChange> changes = runAsync(() -> db.getLocalChangeDao().getByRow(1));
        assertEquals(1, changes.size());
        assertEquals(1, changes.get(0).getColumnId());
        assertEquals(1, changes.get(0).getRevision());
        assertFalse("It's unknown what the cell looked like before", changes.get(0).isBaseKnown());
        assertFalse(changes.get(0).isConflict());
        assertNull(changes.get(0).getServerValue());
        assertEquals(List.of(), runAsync(() -> db.getLocalChangeDao().getByRow(2)));
        assertEquals(List.of(), runAsync(() -> db.getLocalChangeDao().getByRow(3)));
        db.close();
    }

    @Test
    public void from7To8_keepsUserGroupsAndAllowsGroupsWithTheIdOfAUser() throws IOException {
        final var name = "migration-7-8.sqlite";

        try (final var old = createDatabase(name, 7)) {
            old.execSQL("PRAGMA foreign_keys = OFF");
            insert(old, "Account", "id, accountName, color, nextcloudVersion", "1, 'alice', 0, NULL");
            insert(old, "UserGroup", "id, accountId, remoteId, type", "1, 1, 'admin', 0");
        }

        final var db = TablesDatabase.create(context, name);
        final var user = new UserGroup("admin", "Administrator", EUserGroupType.USER);
        user.setAccountId(1);
        final var group = new UserGroup("admin", null, EUserGroupType.GROUP);
        group.setAccountId(1);

        assertEquals(Long.valueOf(1), runAsync(() -> db.getUserGroupDao().upsertAndGetId(user)));
        assertEquals(Long.valueOf(2), runAsync(() -> db.getUserGroupDao().upsertAndGetId(group)));
        assertEquals(Long.valueOf(2), runAsync(() -> db.getUserGroupDao().upsertAndGetId(group)));
        db.close();
    }

    @Test
    public void from10To11_keepsTablesRowsAndTheCurrentTable() throws IOException {
        final var name = "migration-10-11.sqlite";

        try (final var old = createDatabase(name, 10)) {
            old.execSQL("PRAGMA foreign_keys = OFF");
            insert(old, "Account", "id, accountName, color, nextcloudVersion, currentTable", "1, 'alice', 0, NULL, 1");
            insert(old, "Table", "id, accountId, remoteId, title, isShared, `read`, `create`, `update`, `delete`, manage", "1, 1, 10, 'Tasks', 0, 1, 1, 1, 1, 1");
            insert(old, "Row", "id, accountId, tableId, remoteId, status", "1, 1, 1, NULL, 'LOCAL_EDITED'");
        }

        final var db = TablesDatabase.create(context, name);
        final var table = runAsync(() -> db.getTableDao().getTable(1));
        assertEquals("Tasks", table.getTitle());
        assertFalse(table.isViewOnly());
        final var account = runAsync(() -> db.getAccountDao().getAccountById(1));
        assertEquals(Long.valueOf(1), account.getCurrentTable());
        assertNull(account.getCurrentView());
        final var row = runAsync(() -> db.getRowDao().get(1));
        assertNull(row.getCreatedInView());
        assertEquals(List.of(), runAsync(() -> db.getSavedViewDao().getByTable(1)));
        db.close();
    }

    @Test
    public void requestsCapabilitiesAgainForActivities() throws IOException {
        final var name = "migration-12.sqlite";
        try (final var old = createDatabase(name, 12)) {
            insert(old, "Account", "id, accountName, color, nextcloudVersion, capabilities_eTag, user_eTag", "1, 'alice', 0, NULL, 'a', 'b'");
        }

        final var db = TablesDatabase.create(context, name);
        final var account = runAsync(() -> db.getAccountDao().getAccountById(1));
        assertFalse(account.isActivityEnabled());
        assertNull(account.getCapabilitiesETag());
        assertEquals("b", account.getUserSynchronizationContext().eTag());
        db.close();
    }

    /// There is no fallback, so a missing migration would make the app unusable
    @Test
    public void upgradesFromAllVersions() throws IOException {
        final var current = Integer.parseInt(Files.list(SCHEMAS)
                .map(file -> file.getFileName().toString().replace(".json", ""))
                .max(java.util.Comparator.comparingInt(Integer::parseInt))
                .orElseThrow());

        for (int version = 1; version < current; version++) {
            final var name = "upgrade-" + version + ".sqlite";
            createDatabase(name, version).close();
            final var db = TablesDatabase.create(context, name);
            assertEquals("Version " + version, current, (int) runAsync(() -> db.getOpenHelper().getWritableDatabase().getVersion()));
            db.close();
        }
    }

    private <T> T runAsync(java.util.function.Supplier<T> supplier) {
        return java.util.concurrent.CompletableFuture.supplyAsync(supplier).join();
    }

    private void insert(SQLiteDatabase db, String table, String columns, String values) {
        db.execSQL("INSERT INTO `" + table + "` (" + columns + ") VALUES (" + values + ")");
    }

    /// Creates an empty database from the exported schema of the given version
    private SQLiteDatabase createDatabase(String name, int version) throws IOException {
        final var file = context.getDatabasePath(name);
        Files.createDirectories(file.getParentFile().toPath());

        final var db = SQLiteDatabase.openOrCreateDatabase(file, null);
        final var schema = JsonParser
                .parseString(Files.readString(SCHEMAS.resolve(version + ".json")))
                .getAsJsonObject()
                .getAsJsonObject("database");

        for (final var element : schema.getAsJsonArray("entities")) {
            final var entity = element.getAsJsonObject();
            final var tableName = entity.get("tableName").getAsString();
            db.execSQL(entity.get("createSql").getAsString().replace("${TABLE_NAME}", tableName));

            if (entity.has("indices")) {
                for (final var index : entity.getAsJsonArray("indices")) {
                    db.execSQL(index.getAsJsonObject().get("createSql").getAsString().replace("${TABLE_NAME}", tableName));
                }
            }
        }

        for (final var query : schema.getAsJsonArray("setupQueries")) {
            db.execSQL(query.getAsString());
        }

        db.setVersion(version);
        return db;
    }
}
