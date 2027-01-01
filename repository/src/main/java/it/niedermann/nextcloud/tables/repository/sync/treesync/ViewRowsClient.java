package it.niedermann.nextcloud.tables.repository.sync.treesync;

import it.niedermann.nextcloud.tables.remote.RequestHelper;
import it.niedermann.nextcloud.tables.repository.ServerErrorHandler;
import androidx.annotation.NonNull;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CompletionException;
import java.util.concurrent.ExecutorService;

import it.niedermann.nextcloud.tables.database.entity.Account;
import it.niedermann.nextcloud.tables.remote.tablesV1.TablesV1API;
import it.niedermann.nextcloud.tables.remote.tablesV1.model.FetchRowResponseV1Dto;

/// Fetches rows using a view
class ViewRowsClient {

    private final RequestHelper requestHelper;
    private final ServerErrorHandler serverErrorHandler;
    private final ExecutorService workExecutor;

    ViewRowsClient(@NonNull RequestHelper requestHelper,
                   @NonNull ServerErrorHandler serverErrorHandler,
                   @NonNull ExecutorService workExecutor) {
        this.requestHelper = requestHelper;
        this.serverErrorHandler = serverErrorHandler;
        this.workExecutor = workExecutor;
    }

    /// @return all rows, completes exceptionally if this is not possible
    @NonNull
    CompletableFuture<List<FetchRowResponseV1Dto>> getRows(@NonNull Account account, long viewRemoteId) {
        return getRows(account, viewRemoteId, new ArrayList<>());
    }

    @NonNull
    private CompletableFuture<List<FetchRowResponseV1Dto>> getRows(@NonNull Account account,
                                                                   long viewRemoteId,
                                                                   @NonNull List<FetchRowResponseV1Dto> target) {
        return requestHelper.executeTablesV1Request(account, api -> api.getViewRows(viewRemoteId, TablesV1API.DEFAULT_API_LIMIT_ROWS, target.size()))
                .thenComposeAsync(response -> {
                    final var rows = response.body();

                    if (!response.isSuccessful() || rows == null) {
                        final var message = "Could not fetch rows of view with remote ID " + viewRemoteId;
                        throw new CompletionException(serverErrorHandler.responseToException(response, message, false)
                                .orElseGet(() -> new IllegalStateException(message)));
                    }

                    rows.stream().filter(row -> row.remoteId() != null).forEach(target::add);
                    return rows.size() < TablesV1API.DEFAULT_API_LIMIT_ROWS
                            ? CompletableFuture.completedFuture(target)
                            : getRows(account, viewRemoteId, target);
                }, workExecutor);
    }
}
