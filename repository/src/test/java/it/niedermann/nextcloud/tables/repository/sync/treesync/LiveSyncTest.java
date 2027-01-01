package it.niedermann.nextcloud.tables.repository.sync.treesync;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertThrows;
import static org.junit.Assert.assertTrue;
import static org.junit.Assume.assumeNotNull;

import it.niedermann.nextcloud.tables.repository.ActivityRepository;
import it.niedermann.nextcloud.tables.repository.ApplicationRepository;
import it.niedermann.nextcloud.tables.repository.ImportRepository;
import it.niedermann.nextcloud.tables.repository.NotificationRepository;
import it.niedermann.nextcloud.tables.repository.SchemeRepository;
import it.niedermann.nextcloud.tables.repository.ShareRepository;
import it.niedermann.nextcloud.tables.repository.activity.ActivityTarget;
import it.niedermann.nextcloud.tables.repository.importer.ColumnMapping;
import it.niedermann.nextcloud.tables.repository.importer.ImportColumn;
import it.niedermann.nextcloud.tables.repository.importer.ImportFile;
import it.niedermann.nextcloud.tables.repository.importer.ImportResult;
import it.niedermann.nextcloud.tables.repository.notification.NotificationSetting;
import it.niedermann.nextcloud.tables.repository.scheme.TableScheme;
import it.niedermann.nextcloud.tables.repository.share.RequestRejectedException;
import it.niedermann.nextcloud.tables.repository.share.Share;
import it.niedermann.nextcloud.tables.repository.share.SharePermission;
import it.niedermann.nextcloud.tables.repository.share.ShareTarget;
import it.niedermann.nextcloud.tables.repository.share.ShareType;
import java.nio.charset.StandardCharsets;
import java.util.Map;
import java.util.concurrent.CompletionException;
import it.niedermann.nextcloud.tables.database.entity.SavedView;
import it.niedermann.nextcloud.tables.database.entity.SavedApplication;
import it.niedermann.nextcloud.tables.database.model.ApplicationNode;
import it.niedermann.nextcloud.tables.database.model.FilterOperator;
import it.niedermann.nextcloud.tables.database.model.FilterRule;
import it.niedermann.nextcloud.tables.database.model.FullRow;
import it.niedermann.nextcloud.tables.database.model.FullTable;
import it.niedermann.nextcloud.tables.database.model.SortRule;
import it.niedermann.nextcloud.tables.database.model.ViewColumn;
import it.niedermann.nextcloud.tables.database.model.ViewFilter;
import java.util.ArrayList;
import it.niedermann.nextcloud.tables.remote.tablesV1.model.CreateShareRequestV1Dto;
import it.niedermann.nextcloud.tables.repository.query.ViewProcessor;
import androidx.annotation.NonNull;
import androidx.room.Room;

import org.junit.After;
import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;

import java.util.List;
import java.util.Optional;
import java.util.Objects;
import java.util.Set;
import java.util.stream.Collectors;

import com.google.gson.JsonObject;
import it.niedermann.nextcloud.tables.database.entity.DefaultValueSelectionOptionCrossRef;
import it.niedermann.nextcloud.tables.database.entity.SelectionOption;
import it.niedermann.nextcloud.tables.repository.sync.changes.DefaultUserGroups;
import it.niedermann.nextcloud.tables.repository.sync.mapper.tablesV1.ColumnRequestV1Mapper;
import it.niedermann.nextcloud.tables.database.DBStatus;
import it.niedermann.nextcloud.tables.database.TablesDatabase;
import it.niedermann.nextcloud.tables.database.entity.Account;
import it.niedermann.nextcloud.tables.database.entity.Column;
import it.niedermann.nextcloud.tables.database.entity.Row;
import it.niedermann.nextcloud.tables.database.entity.Table;
import it.niedermann.nextcloud.tables.database.entity.UserGroup;
import it.niedermann.nextcloud.tables.database.entity.attributes.RelationAttributes;
import it.niedermann.nextcloud.tables.database.entity.attributes.UserGroupAttributes;
import it.niedermann.nextcloud.tables.database.model.EDataType;
import it.niedermann.nextcloud.tables.database.model.EUserGroupType;
import it.niedermann.nextcloud.tables.database.model.FullData;
import it.niedermann.nextcloud.tables.remote.ocs.model.OcsAutocompleteResult;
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
    public void managesShares() {
        final var repository = new ShareRepository(RuntimeEnvironment.getApplication(), phone.server);
        final var account = phone.account();
        final var target = ShareTarget.of(phone.table());
        assertEquals(List.of(), repository.getShares(account, target).join());

        repository.createShare(account, target, ShareType.USER, "bob").join();
        repository.createShare(account, target, ShareType.GROUP, "admin").join();
        repository.createLink(account, target, null).join();
        repository.createLink(account, target, "Correct-Horse-" + System.nanoTime()).join();

        final var shares = repository.getShares(account, target).join();
        assertEquals(List.of(ShareType.USER, ShareType.GROUP, ShareType.LINK, ShareType.LINK), shares.stream().map(Share::type).toList());
        assertEquals(List.of(false, false, false, true), shares.stream().map(Share::hasPassword).toList());
        assertEquals(Set.of(SharePermission.READ), shares.get(0).permissions());

        repository.setPermissions(account, shares.get(0), Set.of(SharePermission.READ, SharePermission.CREATE, SharePermission.DELETE)).join();
        assertEquals(Set.of(SharePermission.READ, SharePermission.CREATE, SharePermission.DELETE), repository.getShares(account, target).join().get(0).permissions());

        repository.deleteShare(account, shares.get(0)).join();
        assertEquals(3, repository.getShares(account, target).join().size());

        final var exception = assertThrows(CompletionException.class, () -> repository.createLink(account, target, "a").join());
        assertTrue("The password policy is explained", exception.getCause() instanceof RequestRejectedException);
    }

    @Test
    public void displaysActivities() {
        assertTrue(phone.account().isActivityEnabled());
        phone.createRow("a", "b");
        phone.sync();
        phone.edit("A", "changed");
        phone.sync();

        final var repository = new ActivityRepository(RuntimeEnvironment.getApplication(), phone.server);
        final var ofRow = repository.getActivities(phone.account(), ActivityTarget.of(phone.table(), phone.row()), ActivityRepository.LATEST).join();
        assertEquals("Created and updated", 2, ofRow.activities().size());
        assertNull(ofRow.next());
        assertNotNull(ofRow.activities().get(0).dateTime());
        assertTrue(ofRow.activities().get(0).id() > ofRow.activities().get(1).id());

        final var ofTable = repository.getActivities(phone.account(), ActivityTarget.of(phone.table(), (SavedView) null), ActivityRepository.LATEST).join();
        assertTrue("Includes the activities of its rows", ofTable.activities().containsAll(ofRow.activities()));
        assertTrue(ofTable.activities().stream().anyMatch(activity -> activity.text().contains(tableTitle) && !ofRow.activities().contains(activity)));

        final var unknown = new ActivityTarget(ActivityTarget.Type.ROW, Integer.MAX_VALUE, "");
        assertEquals(List.of(), repository.getActivities(phone.account(), unknown, ActivityRepository.LATEST).join().activities());
    }

    @Test
    public void changesNotificationSettings() {
        final var repository = new NotificationRepository(RuntimeEnvironment.getApplication(), phone.server);
        final var target = ShareTarget.of(phone.table());
        assertEquals(Set.of(), repository.getSettings(phone.account(), target).join());

        repository.setEnabled(phone.account(), target, NotificationSetting.CONTENT, true).join();
        repository.setEnabled(phone.account(), target, NotificationSetting.ASSIGNED, true).join();
        assertEquals(Set.of(NotificationSetting.CONTENT, NotificationSetting.ASSIGNED), repository.getSettings(phone.account(), target).join());

        repository.setEnabled(phone.account(), target, NotificationSetting.CONTENT, false).join();
        assertEquals(Set.of(NotificationSetting.ASSIGNED), repository.getSettings(phone.account(), target).join());
    }

    @Test
    public void synchronizesApplications() {
        final var otherUser = System.getenv("TABLES_LIVE_TEST_OTHER_USER");
        assumeNotNull(otherUser);
        final var context = RuntimeEnvironment.getApplication();
        final var account = phone.account();
        final var repository = new ApplicationRepository(context, phone.server);
        final var shareRepository = new ShareRepository(context, phone.server);
        phone.createView("In application", List.of(new ViewColumn(phone.column("A").getColumn().getRemoteId())),
                new FilterRule(phone.column("A").getColumn().getRemoteId(), FilterOperator.IS_NOT_EMPTY, ""),
                new SortRule(phone.column("A").getColumn().getRemoteId(), false));
        phone.sync();
        final var table = new ApplicationNode(phone.table().getRemoteId(), false, ApplicationNode.DEFAULT_PERMISSIONS);
        final var view = new ApplicationNode(phone.view("In application").getRemoteId(), true, ApplicationNode.PERMISSION_READ);

        final var draft = new SavedApplication();
        draft.setName(tableTitle);
        draft.setIconName("rocket");
        draft.setDescription("Description");
        draft.setNodes(List.of(table, view));
        repository.save(account, draft).join();
        phone.sync();
        final var created = phone.application(tableTitle).orElseThrow();
        assertEquals("rocket", created.getIconName());
        assertEquals("Description", created.getDescription());
        assertEquals(List.of(table, view), created.getNodes());
        assertTrue(created.isOwnedBy(account));

        // Keeps the local ID and the order
        final var edited = new SavedApplication(created);
        edited.setName(tableTitle + " edited");
        edited.setNodes(List.of(view, table));
        repository.save(account, edited).join();
        phone.sync();
        assertEquals(Optional.empty(), phone.application(tableTitle));
        final var updated = phone.application(tableTitle + " edited").orElseThrow();
        assertEquals(created.getId(), updated.getId());
        assertEquals(List.of(view, table), updated.getNodes());

        final var target = ShareTarget.of(updated);
        assertEquals(List.of(), shareRepository.getShares(account, target).join());
        shareRepository.createShare(account, target, ShareType.USER, otherUser).join();
        final var shares = shareRepository.getShares(account, target).join();
        assertEquals(List.of(otherUser), shares.stream().map(Share::receiver).toList());

        final var bob = new Device(otherUser, System.getenv("TABLES_LIVE_TEST_OTHER_PASSWORD"));
        try {
            bob.sync();
            final var shared = bob.application(tableTitle + " edited").orElseThrow();
            assertFalse(shared.isOwnedBy(bob.account()));
            assertEquals(List.of(view, table), shared.getNodes());
            assertNotNull("Tables are accessible through the application", bob.table());
            assertTrue(bob.table().hasCreatePermission());
            assertFalse(bob.table().hasDeletePermission());

            final var exception = assertThrows(CompletionException.class, () -> new ApplicationRepository(context, bob.server).delete(bob.account(), shared.getRemoteId()).join());
            assertTrue("The server explains missing permissions", exception.getCause() instanceof RequestRejectedException);

            shareRepository.deleteShare(account, shares.get(0)).join();
            bob.sync();
            assertEquals(Optional.empty(), bob.application(tableTitle + " edited"));

            shareRepository.transferApplication(account, target.remoteId(), otherUser).join();
            bob.sync();
            assertTrue(bob.application(tableTitle + " edited").orElseThrow().isOwnedBy(bob.account()));
            new ApplicationRepository(context, bob.server).delete(bob.account(), target.remoteId()).join();
        } finally {
            bob.db.close();
        }

        phone.sync();
        assertEquals(Optional.empty(), phone.application(tableTitle + " edited"));
        assertNotNull("Tables are kept", phone.table());
    }

    @Test
    public void transfersOwnership() {
        final var otherUser = System.getenv("TABLES_LIVE_TEST_OTHER_USER");
        assumeNotNull(otherUser);
        final var bob = new Device(otherUser, System.getenv("TABLES_LIVE_TEST_OTHER_PASSWORD"));
        try {
            final var target = ShareTarget.of(phone.table());
            final var title = tableTitle + " transferred";
            final var owned = new ImportRepository(RuntimeEnvironment.getApplication(), phone.server).createTable(phone.account(), title).join();
            new ShareRepository(RuntimeEnvironment.getApplication(), phone.server).transferTable(phone.account(), owned, otherUser).join();

            phone.sync();
            bob.sync();
            assertEquals("Not accessible anymore", Map.of(), phone.db.getTableDao().getTableRemoteAndLocalIds(phone.accountId, List.of(owned)));
            assertNotNull("Other tables are not affected", phone.table());
            final var localId = bob.db.getTableDao().getTableRemoteAndLocalIds(bob.accountId, List.of(owned)).get(owned);
            final var transferred = bob.db.getTableDao().getTable(localId);
            assertEquals(title, transferred.getTitle());
            assertFalse(transferred.isShared());
            assertEquals(target.remoteId(), (long) phone.table().getRemoteId());

            new ImportRepository(RuntimeEnvironment.getApplication(), bob.server).deleteTable(bob.account(), owned).join();
        } finally {
            bob.db.close();
        }
    }

    @Test
    public void exportsAndImportsSchemes() {
        final var repository = new SchemeRepository(RuntimeEnvironment.getApplication(), phone.server);
        final var account = phone.account();
        final var remoteId = phone.table().getRemoteId();

        final var exported = repository.getScheme(account, remoteId).join().toFileContent();
        final var scheme = TableScheme.parse(exported);
        assertEquals(tableTitle, scheme.getTitle());
        // Columns are pushed at the same time, so their order is not defined
        assertEquals(List.of("A", "B"), scheme.getColumns().stream().sorted().toList());
        assertTrue("The same scheme is no change", repository.getChanges(account, remoteId, scheme).join().isEmpty());

        // Rename A, remove B
        final var columns = scheme.json().getAsJsonArray("columns");
        final int indexOfA = scheme.getColumns().indexOf("A");
        columns.get(indexOfA).getAsJsonObject().addProperty("title", "Renamed");
        columns.remove(1 - indexOfA);
        final var changes = repository.getChanges(account, remoteId, scheme).join();
        assertEquals(List.of("A"), changes.modifiedColumns());
        assertEquals(List.of("B"), changes.removedColumns());
        assertEquals(List.of(), changes.addedColumns());
        assertFalse(changes.properties());
        repository.applyChanges(account, remoteId, changes).join();
        phone.sync();
        assertEquals(List.of("Renamed"), phone.db.getColumnDao().getNotDeletedColumns(phone.table().getId()).stream().map(column -> column.getColumn().getTitle()).toList());
        assertEquals("Does not sort the table", List.of(), phone.table().getSort());

        final var copy = TableScheme.parse(exported.replace(tableTitle, tableTitle + " copy"));
        repository.createTable(account, copy).join();
        phone.sync();
        try (final var cursor = phone.db.getOpenHelper().getReadableDatabase().query("SELECT id, remoteId FROM `Table` WHERE title = '" + tableTitle + " copy'")) {
            assertTrue(cursor.moveToFirst());
            assertEquals(List.of("A", "B"), phone.db.getColumnDao().getNotDeletedColumns(cursor.getLong(0)).stream().map(column -> column.getColumn().getTitle()).sorted().toList());
            new ImportRepository(RuntimeEnvironment.getApplication(), phone.server).deleteTable(account, cursor.getLong(1)).join();
        }
    }

    @Test
    public void importsFiles() {
        final var repository = new ImportRepository(RuntimeEnvironment.getApplication(), phone.server);
        final var account = phone.account();
        final var file = new ImportFile("import.csv", "text/csv", "A,Amount,Done\nApple,3,true\nPear,x,false\n".getBytes(StandardCharsets.UTF_8));

        final var tableRemoteId = phone.table().getRemoteId();
        final var preview = repository.getPreview(account, tableRemoteId, file).join();
        assertEquals(List.of("A", "Amount", "Done"), preview.columns().stream().map(ImportColumn::title).toList());
        assertNotNull("Detects existing columns", preview.columns().get(0).existingRemoteId());
        assertNull(preview.columns().get(1).existingRemoteId());
        assertEquals(EDataType.NUMBER, preview.columns().get(1).dataType());
        assertEquals(List.of("Apple", "Pear"), preview.getExamples(0));

        final var result = repository.importFile(account, tableRemoteId, file, List.of(
                ColumnMapping.suggest(preview.columns().get(0), true),
                ColumnMapping.suggest(preview.columns().get(1), true),
                new ColumnMapping.Ignore())).join();
        assertEquals(new ImportResult(false, 1, 2, 0, 1, 0), result);

        phone.sync();
        assertEquals(List.of("A", "B", "Amount"), phone.db.getColumnDao().getNotDeletedColumns(phone.table().getId()).stream().map(column -> column.getColumn().getTitle()).toList());

        final var newTable = repository.createTable(account, tableTitle + " import").join();
        try {
            final var newPreview = repository.getPreview(account, newTable, file).join();
            final var mappings = List.<ColumnMapping>of(
                    ColumnMapping.suggest(newPreview.columns().get(0), true),
                    new ColumnMapping.Ignore(),
                    new ColumnMapping.Create("Done", EDataType.SELECTION_CHECK));
            final var newResult = repository.importFile(account, newTable, file, mappings).join();
            assertEquals(2, newResult.createdColumns());
            assertEquals(2, newResult.insertedRows());
        } finally {
            repository.deleteTable(account, newTable).join();
        }

        final var image = new ImportFile("image.csv", "text/csv", new byte[]{(byte) 0x89, 'P', 'N', 'G', '\r', '\n', 0x1a, '\n', 0, 0, 0, 0});
        final var exception = assertThrows(CompletionException.class, () -> repository.getPreview(account, tableRemoteId, image).join());
        assertTrue("The server explains unsupported files", exception.getCause() instanceof RequestRejectedException);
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

    /// Requires the Teams app and a group called `admin`
    @Test
    public void synchronizesUsersGroupsAndTeams() throws Exception {
        phone.addUserGroupColumn("U");
        phone.sync();
        phone.createRow("a", "b");
        phone.sync();

        final var user = System.getenv("TABLES_LIVE_TEST_USER");
        final var teams = phone.server.ocs.searchUser(null, "Design team", List.of(OcsAutocompleteResult.OcsAutocompleteSource.TEAMS.shareType), null, null, 10)
                .execute().body().ocs().data();
        assertFalse("There is a team called Design team", teams.isEmpty());
        assertEquals(OcsAutocompleteResult.OcsAutocompleteSource.TEAMS, teams.get(0).source());

        final var column = phone.column("U").getColumn();
        final var fullData = new FullData(EDataType.USERGROUP);
        fullData.getData().setColumnId(column.getId());
        fullData.getData().setRemoteColumnId(column.getRemoteId());
        final var userGroups = List.of(
                new UserGroup(user, user, EUserGroupType.USER),
                new UserGroup("admin", "admin", EUserGroupType.GROUP),
                new UserGroup(teams.get(0).id(), teams.get(0).label(), EUserGroupType.TEAM));
        userGroups.forEach(userGroup -> userGroup.setAccountId(phone.accountId));
        fullData.setUserGroups(userGroups);
        phone.rowStore.saveLocalEdits(phone.row(), List.of(fullData), phone.account().getTablesVersion());
        phone.sync();
        tablet.sync();

        for (final var device : List.of(phone, tablet)) {
            final var synchronizedUserGroups = device.db.getDataDao().getColumnIdAndFullData(device.row().getId())
                    .get(device.column("U").getColumn().getId()).getUserGroups();
            assertEquals(
                    Set.of(user + EUserGroupType.USER, "admin" + EUserGroupType.GROUP, "Design team" + EUserGroupType.TEAM),
                    synchronizedUserGroups.stream().map(userGroup -> userGroup.getDisplayName() + userGroup.getType()).collect(Collectors.toSet()));
        }
    }

    @Test
    public void renamingUserGroupColumnKeepsItsSettings() throws Exception {
        phone.addUserGroupColumn("U");
        phone.sync();

        final var column = phone.column("U").getColumn();
        column.setTitle("Renamed");
        column.setStatus(DBStatus.LOCAL_EDITED);
        phone.db.getColumnDao().update(column);
        phone.sync();
        tablet.sync();

        for (final var device : List.of(phone, tablet)) {
            assertEquals(new UserGroupAttributes(true, true, true, true, true), device.column("Renamed").getColumn().getUserGroupAttributes());
        }
    }

    @Test
    public void synchronizesDefaultUsersAndKeepsUnsupportedSettings() throws Exception {
        phone.addUserGroupColumn("U");
        phone.sync();

        final var fullColumn = phone.column("U");
        fullColumn.setDefaultUserGroups(List.of(new UserGroup("admin", "admin", EUserGroupType.GROUP)));
        fullColumn.getColumn().setStatus(DBStatus.LOCAL_EDITED);
        phone.db.getColumnDao().update(fullColumn.getColumn());
        DefaultUserGroups.save(phone.db, fullColumn);

        final var remoteId = fullColumn.getColumn().getRemoteId();
        final var settings = new JsonObject();
        settings.addProperty("width", 200);
        final var request = new ColumnRequestV1Mapper().apply(fullColumn);
        final var withSettings = new JsonObject();
        withSettings.add("customSettings", settings);
        assertTrue(phone.server.v1.updateColumn(remoteId, request.withUnsupportedProperties(withSettings)).execute().isSuccessful());

        phone.sync();
        tablet.sync();

        assertEquals(200, phone.server.v1.getColumn(remoteId).execute().body().getAsJsonObject("customSettings").get("width").getAsInt());
        for (final var device : List.of(phone, tablet)) {
            final var defaults = device.column("U").getDefaultUserGroups();
            assertEquals(1, defaults.size());
            assertEquals("admin", defaults.get(0).getRemoteId());
            assertEquals(EUserGroupType.GROUP, defaults.get(0).getType());
        }
    }

    @Test
    public void changingSelectionOptionsKeepsOtherValues() {
        phone.addSelectionColumn("S", "a", "b");
        phone.sync();
        phone.createRow("x", "y");
        phone.select("S", "a");
        phone.sync();
        tablet.sync();
        assertEquals(List.of("a"), tablet.selected("S"));

        // Rename a, remove b, add c, make c the default
        final var fullColumn = phone.column("S");
        final var a = fullColumn.getSelectionOptions().stream().filter(option -> "a".equals(option.getLabel())).findAny().orElseThrow();
        final var b = fullColumn.getSelectionOptions().stream().filter(option -> "b".equals(option.getLabel())).findAny().orElseThrow();
        a.setLabel("renamed");
        phone.db.getSelectionOptionDao().update(a);
        phone.db.getSelectionOptionDao().delete(b);
        phone.insertOption(fullColumn.getColumn(), 2L, "c", true);
        fullColumn.getColumn().setStatus(DBStatus.LOCAL_EDITED);
        phone.db.getColumnDao().update(fullColumn.getColumn());
        phone.sync();
        tablet.sync();

        for (final var device : List.of(phone, tablet)) {
            assertEquals(List.of("renamed"), device.selected("S"));
            assertEquals(Set.of("renamed", "c"), device.column("S").getSelectionOptions().stream().map(SelectionOption::getLabel).collect(Collectors.toSet()));
            assertEquals(List.of("c"), device.column("S").getDefaultSelectionOptions().stream().map(SelectionOption::getLabel).toList());
        }

        // The server keeps the value of removed options in the row
        final var changed = phone.column("S");
        phone.db.getSelectionOptionDao().delete(a);
        changed.getColumn().setStatus(DBStatus.LOCAL_EDITED);
        phone.db.getColumnDao().update(changed.getColumn());
        phone.sync();
        tablet.sync();
        for (final var device : List.of(phone, tablet)) {
            assertEquals(List.of(), device.selected("S"));
            assertEquals("x", device.text("A"));
        }
    }

    @Test
    public void synchronizesColumnOrder() {
        final var a = phone.column("A").getColumn().getRemoteId();
        final var b = phone.column("B").getColumn().getRemoteId();

        final var table = phone.table();
        table.setColumnOrder(List.of(b, a));
        table.setColumnOrderChanged(true);
        table.setStatus(DBStatus.LOCAL_EDITED);
        phone.db.getTableDao().update(table);
        phone.sync();
        tablet.sync();

        assertEquals(List.of(b, a), phone.table().getColumnOrder());
        assertEquals(List.of(b, a), tablet.table().getColumnOrder());
        assertFalse(phone.table().isColumnOrderChanged());
    }

    @Test
    public void synchronizesRelations() {
        final var table = phone.table();
        final var columnA = phone.column("A").getColumn().getRemoteId();
        phone.addColumn("Link", EDataType.RELATION);
        final var column = phone.column("Link").getColumn();
        // Links to other rows of the same table are allowed, too
        column.setRelationAttributes(new RelationAttributes(RelationAttributes.TARGET_TABLE, table.getRemoteId(), columnA));
        phone.db.getColumnDao().update(column);
        phone.createRow("label a", "label b");
        phone.sync();

        final var link = phone.data("Link", null);
        final var rowRemoteId = phone.row().getRemoteId();
        link.getData().getValue().setRelationRowRemoteId(rowRemoteId);
        phone.rowStore.saveLocalEdits(phone.row(), List.of(link), phone.account().getTablesVersion());
        phone.sync();
        tablet.sync();

        for (final var device : List.of(phone, tablet)) {
            final var fullColumn = device.column("Link");
            assertEquals(new RelationAttributes("table", table.getRemoteId(), columnA), fullColumn.getColumn().getRelationAttributes());
            assertEquals(rowRemoteId, device.relation("Link"));
            assertEquals(Optional.of("label a"), fullColumn.getRelationLabel(rowRemoteId));
        }

        // Use another column as label
        final var edited = phone.column("Link").getColumn();
        final var columnB = phone.column("B").getColumn().getRemoteId();
        edited.setRelationAttributes(new RelationAttributes(RelationAttributes.TARGET_TABLE, table.getRemoteId(), columnB));
        edited.setStatus(DBStatus.LOCAL_EDITED);
        phone.db.getColumnDao().update(edited);
        phone.sync();
        tablet.sync();
        assertEquals(Optional.of("label b"), tablet.column("Link").getRelationLabel(rowRemoteId));

        // Clear the cell
        phone.rowStore.saveLocalEdits(phone.row(), List.of(phone.data("Link", null)), phone.account().getTablesVersion());
        phone.sync();
        tablet.sync();
        assertNull(tablet.relation("Link"));
    }

    @Test
    public void synchronizesViews() {
        final var a = phone.column("A").getColumn().getRemoteId();
        final var b = phone.column("B").getColumn().getRemoteId();
        phone.createRow("1", "visible");
        phone.createRow("2", "hidden");
        phone.createRow("3", "visible");

        final var view = phone.createView("My view", List.of(new ViewColumn(a)), new FilterRule(b, FilterOperator.IS_EQUAL, "visible"), new SortRule(a, true));
        phone.sync();
        tablet.sync();

        for (final var device : List.of(phone, tablet)) {
            final var synchronizedView = device.view("My view");
            assertEquals(DBStatus.VOID, synchronizedView.getStatus());
            assertTrue(synchronizedView.hasManagePermission());
            final var displayed = device.display(synchronizedView);
            assertEquals(List.of("A"), displayed.getColumns().stream().map(column -> column.getColumn().getTitle()).toList());
            assertEquals(List.of("3", "1"), texts(displayed, a));
        }

        // Remove the filter on the other device and mark it as favorite
        final var edited = tablet.view("My view");
        edited.setTitle("Renamed");
        edited.setFilter("[]");
        edited.setLayout("gallery");
        edited.setCardTitleSource(a);
        edited.setFavorite(true);
        edited.setStatus(DBStatus.LOCAL_EDITED);
        tablet.db.getSavedViewDao().update(edited);
        tablet.sync();
        phone.sync();
        assertTrue(phone.view("Renamed").isFavorite());
        assertEquals("gallery", phone.view("Renamed").getLayout());
        assertEquals(a, phone.view("Renamed").getCardTitleSource());
        assertNull(phone.view("Renamed").getCardBackgroundSource());
        assertEquals(List.of("3", "2", "1"), texts(phone.display(phone.view("Renamed")), a));

        final var deleted = phone.db.getSavedViewDao().get(view.getId());
        deleted.setStatus(DBStatus.LOCAL_DELETED);
        phone.db.getSavedViewDao().update(deleted);
        phone.sync();
        tablet.sync();
        assertTrue(tablet.db.getSavedViewDao().getByTable(tablet.table().getId()).isEmpty());
    }

    /// Requires a second user who has no access to the table, only to two of its views
    @Test
    public void usesSharedViewsWithoutAccessToTheTable() throws Exception {
        assumeNotNull(System.getenv("TABLES_LIVE_TEST_OTHER_USER"));
        final var other = System.getenv("TABLES_LIVE_TEST_OTHER_USER");
        final var a = phone.column("A").getColumn().getRemoteId();
        final var b = phone.column("B").getColumn().getRemoteId();
        phone.createRow("1", "x");
        phone.createRow("2", "y");
        phone.createView("Writable", List.of(new ViewColumn(a)), new FilterRule(a, FilterOperator.IS_NOT_EQUAL, "2"), new SortRule(a, false));
        phone.createView("Readable", List.of(new ViewColumn(b)), new FilterRule(b, FilterOperator.IS_NOT_EMPTY, ""), new SortRule(b, false));
        phone.sync();
        phone.share(phone.view("Writable"), other, true);
        phone.share(phone.view("Readable"), other, false);

        final var otherPhone = new Device(other, System.getenv("TABLES_LIVE_TEST_OTHER_PASSWORD"));
        try {
            otherPhone.sync();
            final var table = otherPhone.db.getTableDao().getTable(otherPhone.view("Writable").getTableId());
            assertTrue(table.isViewOnly());
            assertFalse(table.hasUpdatePermission());
            assertEquals("Both views use the same table", table.getId(), otherPhone.view("Readable").getTableId());

            final var writable = otherPhone.display(otherPhone.view("Writable"));
            assertEquals(List.of("1"), texts(writable, a));
            assertTrue(writable.getTable().hasUpdatePermission());
            assertFalse(writable.getTable().hasManagePermission());
            final var readable = otherPhone.display(otherPhone.view("Readable"));
            assertEquals(List.of("x", "y"), texts(readable, b));
            assertFalse(readable.getTable().hasUpdatePermission());

            // Edit and create
            final var columnA = writable.getColumns().get(0).getColumn();
            final var edited = new FullData(EDataType.TEXT_LINE);
            edited.getData().setColumnId(columnA.getId());
            edited.getData().setRemoteColumnId(a);
            edited.getData().getValue().setStringValue("1 edited");
            otherPhone.rowStore.saveLocalEdits(writable.getRows().get(0).getRow(), List.of(edited), otherPhone.account().getTablesVersion());

            final var row = new Row();
            row.setAccountId(otherPhone.accountId);
            row.setTableId(table.getId());
            row.setCreatedInView(otherPhone.view("Writable").getId());
            final var created = new FullData(EDataType.TEXT_LINE);
            created.getData().setColumnId(columnA.getId());
            created.getData().setRemoteColumnId(a);
            created.getData().getValue().setStringValue("3 created");
            otherPhone.rowStore.createLocalRow(row, List.of(created));
            assertEquals("Visible before it is synchronized", List.of("1 edited", "3 created"), texts(otherPhone.display(otherPhone.view("Writable")), a));

            otherPhone.sync();
            phone.sync();
            assertEquals(List.of("1 edited", "3 created"), texts(otherPhone.display(otherPhone.view("Writable")), a));
            assertEquals(List.of("1 edited", "3 created"), texts(phone.display(phone.view("Writable")), a));
            assertEquals("Columns which are not part of the view are kept", List.of("x", "y"), texts(phone.display(phone.view("Readable")), b));

            // Delete
            final var toDelete = otherPhone.display(otherPhone.view("Writable")).getRows().get(1).getRow();
            toDelete.setStatus(DBStatus.LOCAL_DELETED);
            otherPhone.db.getRowDao().update(toDelete);
            otherPhone.sync();
            phone.sync();
            assertEquals(List.of("1 edited"), texts(phone.display(phone.view("Writable")), a));
        } finally {
            otherPhone.db.close();
        }
    }

    private static List<String> texts(@NonNull FullTable fullTable, long columnRemoteId) {
        return fullTable.getRows().stream()
                .map(row -> row.getFullData().stream()
                        .filter(data -> data.getData().getRemoteColumnId() == columnRemoteId)
                        .findAny()
                        .map(data -> data.getData().getValue().getStringValue())
                        .orElse(null))
                .toList();
    }

    private class Device {

        private final TablesDatabase db = Room.inMemoryDatabaseBuilder(RuntimeEnvironment.getApplication(), TablesDatabase.class).allowMainThreadQueries().build();
        private final RowStore rowStore = new RowStore(db);
        private final AccountSyncAdapter adapter;
        private final LiveRequestHelper server;
        private final long accountId;

        private Device() {
            this(System.getenv("TABLES_LIVE_TEST_USER"), System.getenv("TABLES_LIVE_TEST_PASSWORD"));
        }

        private Device(@NonNull String user, @NonNull String password) {
            final var url = System.getenv("TABLES_LIVE_TEST_URL");
            final var context = RuntimeEnvironment.getApplication();
            server = new LiveRequestHelper(context, url, user, password);
            adapter = new AccountSyncAdapter(new SyncEnvironment(context, db, server), null);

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

        private Optional<SavedApplication> application(@NonNull String name) {
            return db.getSavedApplicationDao().getAll(accountId).stream()
                    .filter(application -> name.equals(application.getName()))
                    .findAny();
        }

        private SavedView createView(@NonNull String title, @NonNull List<ViewColumn> columns, @NonNull FilterRule filter, @NonNull SortRule sort) {
            final var view = new SavedView();
            view.setAccountId(accountId);
            view.setTableId(table().getId());
            view.setTitle(title);
            view.setEmoji("👀");
            view.setColumns(columns);
            view.setFilter(ViewFilter.toJson(List.of(List.of(filter))));
            view.setSort(List.of(sort));
            view.setStatus(DBStatus.LOCAL_EDITED);
            view.setId(db.getSavedViewDao().insert(view));
            return view;
        }

        /// Other tests might run at the same time using the same account
        private SavedView view(@NonNull String title) {
            final var tableRemoteId = phone.table().getRemoteId();
            final var tableId = db.getTableDao().getTableRemoteAndLocalIds(accountId, List.of(tableRemoteId)).get(tableRemoteId);
            return db.getSavedViewDao().getByTable(tableId).stream()
                    .filter(view -> title.equals(view.getTitle()))
                    .findAny().orElseThrow();
        }

        private FullTable display(@NonNull SavedView view) {
            final var fullTable = new FullTable();
            fullTable.setAccount(account());
            fullTable.setTable(db.getTableDao().getTable(view.getTableId()));
            fullTable.setColumns(db.getColumnDao().getNotDeletedColumns(view.getTableId()));
            final var rows = new ArrayList<FullRow>();
            try (final var cursor = db.getOpenHelper().getReadableDatabase().query("SELECT id FROM `Row` WHERE tableId = " + view.getTableId())) {
                while (cursor.moveToNext()) {
                    rows.add(db.getRowDao().getFullRow(cursor.getLong(0)));
                }
            }
            fullTable.setRows(rows);
            return new ViewProcessor().apply(fullTable, view);
        }

        private void share(@NonNull SavedView view, @NonNull String user, boolean write) throws Exception {
            final var response = server.v1.createShare(new CreateShareRequestV1Dto(view.getRemoteId(), "view", user, "user", true, write, write, write, false)).execute();
            assertTrue(response.isSuccessful());
        }

        private void addSelectionColumn(@NonNull String title, @NonNull String... labels) {
            addColumn(title, EDataType.SELECTION);
            for (int i = 0; i < labels.length; i++) {
                insertOption(column(title).getColumn(), i, labels[i], false);
            }
        }

        private void insertOption(@NonNull Column column, long remoteId, @NonNull String label, boolean isDefault) {
            final var option = new SelectionOption(remoteId, label);
            option.setColumnId(column.getId());
            option.setId(db.getSelectionOptionDao().insert(option));
            if (isDefault) {
                db.getDefaultValueSelectionOptionCrossRefDao().upsert(DefaultValueSelectionOptionCrossRef.from(option));
            }
        }

        private void select(@NonNull String title, @NonNull String label) {
            final var column = column(title);
            final var fullData = data(title, null);
            fullData.setSelectionOptions(column.getSelectionOptions().stream().filter(option -> label.equals(option.getLabel())).toList());
            // The row has not been pushed yet
            final var rowId = db.getRowDao().getLocallyCreatedRows(accountId, table().getId()).get(0).getRow().getId();
            rowStore.saveLocalEdits(db.getRowDao().get(rowId), List.of(fullData), account().getTablesVersion());
        }

        private List<String> selected(@NonNull String title) {
            final var fullData = db.getDataDao().getColumnIdAndFullData(row().getId()).get(column(title).getColumn().getId());
            return fullData == null ? List.of() : fullData.getSelectionOptions().stream().map(SelectionOption::getLabel).toList();
        }

        private void addUserGroupColumn(@NonNull String title) {
            addColumn(title, EDataType.USERGROUP, new UserGroupAttributes(true, true, true, true, true));
        }

        private void addColumn(@NonNull String title, @NonNull EDataType dataType) {
            addColumn(title, dataType, new UserGroupAttributes());
        }

        private void addColumn(@NonNull String title, @NonNull EDataType dataType, @NonNull UserGroupAttributes attributes) {
            final var column = new Column();
            column.setAccountId(accountId);
            column.setTableId(table().getId());
            column.setTitle(title);
            column.setDescription("");
            column.setDataType(dataType);
            column.setUserGroupAttributes(attributes);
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

        private Long relation(@NonNull String title) {
            final var fullData = db.getDataDao().getColumnIdAndFullData(row().getId()).get(column(title).getColumn().getId());
            return fullData == null ? null : fullData.getData().getValue().getRelationRowRemoteId();
        }

        private String text(@NonNull String title) {
            final var fullData = db.getDataDao().getColumnIdAndFullData(row().getId()).get(column(title).getColumn().getId());
            return fullData == null ? null : fullData.getData().getValue().getStringValue();
        }
    }
}
