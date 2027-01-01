package it.niedermann.nextcloud.tables.repository;

import android.content.Context;

import androidx.annotation.AnyThread;
import androidx.annotation.NonNull;
import androidx.annotation.VisibleForTesting;

import java.net.HttpURLConnection;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CompletionException;

import it.niedermann.nextcloud.tables.database.entity.Account;
import it.niedermann.nextcloud.tables.remote.RequestHelper;
import it.niedermann.nextcloud.tables.remote.tablesV2.model.PreviewSchemeRequestV2Dto;
import it.niedermann.nextcloud.tables.remote.tablesV2.model.SchemeV2Dto;
import it.niedermann.nextcloud.tables.repository.scheme.SchemeChanges;
import it.niedermann.nextcloud.tables.repository.scheme.TableScheme;
import it.niedermann.nextcloud.tables.repository.share.RequestRejectedException;
import retrofit2.Response;

/// Exports and imports the structure of tables with the help of the server. This does not work offline.
/// Changes are available on this device after the next synchronization.
public class SchemeRepository {

    private final RequestHelper requestHelper;
    private final ServerErrorHandler serverErrorHandler;

    public SchemeRepository(@NonNull Context context) {
        this(context, new RequestHelper(context));
    }

    @VisibleForTesting
    public SchemeRepository(@NonNull Context context, @NonNull RequestHelper requestHelper) {
        this.requestHelper = requestHelper;
        this.serverErrorHandler = new ServerErrorHandler(context.getApplicationContext());
    }

    @AnyThread
    @NonNull
    public CompletableFuture<TableScheme> getScheme(@NonNull Account account, long tableRemoteId) {
        return requestHelper.executeTablesV2Request(account, api -> api.getScheme(tableRemoteId))
                .thenApply(response -> new TableScheme(getBody(response).ocs().data().json()));
    }

    @AnyThread
    @NonNull
    public CompletableFuture<Void> createTable(@NonNull Account account, @NonNull TableScheme scheme) {
        return requestHelper.executeTablesV2Request(account, api -> api.createTableFromScheme(new SchemeV2Dto(scheme.json())))
                .thenAccept(this::getBody);
    }

    @AnyThread
    @NonNull
    public CompletableFuture<SchemeChanges> getChanges(@NonNull Account account, long tableRemoteId, @NonNull TableScheme scheme) {
        return requestHelper.executeTablesV2Request(account, api -> api.previewSchemeChanges(tableRemoteId, new PreviewSchemeRequestV2Dto(new SchemeV2Dto(scheme.json()))))
                .thenApply(response -> SchemeChanges.of(scheme, getBody(response).ocs().data().json()));
    }

    @AnyThread
    @NonNull
    public CompletableFuture<Void> applyChanges(@NonNull Account account, long tableRemoteId, @NonNull SchemeChanges changes) {
        return requestHelper.executeTablesV2Request(account, api -> api.importScheme(tableRemoteId, new SchemeV2Dto(changes.request())))
                .thenAccept(this::getBody);
    }

    @NonNull
    private <T> T getBody(@NonNull Response<T> response) {
        if (response.isSuccessful()) {
            final var body = response.body();
            if (body == null) {
                throw new CompletionException(new NullPointerException("Response body was null"));
            }
            return body;
        }

        if (response.code() == HttpURLConnection.HTTP_BAD_REQUEST) {
            final var message = ServerErrorHandler.getServerMessage(response);
            if (message.isPresent()) {
                throw new CompletionException(new RequestRejectedException(message.get()));
            }
        }

        throw new CompletionException(serverErrorHandler
                .responseToException(response, "Could not access scheme", false)
                .orElseThrow());
    }
}
