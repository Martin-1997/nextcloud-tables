package it.niedermann.nextcloud.tables.database.migration;

import androidx.annotation.NonNull;
import androidx.room.migration.AutoMigrationSpec;
import androidx.sqlite.SQLite;
import androidx.sqlite.SQLiteConnection;

/// Introduces [it.niedermann.nextcloud.tables.database.entity.LocalChange].
public class Migration_6_7 implements AutoMigrationSpec {

    /// Rows that have been edited before the update, but have not been pushed yet, have no information about which cells have been changed.
    /// Mark all of their cells with an unknown base, so the user will be asked in case the server has a different value.
    @Override
    public void onPostMigrate(@NonNull SQLiteConnection connection) {
        SQLite.execSQL(connection, """
                INSERT INTO `LocalChange` (`rowId`, `columnId`, `baseKnown`)
                SELECT d.`rowId`, d.`columnId`, 0
                FROM `Data` d
                INNER JOIN `Row` r
                ON r.`id` = d.`rowId`
                WHERE r.`status` = 'LOCAL_EDITED'
                AND r.`remoteId` IS NOT NULL
                """);
    }
}
