package it.niedermann.nextcloud.tables.repository.sync.treesync;

import static java.util.concurrent.CompletableFuture.completedFuture;
import static java.util.concurrent.CompletableFuture.runAsync;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import java.util.List;
import java.util.concurrent.CompletableFuture;
import java.util.logging.Logger;

import it.niedermann.nextcloud.tables.database.entity.Account;
import it.niedermann.nextcloud.tables.database.entity.TablesApplication;
import it.niedermann.nextcloud.tables.remote.tablesV2.TablesV2API;
import it.niedermann.nextcloud.tables.repository.sync.mapper.tablesV2.ApplicationV2Mapper;
import it.niedermann.nextcloud.tables.repository.sync.report.SyncStatusReporter;

/// Fetches [TablesApplication]s. Changes are sent to the server immediately, see [it.niedermann.nextcloud.tables.repository.ApplicationRepository].
class ApplicationSyncAdapter extends AbstractPullOnlySyncAdapter {

    private static final Logger logger = Logger.getLogger(ApplicationSyncAdapter.class.getSimpleName());

    private final ApplicationV2Mapper applicationMapper = new ApplicationV2Mapper();

    ApplicationSyncAdapter(@NonNull SyncEnvironment environment, @Nullable SyncStatusReporter reporter) {
        super(environment, reporter);
    }

    @NonNull
    @Override
    public CompletableFuture<Void> pullRemoteChanges(@NonNull Account account, @NonNull Account parentEntity) {
        return requestHelper.executeTablesV2Request(account, TablesV2API::getContexts)
                .thenComposeAsync(response -> {
                    if (response.code() == 404) {
                        logger.info("← Server does not support applications");
                        return completedFuture(null);
                    }

                    final var body = response.body();
                    if (!response.isSuccessful() || body == null || body.ocs() == null || body.ocs().data() == null) {
                        final var message = "Could not fetch applications";
                        throwError(serverErrorHandler.responseToException(response, message, false)
                                .orElseGet(() -> new IllegalStateException(message)));
                    }

                    final var applications = body.ocs().data().stream()
                            .filter(context -> context.remoteId() != null)
                            .map(applicationMapper::toEntity)
                            .toList();
                    return runAsync(() -> save(account, applications), db.getSyncWriteExecutor());
                }, workExecutor);
    }

    private void save(@NonNull Account account, @NonNull List<TablesApplication> applications) {
        db.runInTransaction(() -> {
            final var existingIds = db.getTablesApplicationDao().getRemoteAndLocalIds(account.getId());
            for (final var application : applications) {
                application.setAccountId(account.getId());
                final var existingId = existingIds.get(application.getRemoteId());
                if (existingId == null) {
                    db.getTablesApplicationDao().insert(application);
                } else {
                    application.setId(existingId);
                    db.getTablesApplicationDao().update(application);
                }
            }
            db.getTablesApplicationDao().deleteExcept(account.getId(), applications.stream().map(TablesApplication::getRemoteId).toList());
        });
    }
}
