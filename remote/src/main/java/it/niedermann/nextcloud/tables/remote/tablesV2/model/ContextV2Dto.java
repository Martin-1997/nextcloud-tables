package it.niedermann.nextcloud.tables.remote.tablesV2.model;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import com.google.gson.annotations.SerializedName;

import java.util.Map;

/// Applications are called contexts in the API.
///
/// Responses to changes look differently, see [ContextIdV2Dto].
public record ContextV2Dto(
        @SerializedName("id")
        @Nullable Long remoteId,
        @Nullable String name,
        @Nullable String iconName,
        @Nullable String description,
        @Nullable String owner,
        /// by the ID of the share
        @Nullable Map<Long, ContextShareV2Dto> sharing,
        /// by the ID of the relation between the application and the table or view
        @Nullable Map<Long, ContextNodeV2Dto> nodes,
        @Nullable Map<Long, ContextPageV2Dto> pages
) {

    public record ContextShareV2Dto(
            @SerializedName("share_id")
            long shareId,
            @Nullable String receiver,
            @SerializedName("receiver_type")
            @Nullable String receiverType,
            @SerializedName("receiver_display_name")
            @Nullable String receiverDisplayName
    ) {
    }

    public record ContextNodeV2Dto(
            /// ID of the relation
            long id,
            @SerializedName("node_id")
            long nodeId,
            @SerializedName("node_type")
            int nodeType,
            int permissions
    ) {
    }

    public record ContextPageV2Dto(
            long id,
            @Nullable Map<Long, ContextPageContentV2Dto> content
    ) {
    }

    public record ContextPageContentV2Dto(
            @SerializedName("node_rel_id")
            long nodeRelationId,
            int order
    ) {
    }

    @NonNull
    @Override
    public String toString() {
        return String.valueOf(name);
    }
}
