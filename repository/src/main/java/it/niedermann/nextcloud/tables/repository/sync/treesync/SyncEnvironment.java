package it.niedermann.nextcloud.tables.repository.sync.treesync;

import android.content.Context;

import androidx.annotation.NonNull;

import it.niedermann.nextcloud.tables.database.TablesDatabase;
import it.niedermann.nextcloud.tables.remote.RequestHelper;

/// Everything a [SyncAdapter] needs to access the outside world
record SyncEnvironment(
        @NonNull Context context,
        @NonNull TablesDatabase db,
        @NonNull RequestHelper requestHelper
) {
    @NonNull
    static SyncEnvironment of(@NonNull Context context) {
        return new SyncEnvironment(context, TablesDatabase.getInstance(context.getApplicationContext()), new RequestHelper(context));
    }
}
