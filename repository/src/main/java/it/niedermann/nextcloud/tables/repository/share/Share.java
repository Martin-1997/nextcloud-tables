package it.niedermann.nextcloud.tables.repository.share;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import java.io.Serializable;
import java.util.EnumSet;
import java.util.Set;

import it.niedermann.nextcloud.tables.database.entity.Account;
import it.niedermann.nextcloud.tables.remote.tablesV1.model.ShareV1Dto;
import it.niedermann.nextcloud.tables.remote.tablesV2.model.ContextV2Dto;

/// Access to a table or view. Shares are not available offline.
///
/// @param id          remote ID
/// @param displayName empty for links
/// @param token       only available for links
public record Share(
        long id,
        @NonNull ShareType type,
        @NonNull String receiver,
        @NonNull String displayName,
        @Nullable String token,
        boolean hasPassword,
        @NonNull Set<SharePermission> permissions
) implements Serializable {

    @NonNull
    public static Share of(@NonNull ShareV1Dto dto) {
        final var permissions = EnumSet.noneOf(SharePermission.class);
        if (dto.permissionRead()) permissions.add(SharePermission.READ);
        if (dto.permissionCreate()) permissions.add(SharePermission.CREATE);
        if (dto.permissionUpdate()) permissions.add(SharePermission.UPDATE);
        if (dto.permissionDelete()) permissions.add(SharePermission.DELETE);
        if (dto.permissionManage()) permissions.add(SharePermission.MANAGE);

        final var receiver = dto.receiver() == null ? "" : dto.receiver();
        return new Share(
                dto.id(),
                ShareType.findByRemoteId(dto.receiverType()),
                receiver,
                dto.receiverDisplayName() == null || dto.receiverDisplayName().isBlank() ? receiver : dto.receiverDisplayName(),
                dto.token(),
                dto.password() != null && !dto.password().isEmpty(),
                permissions);
    }

    /// Permissions are part of the application, because they depend on the table or view
    @NonNull
    public static Share of(@NonNull ContextV2Dto.ContextShareV2Dto dto) {
        final var receiver = dto.receiver() == null ? "" : dto.receiver();
        return new Share(
                dto.shareId(),
                ShareType.findByRemoteId(dto.receiverType()),
                receiver,
                dto.receiverDisplayName() == null || dto.receiverDisplayName().isBlank() ? receiver : dto.receiverDisplayName(),
                null,
                false,
                Set.of());
    }

    /// @return address of the public page, `null` if this is not a link
    @Nullable
    public String getUrl(@NonNull Account account) {
        return type == ShareType.LINK && token != null
                ? account.getUrl() + "/index.php/apps/tables/s/" + token
                : null;
    }
}
