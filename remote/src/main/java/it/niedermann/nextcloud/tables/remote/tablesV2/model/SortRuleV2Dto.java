package it.niedermann.nextcloud.tables.remote.tablesV2.model;

import androidx.annotation.Nullable;

import java.io.Serializable;

/// @param mode `ASC` or `DESC`
public record SortRuleV2Dto(
        long columnId,
        @Nullable String mode
) implements Serializable {

    public static final String MODE_ASC = "ASC";
    public static final String MODE_DESC = "DESC";
}
