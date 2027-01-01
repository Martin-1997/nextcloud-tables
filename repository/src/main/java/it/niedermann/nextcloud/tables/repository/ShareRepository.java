package it.niedermann.nextcloud.tables.repository;

import android.content.Context;

import androidx.annotation.AnyThread;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.annotation.VisibleForTesting;

import java.net.HttpURLConnection;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CompletionException;
import java.util.stream.Stream;

import it.niedermann.nextcloud.tables.database.entity.Account;
import it.niedermann.nextcloud.tables.remote.RequestHelper;
import it.niedermann.nextcloud.tables.remote.tablesV1.model.CreateShareRequestV1Dto;
import it.niedermann.nextcloud.tables.remote.tablesV1.model.UpdateShareRequestV1Dto;
import it.niedermann.nextcloud.tables.remote.tablesV2.model.CreateLinkShareRequestV2Dto;
import it.niedermann.nextcloud.tables.remote.tablesV2.model.ENodeCollectionV2Dto;
import it.niedermann.nextcloud.tables.remote.tablesV2.model.TransferContextRequestV2Dto;
import it.niedermann.nextcloud.tables.remote.tablesV2.model.TransferTableRequestV2Dto;
import it.niedermann.nextcloud.tables.repository.share.RequestRejectedException;
import it.niedermann.nextcloud.tables.repository.share.Share;
import it.niedermann.nextcloud.tables.repository.share.SharePermission;
import it.niedermann.nextcloud.tables.repository.share.ShareTarget;
import it.niedermann.nextcloud.tables.repository.share.ShareType;
import retrofit2.Response;

/// Shares of tables and views. They are always read from the server to never display outdated permissions.
public class ShareRepository {

    private final RequestHelper requestHelper;
    private final ServerErrorHandler serverErrorHandler;

    public ShareRepository(@NonNull Context context) {
        this(context, new RequestHelper(context));
    }

    @VisibleForTesting
    public ShareRepository(@NonNull Context context, @NonNull RequestHelper requestHelper) {
        this.requestHelper = requestHelper;
        this.serverErrorHandler = new ServerErrorHandler(context.getApplicationContext());
    }

    @AnyThread
    @NonNull
    public CompletableFuture<List<Share>> getShares(@NonNull Account account, @NonNull ShareTarget target) {
        final var shares = target.isApplication()
                ? requestHelper.executeTablesV2Request(account, api -> api.getContext(target.remoteId()))
                .thenApply(response -> Optional.ofNullable(getBody(response).ocs().data().sharing()).orElse(Map.of()).values().stream().map(Share::of).toList())
                : requestHelper.executeTablesV1Request(account, api -> target.isView()
                        ? api.getViewShares(target.remoteId())
                        : api.getTableShares(target.remoteId()))
                .thenApply(response -> getBody(response).stream().map(Share::of).toList());
        return shares
                .thenApply(result -> result.stream()
                        .sorted(Comparator.comparing(Share::type).thenComparing(Share::displayName, String.CASE_INSENSITIVE_ORDER).thenComparing(Share::id))
                        .toList());
    }

    @AnyThread
    @NonNull
    public CompletableFuture<Void> createShare(@NonNull Account account,
                                               @NonNull ShareTarget target,
                                               @NonNull ShareType type,
                                               @NonNull String receiver) {
        return requestHelper.executeTablesV1Request(account, api -> api.createShare(new CreateShareRequestV1Dto(
                        target.remoteId(), target.type().remoteId, receiver, type.remoteId,
                        true, false, false, false, false)))
                .thenAccept(this::getBody);
    }

    /// @param password `null` or empty if the link should not be protected
    @AnyThread
    @NonNull
    public CompletableFuture<Void> createLink(@NonNull Account account, @NonNull ShareTarget target, @Nullable String password) {
        return requestHelper.executeTablesV2Request(account, api -> api.createLinkShare(
                        target.isView() ? ENodeCollectionV2Dto.VIEWS : ENodeCollectionV2Dto.TABLES,
                        target.remoteId(),
                        new CreateLinkShareRequestV2Dto(password == null || password.isEmpty() ? null : password)))
                .thenAccept(this::getBody);
    }

    /// The API only allows to change one permission at once
    @AnyThread
    @NonNull
    public CompletableFuture<Void> setPermissions(@NonNull Account account, @NonNull Share share, @NonNull Set<SharePermission> permissions) {
        final var changed = Stream.of(SharePermission.values())
                .filter(permission -> share.permissions().contains(permission) != permissions.contains(permission))
                .toList();

        var result = CompletableFuture.<Void>completedFuture(null);
        for (final var permission : changed) {
            result = result.thenCompose(v -> requestHelper
                    .executeTablesV1Request(account, api -> api.updateShare(share.id(), new UpdateShareRequestV1Dto(permission.remoteId, permissions.contains(permission))))
                    .thenAccept(this::getBody));
        }
        return result;
    }

    @AnyThread
    @NonNull
    public CompletableFuture<Void> deleteShare(@NonNull Account account, @NonNull Share share) {
        return requestHelper.executeTablesV1Request(account, api -> api.deleteShare(share.id()))
                .thenAccept(this::getBody);
    }

    /// Shares are kept, but the previous owner is not able to access the table anymore unless it is shared with them
    @AnyThread
    @NonNull
    public CompletableFuture<Void> transferTable(@NonNull Account account, long tableRemoteId, @NonNull String newOwnerId) {
        return requestHelper.executeTablesV2Request(account, api -> api.transferTable(tableRemoteId, new TransferTableRequestV2Dto(newOwnerId)))
                .thenAccept(this::getBody);
    }

    /// Shares are kept, but the previous owner is not able to access the application anymore unless it is shared with them
    @AnyThread
    @NonNull
    public CompletableFuture<Void> transferApplication(@NonNull Account account, long applicationRemoteId, @NonNull String newOwnerId) {
        return requestHelper.executeTablesV2Request(account, api -> api.transferContext(applicationRemoteId, new TransferContextRequestV2Dto(newOwnerId, TransferContextRequestV2Dto.OWNER_TYPE_USER)))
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
                .responseToException(response, "Could not access shares", false)
                .orElseThrow());
    }
}
