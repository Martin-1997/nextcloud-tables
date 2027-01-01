package it.niedermann.nextcloud.tables.repository;

import android.content.Context;

import androidx.annotation.NonNull;
import androidx.annotation.VisibleForTesting;

import com.nextcloud.android.sso.AccountImporter;

import it.niedermann.nextcloud.tables.database.entity.Account;

/// The single sign-on library is only able to delete the tokens of all accounts at once
class SsoTokenUtil {

    /// Same as in [AccountImporter]
    @VisibleForTesting
    static final String KEY_PREFIX = "PREF_ACCOUNT_STRING";

    private SsoTokenUtil() {
        throw new UnsupportedOperationException("This class must not get instantiated");
    }

    static void deleteToken(@NonNull Context context, @NonNull Account account) {
        AccountImporter.getSharedPreferences(context)
                .edit()
                .remove(KEY_PREFIX + account.getAccountName())
                .apply();
    }
}
