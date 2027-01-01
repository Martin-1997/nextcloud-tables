package it.niedermann.nextcloud.tables.remote.tablesV2.model;

import java.io.Serializable;

public record ColumnOrderV2Dto(
        long columnId,
        int order
) implements Serializable {
}
