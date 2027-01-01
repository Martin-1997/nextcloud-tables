package it.niedermann.nextcloud.tables.repository;

import android.content.Context;

import androidx.annotation.AnyThread;
import androidx.annotation.NonNull;
import androidx.annotation.VisibleForTesting;

import java.util.EnumSet;
import java.util.Set;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CompletionException;

import it.niedermann.nextcloud.tables.database.entity.Account;
import it.niedermann.nextcloud.tables.remote.RequestHelper;
import it.niedermann.nextcloud.tables.remote.tablesV2.model.ENodeTypeV2Dto;
import it.niedermann.nextcloud.tables.remote.tablesV2.model.SetConfigRequestV2Dto;
import it.niedermann.nextcloud.tables.repository.notification.NotificationSetting;
import it.niedermann.nextcloud.tables.repository.share.ShareTarget;
import retrofit2.Response;

/// Reads and changes which notifications the server sends. This does not work offline.
public class NotificationRepository {

    private final RequestHelper requestHelper;
    private final ServerErrorHandler serverErrorHandler;

    public NotificationRepository(@NonNull Context context) {
        this(context, new RequestHelper(context));
    }

    @VisibleForTesting
    public NotificationRepository(@NonNull Context context, @NonNull RequestHelper requestHelper) {
        this.requestHelper = requestHelper;
        this.serverErrorHandler = new ServerErrorHandler(context.getApplicationContext());
    }

    /// @return the enabled settings
    @AnyThread
    @NonNull
    public CompletableFuture<Set<NotificationSetting>> getSettings(@NonNull Account account, @NonNull ShareTarget target) {
        return requestHelper.executeTablesV2Request(account, api -> api.getNotificationConfig(target.isView() ? ENodeTypeV2Dto.VIEW : ENodeTypeV2Dto.TABLE, target.remoteId()))
                .thenApply(response -> {
                    final var config = getBody(response).ocs().data();
                    final var settings = EnumSet.noneOf(NotificationSetting.class);
                    if (config.notifyRow()) {
                        settings.add(NotificationSetting.CONTENT);
                    }
                    if (config.notifyColumn()) {
                        settings.add(NotificationSetting.STRUCTURE);
                    }
                    if (config.notifyAssigned()) {
                        settings.add(NotificationSetting.ASSIGNED);
                    }
                    return settings;
                });
    }

    @AnyThread
    @NonNull
    public CompletableFuture<Void> setEnabled(@NonNull Account account, @NonNull ShareTarget target, @NonNull NotificationSetting setting, boolean enabled) {
        final var key = (target.isView() ? "view" : "table") + ":" + target.remoteId() + ":" + setting.remoteKey;
        return requestHelper.executeTablesV2Request(account, api -> api.setConfig(key, new SetConfigRequestV2Dto(enabled)))
                .thenAccept(this::getBody);
    }

    @NonNull
    private <T> T getBody(@NonNull Response<T> response) {
        if (!response.isSuccessful()) {
            throw new CompletionException(serverErrorHandler
                    .responseToException(response, "Could not access notification settings", false)
                    .orElseThrow());
        }
        final var body = response.body();
        if (body == null) {
            throw new CompletionException(new NullPointerException("Response body was null"));
        }
        return body;
    }
}
