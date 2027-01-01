package it.niedermann.nextcloud.tables.repository.sync.exception;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;

import it.niedermann.nextcloud.tables.database.entity.Account;
import it.niedermann.nextcloud.tables.database.entity.Table;
import it.niedermann.nextcloud.tables.repository.sync.treesync.TreeSyncExceptionWithContext;

@RunWith(RobolectricTestRunner.class)
public class SyncExceptionWithContextTest {

    @Test
    public void doesNotContainPersonalData() {
        final var account = new Account();
        account.setId(1);
        account.setAccountName("alice@example.com");
        final var table = new Table();
        table.setId(2);
        table.setRemoteId(3L);
        table.setTitle("Secret plans");

        final var exception = new TreeSyncExceptionWithContext(new IllegalStateException());
        exception.provide(account);
        exception.provide(table);
        exception.provide("Secret text");

        final var message = exception.getMessage();
        assertFalse(message, message.contains("alice"));
        assertFalse(message, message.contains("Secret"));
        assertTrue(message, message.contains("Table: id=2, remoteId=3"));
    }
}
