package it.niedermann.nextcloud.tables.remote.tablesV2.model;

import androidx.annotation.Nullable;

/// @param password `null` if the link is not protected
public record CreateLinkShareRequestV2Dto(
        @Nullable String password
) {
}
