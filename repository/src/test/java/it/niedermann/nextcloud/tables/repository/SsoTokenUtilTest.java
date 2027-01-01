package it.niedermann.nextcloud.tables.repository;

import static org.junit.Assert.assertEquals;

import com.nextcloud.android.sso.AccountImporter;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;

import java.util.Set;

import it.niedermann.nextcloud.tables.database.entity.Account;

@RunWith(RobolectricTestRunner.class)
public class SsoTokenUtilTest {

    @Test
    public void onlyDeletesTokenOfTheAccount() {
        final var context = RuntimeEnvironment.getApplication();
        final var preferences = AccountImporter.getSharedPreferences(context);
        preferences.edit()
                .putString(SsoTokenUtil.KEY_PREFIX + "alice@example.com", "token")
                .putString(SsoTokenUtil.KEY_PREFIX + "bob@example.com", "token")
                .commit();

        final var account = new Account();
        account.setAccountName("alice@example.com");
        SsoTokenUtil.deleteToken(context, account);
        assertEquals(Set.of(SsoTokenUtil.KEY_PREFIX + "bob@example.com"), preferences.getAll().keySet());
    }
}
