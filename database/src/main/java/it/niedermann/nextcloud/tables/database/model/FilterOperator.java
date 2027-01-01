package it.niedermann.nextcloud.tables.database.model;

import androidx.annotation.NonNull;
import androidx.annotation.StringRes;

import java.util.Arrays;
import java.util.List;
import java.util.Optional;

import it.niedermann.nextcloud.tables.database.R;

public enum FilterOperator {

    CONTAINS("contains", R.string.operator_contains, true),
    /// Only used by selections
    CONTAINS_ITEM("contains-item", R.string.operator_contains, true),
    DOES_NOT_CONTAIN("does-not-contain", R.string.operator_does_not_contain, true),
    BEGINS_WITH("begins-with", R.string.operator_begins_with, true),
    ENDS_WITH("ends-with", R.string.operator_ends_with, true),
    IS_EQUAL("is-equal", R.string.operator_is_equal, true),
    IS_NOT_EQUAL("is-not-equal", R.string.operator_is_not_equal, true),
    IS_GREATER_THAN("is-greater-than", R.string.operator_is_greater_than, true),
    IS_GREATER_THAN_OR_EQUAL("is-greater-than-or-equal", R.string.operator_is_greater_than_or_equal, true),
    IS_LOWER_THAN("is-lower-than", R.string.operator_is_lower_than, true),
    IS_LOWER_THAN_OR_EQUAL("is-lower-than-or-equal", R.string.operator_is_lower_than_or_equal, true),
    IS_EMPTY("is-empty", R.string.operator_is_empty, false),
    IS_NOT_EMPTY("is-not-empty", R.string.operator_is_not_empty, false),
    ;

    @NonNull
    public final String remoteId;
    @StringRes
    public final int label;
    public final boolean needsValue;

    FilterOperator(@NonNull String remoteId, @StringRes int label, boolean needsValue) {
        this.remoteId = remoteId;
        this.label = label;
        this.needsValue = needsValue;
    }

    @NonNull
    public static Optional<FilterOperator> findByRemoteId(@NonNull String remoteId) {
        return Arrays.stream(values()).filter(operator -> operator.remoteId.equals(remoteId)).findAny();
    }

    /// @return operators which are useful for columns of the given type
    @NonNull
    public static List<FilterOperator> getSupportedOperators(@NonNull EDataType dataType) {
        return switch (dataType) {
            case TEXT_LINE, TEXT_LINK ->
                    List.of(CONTAINS, DOES_NOT_CONTAIN, BEGINS_WITH, ENDS_WITH, IS_EQUAL, IS_NOT_EQUAL, IS_EMPTY, IS_NOT_EMPTY);
            case TEXT_LONG, TEXT_RICH ->
                    List.of(CONTAINS, DOES_NOT_CONTAIN, IS_EMPTY, IS_NOT_EMPTY);
            case SELECTION, SELECTION_MULTI, USERGROUP, RELATION ->
                    List.of(CONTAINS, DOES_NOT_CONTAIN, IS_EQUAL, IS_NOT_EQUAL, IS_EMPTY, IS_NOT_EMPTY);
            case SELECTION_CHECK -> List.of(IS_EQUAL, IS_NOT_EQUAL);
            case NUMBER, NUMBER_PROGRESS, NUMBER_STARS, DATETIME, DATETIME_DATE, DATETIME_TIME ->
                    List.of(IS_EQUAL, IS_NOT_EQUAL, IS_GREATER_THAN, IS_GREATER_THAN_OR_EQUAL, IS_LOWER_THAN, IS_LOWER_THAN_OR_EQUAL, IS_EMPTY, IS_NOT_EMPTY);
            case UNKNOWN -> List.of();
        };
    }
}
