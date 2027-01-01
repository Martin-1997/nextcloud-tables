package it.niedermann.nextcloud.tables.database.migration;

import androidx.annotation.NonNull;
import androidx.room.migration.AutoMigrationSpec;
import androidx.sqlite.SQLite;
import androidx.sqlite.SQLiteConnection;

/// The server only sends its capabilities if they have changed. Forgetting the last state ensures that
/// [it.niedermann.nextcloud.tables.database.entity.Account#isActivityEnabled()] is set during the next synchronization.
public class Migration_12_13 implements AutoMigrationSpec {

    @Override
    public void onPostMigrate(@NonNull SQLiteConnection connection) {
        SQLite.execSQL(connection, "UPDATE `Account` SET `capabilities_eTag` = NULL");
    }
}
