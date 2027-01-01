package it.niedermann.nextcloud.tables.database.model;

import static it.niedermann.nextcloud.tables.database.model.EDataType.DATETIME;
import static it.niedermann.nextcloud.tables.database.model.EDataType.DATETIME_DATE;
import static it.niedermann.nextcloud.tables.database.model.EDataType.DATETIME_TIME;
import static it.niedermann.nextcloud.tables.database.model.EDataType.NUMBER_STARS;
import static it.niedermann.nextcloud.tables.database.model.EDataType.RELATION;
import static it.niedermann.nextcloud.tables.database.model.EDataType.SELECTION;
import static it.niedermann.nextcloud.tables.database.model.EDataType.SELECTION_CHECK;
import static it.niedermann.nextcloud.tables.database.model.EDataType.SELECTION_MULTI;
import static it.niedermann.nextcloud.tables.database.model.EDataType.TEXT_LINE;
import static it.niedermann.nextcloud.tables.database.model.EDataType.TEXT_LINK;
import static it.niedermann.nextcloud.tables.database.model.EDataType.TEXT_RICH;
import static it.niedermann.nextcloud.tables.database.model.EDataType.USERGROUP;

import androidx.annotation.NonNull;
import androidx.annotation.StringRes;

import java.util.Arrays;
import java.util.List;
import java.util.Optional;
import java.util.Set;

import it.niedermann.nextcloud.tables.database.R;

/// Values of a [FilterRule] which depend on the current user or time
public enum FilterPlaceholder {

    ME("me", R.string.placeholder_me, Parameter.NONE, TEXT_LINE, TEXT_RICH, TEXT_LINK, SELECTION, SELECTION_MULTI, USERGROUP, RELATION),
    MY_NAME("my-name", R.string.placeholder_my_name, Parameter.NONE, TEXT_LINE, TEXT_RICH, TEXT_LINK, SELECTION, SELECTION_MULTI, USERGROUP, RELATION),
    CHECKED("checked", R.string.placeholder_checked, Parameter.NONE, SELECTION_CHECK),
    UNCHECKED("unchecked", R.string.placeholder_unchecked, Parameter.NONE, SELECTION_CHECK),
    STARS_0("stars-0", R.string.placeholder_stars_0, Parameter.NONE, NUMBER_STARS),
    STARS_1("stars-1", R.string.placeholder_stars_1, Parameter.NONE, NUMBER_STARS),
    STARS_2("stars-2", R.string.placeholder_stars_2, Parameter.NONE, NUMBER_STARS),
    STARS_3("stars-3", R.string.placeholder_stars_3, Parameter.NONE, NUMBER_STARS),
    STARS_4("stars-4", R.string.placeholder_stars_4, Parameter.NONE, NUMBER_STARS),
    STARS_5("stars-5", R.string.placeholder_stars_5, Parameter.NONE, NUMBER_STARS),
    TODAY("datetime-date-today", R.string.placeholder_today, Parameter.NONE, DATETIME_DATE, DATETIME),
    START_OF_WEEK("datetime-date-start-of-week", R.string.placeholder_start_of_week, Parameter.NONE, DATETIME_DATE, DATETIME),
    START_OF_MONTH("datetime-date-start-of-month", R.string.placeholder_start_of_month, Parameter.NONE, DATETIME_DATE, DATETIME),
    START_OF_YEAR("datetime-date-start-of-year", R.string.placeholder_start_of_year, Parameter.NONE, DATETIME_DATE, DATETIME),
    NOW("datetime-now", R.string.placeholder_now, Parameter.NONE, DATETIME),
    TIME_NOW("datetime-time-now", R.string.placeholder_now, Parameter.NONE, DATETIME_TIME),
    EXACT_DATE("datetime-exact-date", R.string.placeholder_exact_date, Parameter.DATE, DATETIME_DATE, DATETIME),
    DAYS_AHEAD("datetime-days-ahead", R.string.placeholder_days_ahead, Parameter.NUMBER, DATETIME_DATE, DATETIME),
    DAYS_AGO("datetime-days-ago", R.string.placeholder_days_ago, Parameter.NUMBER, DATETIME_DATE, DATETIME),
    ;

    private static final String PREFIX = "@";
    private static final String PARAMETER_SEPARATOR = ":";
    private static final String SELECTION_OPTION_PREFIX = "@selection-id-";
    private static final String RELATION_PREFIX = "@relation-id-";

    @NonNull
    public final String remoteId;
    @StringRes
    public final int label;
    @NonNull
    public final Parameter parameter;
    @NonNull
    private final Set<EDataType> supportedTypes;

    FilterPlaceholder(@NonNull String remoteId, @StringRes int label, @NonNull Parameter parameter, @NonNull EDataType... supportedTypes) {
        this.remoteId = remoteId;
        this.label = label;
        this.parameter = parameter;
        this.supportedTypes = Set.of(supportedTypes);
    }

    @NonNull
    public static List<FilterPlaceholder> getSupportedPlaceholders(@NonNull EDataType dataType) {
        return Arrays.stream(values()).filter(placeholder -> placeholder.supportedTypes.contains(dataType)).toList();
    }

    @NonNull
    public static Optional<FilterPlaceholder> findByValue(@NonNull String value) {
        if (!value.startsWith(PREFIX)) {
            return Optional.empty();
        }

        final var id = value.substring(PREFIX.length()).split(PARAMETER_SEPARATOR, 2)[0];
        return Arrays.stream(values()).filter(placeholder -> placeholder.remoteId.equals(id)).findAny();
    }

    /// @return for example `2026-12-24` for `@datetime-exact-date:2026-12-24`
    @NonNull
    public static String getParameter(@NonNull String value) {
        final int separator = value.indexOf(PARAMETER_SEPARATOR);
        return separator < 0 ? "" : value.substring(separator + PARAMETER_SEPARATOR.length());
    }

    @NonNull
    public String toValue() {
        return PREFIX + remoteId;
    }

    @NonNull
    public String toValue(@NonNull String parameter) {
        return toValue() + PARAMETER_SEPARATOR + parameter;
    }

    /// Option or linked row with the given ID instead of its label, which might change
    @NonNull
    public static String toItemValue(@NonNull EDataType dataType, long remoteId) {
        return (dataType == RELATION ? RELATION_PREFIX : SELECTION_OPTION_PREFIX) + remoteId;
    }

    /// @return ID of the option or linked row, empty if the value is something else
    @NonNull
    public static Optional<Long> getItemId(@NonNull String value) {
        for (final var prefix : List.of(SELECTION_OPTION_PREFIX, RELATION_PREFIX)) {
            if (value.startsWith(prefix)) {
                try {
                    return Optional.of(Long.parseLong(value.substring(prefix.length())));
                } catch (NumberFormatException e) {
                    return Optional.empty();
                }
            }
        }
        return Optional.empty();
    }

    /// Additional value which has to be provided by the user
    public enum Parameter {
        NONE,
        DATE,
        NUMBER,
    }
}
