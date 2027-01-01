package it.niedermann.nextcloud.tables.features.application;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotEquals;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;

import java.util.List;

import android.app.Application;

import it.niedermann.nextcloud.tables.R;
import it.niedermann.nextcloud.tables.database.entity.OnSharePermission;
import it.niedermann.nextcloud.tables.database.entity.SavedView;
import it.niedermann.nextcloud.tables.database.entity.Table;
import it.niedermann.nextcloud.tables.database.entity.TablesApplication;
import it.niedermann.nextcloud.tables.database.model.ApplicationNode;

@RunWith(RobolectricTestRunner.class)
@Config(application = Application.class)
public class ApplicationDraftTest {

    private static final ApplicationNode TABLE = new ApplicationNode(5, false, ApplicationNode.DEFAULT_PERMISSIONS);
    /// Tables and views might have the same ID
    private static final ApplicationNode VIEW = new ApplicationNode(5, true, ApplicationNode.DEFAULT_PERMISSIONS);

    @Test
    public void arrangesNodes() {
        final var draft = new ApplicationDraft(null);
        draft.add(TABLE);
        draft.add(VIEW);
        draft.add(TABLE);
        assertEquals(List.of(TABLE, VIEW), draft.getNodes());
        draft.move(1, 0);
        assertEquals(List.of(VIEW, TABLE), draft.getNodes());
        draft.setPermissions(0, ApplicationNode.PERMISSION_DELETE);
        assertEquals("Reading is always allowed", ApplicationNode.PERMISSION_READ | ApplicationNode.PERMISSION_DELETE, draft.getNodes().get(0).permissions());
        draft.remove(0);
        assertEquals(List.of(TABLE), draft.build(" Name ", "").getNodes());
        assertEquals("Name", draft.build(" Name ", "").getName());
    }

    @Test
    public void keepsUnknownIconsAndNodes() {
        final var application = new TablesApplication();
        application.setId(1);
        application.setRemoteId(2L);
        application.setIconName("volcano");
        application.setNodes(List.of(new ApplicationNode(99, false, 1)));

        final var result = new ApplicationDraft(application).build("Name", "Description");
        assertEquals("volcano", result.getIconName());
        assertEquals(application.getNodes(), result.getNodes());
        assertEquals(application.getRemoteId(), result.getRemoteId());
        assertEquals("The original must not be changed", "", application.getName());
        assertEquals(R.drawable.application_icon_apps, ApplicationIcon.getDrawable("volcano"));
        assertNotEquals(R.drawable.application_icon_apps, ApplicationIcon.getDrawable("rocket"));
    }

    @Test
    public void onlyOffersManageableItems() {
        final var items = ApplicationItem.of(
                List.of(table(5L, "Mine", true), table(6L, "Read only", false), table(null, "Not synchronized", true)),
                List.of(view(5L, "My view")));
        assertEquals(List.of("Mine", "Read only", "My view"), items.stream().map(ApplicationItem::title).toList());

        final var draft = new ApplicationDraft(null);
        assertEquals(List.of("Mine", "My view"), draft.getAvailableItems(items).stream().map(ApplicationItem::title).toList());
        draft.add(TABLE);
        assertEquals(List.of("My view"), draft.getAvailableItems(items).stream().map(ApplicationItem::title).toList());

        final var nodes = List.of(VIEW, new ApplicationNode(99, false, 1), TABLE);
        assertEquals("Inaccessible nodes are skipped", List.of("My view", "Mine"), ApplicationItem.select(nodes, items).stream().map(ApplicationItem::title).toList());
    }

    private static Table table(Long remoteId, String title, boolean manage) {
        final var table = new Table();
        table.setRemoteId(remoteId);
        table.setTitle(title);
        table.setShared(!manage);
        final var permission = new OnSharePermission();
        permission.setManage(manage);
        table.setOnSharePermission(permission);
        return table;
    }

    private static SavedView view(Long remoteId, String title) {
        final var view = new SavedView();
        view.setRemoteId(remoteId);
        view.setTitle(title);
        return view;
    }
}
