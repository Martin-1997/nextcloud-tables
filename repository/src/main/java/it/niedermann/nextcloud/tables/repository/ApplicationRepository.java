package it.niedermann.nextcloud.tables.repository;

import android.content.Context;

import androidx.annotation.AnyThread;
import androidx.annotation.NonNull;
import androidx.annotation.VisibleForTesting;

import java.net.HttpURLConnection;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CompletionException;

import it.niedermann.nextcloud.tables.database.entity.Account;
import it.niedermann.nextcloud.tables.database.entity.TablesApplication;
import it.niedermann.nextcloud.tables.remote.RequestHelper;
import it.niedermann.nextcloud.tables.repository.share.RequestRejectedException;
import it.niedermann.nextcloud.tables.repository.sync.mapper.tablesV2.ApplicationV2Mapper;
import retrofit2.Response;

/// Changes applications, which requires a connection to the server. The local state is updated by the next synchronization.
public class ApplicationRepository {

    private final ApplicationV2Mapper applicationMapper = new ApplicationV2Mapper();
    private final RequestHelper requestHelper;
    private final ServerErrorHandler serverErrorHandler;

    public ApplicationRepository(@NonNull Context context) {
        this(context, new RequestHelper(context));
    }

    @VisibleForTesting
    public ApplicationRepository(@NonNull Context context, @NonNull RequestHelper requestHelper) {
        this.requestHelper = requestHelper;
        this.serverErrorHandler = new ServerErrorHandler(context.getApplicationContext());
    }

    /// Creates the application if it has no remote ID
    @AnyThread
    @NonNull
    public CompletableFuture<Void> save(@NonNull Account account, @NonNull TablesApplication application) {
        final var request = applicationMapper.toRequest(application);
        final var remoteId = application.getRemoteId();
        return requestHelper.executeTablesV2Request(account, api -> remoteId == null
                        ? api.createContext(request)
                        : api.updateContext(remoteId, request))
                .thenAccept(this::checkResponse);
    }

    /// The tables and views of the application are kept
    @AnyThread
    @NonNull
    public CompletableFuture<Void> delete(@NonNull Account account, long applicationRemoteId) {
        return requestHelper.executeTablesV2Request(account, api -> api.deleteContext(applicationRemoteId))
                .thenAccept(response -> {
                    if (response.code() != HttpURLConnection.HTTP_NOT_FOUND) {
                        checkResponse(response);
                    }
                });
    }

    private void checkResponse(@NonNull Response<?> response) {
        if (response.isSuccessful()) {
            return;
        }

        if (response.code() == HttpURLConnection.HTTP_BAD_REQUEST || response.code() == HttpURLConnection.HTTP_FORBIDDEN) {
            final var message = ServerErrorHandler.getServerMessage(response);
            if (message.isPresent()) {
                throw new CompletionException(new RequestRejectedException(message.get()));
            }
        }

        throw new CompletionException(serverErrorHandler
                .responseToException(response, "Could not change application", false)
                .orElseThrow());
    }
}
