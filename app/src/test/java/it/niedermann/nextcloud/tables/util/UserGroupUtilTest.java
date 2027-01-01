package it.niedermann.nextcloud.tables.util;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;

import org.junit.Test;

import java.util.List;

import it.niedermann.nextcloud.tables.database.entity.UserGroup;
import it.niedermann.nextcloud.tables.database.entity.attributes.UserGroupAttributes;
import it.niedermann.nextcloud.tables.database.model.EUserGroupType;

public class UserGroupUtilTest {

    private final UserGroup alice = new UserGroup("alice", "Alice", EUserGroupType.USER);
    private final UserGroup adminUser = new UserGroup("admin", "Administrator", EUserGroupType.USER);
    private final UserGroup adminGroup = new UserGroup("admin", null, EUserGroupType.GROUP);

    @Test
    public void select() {
        assertEquals(List.of(alice, adminUser), UserGroupUtil.select(List.of(alice), adminUser, true));
        assertEquals("Only one entry allowed", List.of(adminUser), UserGroupUtil.select(List.of(alice), adminUser, false));
        assertEquals("No duplicates", List.of(alice), UserGroupUtil.select(List.of(alice), new UserGroup("alice", "Other name", EUserGroupType.USER), true));
        assertEquals("Same ID, different type", List.of(adminUser, adminGroup), UserGroupUtil.select(List.of(adminUser), adminGroup, true));
    }

    @Test
    public void remove() {
        assertEquals(List.of(adminUser), UserGroupUtil.remove(List.of(adminUser, adminGroup), adminGroup));
        assertEquals(List.of(), UserGroupUtil.remove(List.of(alice), alice));
    }

    @Test
    public void toMarkdown() {
        assertNull(UserGroupUtil.toMarkdown(List.of()));
        assertEquals("@alice, admin", UserGroupUtil.toMarkdown(List.of(alice, adminGroup)));
        assertEquals("Design", UserGroupUtil.toMarkdown(List.of(new UserGroup("x1", "Design", EUserGroupType.TEAM))));
    }

    @Test
    public void filterAllowed() {
        final var user = new UserGroup("a", "a", EUserGroupType.USER);
        final var group = new UserGroup("b", "b", EUserGroupType.GROUP);
        final var team = new UserGroup("c", "c", EUserGroupType.TEAM);
        final var all = List.of(user, group, team);

        assertEquals(all, UserGroupUtil.filterAllowed(all, new UserGroupAttributes(true, true, true, true, false)));
        assertEquals(List.of(group, team), UserGroupUtil.filterAllowed(all, new UserGroupAttributes(true, false, true, true, false)));
        assertEquals(List.of(group), UserGroupUtil.filterAllowed(all, new UserGroupAttributes(false, false, true, true, false)));
    }
}
