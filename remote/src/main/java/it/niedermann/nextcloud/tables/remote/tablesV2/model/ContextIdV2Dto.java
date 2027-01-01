package it.niedermann.nextcloud.tables.remote.tablesV2.model;

import com.google.gson.annotations.SerializedName;

/// Only known part of responses to changes of applications, because the format of the other properties differs between the requests
public record ContextIdV2Dto(
        @SerializedName("id")
        long remoteId
) {
}
