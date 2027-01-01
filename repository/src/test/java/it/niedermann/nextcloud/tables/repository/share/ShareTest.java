package it.niedermann.nextcloud.tables.repository.share;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;

import java.util.Set;

import it.niedermann.nextcloud.tables.database.entity.Account;
import it.niedermann.nextcloud.tables.remote.tablesV1.model.ShareV1Dto;

@RunWith(RobolectricTestRunner.class)
public class ShareTest {

    @Test
    public void link() {
        final var account = new Account();
        account.setUrl("https://example.com/nextcloud");
        final var share = Share.of(new ShareV1Dto(1, "", "", "link", "abc", "yes", true, false, true, false, false));
        assertEquals(ShareType.LINK, share.type());
        assertTrue(share.hasPassword());
        assertEquals(Set.of(SharePermission.READ, SharePermission.UPDATE), share.permissions());
        assertEquals("https://example.com/nextcloud/index.php/apps/tables/s/abc", share.getUrl(account));
        assertFalse("Strangers must never be able to manage a table", share.type().getSupportedPermissions().contains(SharePermission.MANAGE));
    }

    @Test
    public void receivers() {
        final var team = Share.of(new ShareV1Dto(1, "id", "Design", "circle", null, null, true, true, true, true, true));
        assertEquals(ShareType.TEAM, team.type());
        assertEquals("Design", team.displayName());
        assertEquals(5, team.permissions().size());
        assertNull(team.getUrl(new Account()));

        final var unnamed = Share.of(new ShareV1Dto(1, "bob", null, "user", null, null, true, false, false, false, false));
        assertEquals("bob", unnamed.displayName());
        assertFalse(unnamed.hasPassword());
        assertEquals(ShareType.UNKNOWN, Share.of(new ShareV1Dto(1, null, null, "new", null, null, false, false, false, false, false)).type());
    }
}
