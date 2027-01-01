package it.niedermann.nextcloud.tables.repository.query;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.annotation.VisibleForTesting;

import java.time.Clock;
import java.time.DayOfWeek;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.time.temporal.ChronoUnit;
import java.time.temporal.TemporalAdjusters;
import java.time.temporal.WeekFields;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.Optional;

import it.niedermann.nextcloud.tables.database.entity.Account;
import it.niedermann.nextcloud.tables.database.model.EDataType;
import it.niedermann.nextcloud.tables.database.model.EUserGroupType;
import it.niedermann.nextcloud.tables.database.model.FilterOperator;
import it.niedermann.nextcloud.tables.database.model.FilterPlaceholder;
import it.niedermann.nextcloud.tables.database.model.FilterRule;
import it.niedermann.nextcloud.tables.database.model.FullColumn;
import it.niedermann.nextcloud.tables.database.model.FullData;
import it.niedermann.nextcloud.tables.database.model.FullRow;
import it.niedermann.nextcloud.tables.database.model.SortRule;

/// Searches and filters rows on the device with the operators known from the web app.
public class RowFilter {

    private static final DateTimeFormatter DATE_TIME = DateTimeFormatter.ofPattern("yyyy-MM-dd H:mm");
    private static final DateTimeFormatter TIME = DateTimeFormatter.ofPattern("H:mm");

    @Nullable
    private final String userId;
    @Nullable
    private final String displayName;
    @NonNull
    private final Clock clock;
    @NonNull
    private final Locale locale;

    public RowFilter(@NonNull Account account) {
        this(account.getUserName(), account.getDisplayName(), Clock.systemDefaultZone(), Locale.getDefault());
    }

    @VisibleForTesting
    RowFilter(@Nullable String userId, @Nullable String displayName, @NonNull Clock clock, @NonNull Locale locale) {
        this.userId = userId;
        this.displayName = displayName;
        this.clock = clock;
        this.locale = locale;
    }

    /// @return rows which contain the given term in any of the given columns
    @NonNull
    public List<FullRow> search(@NonNull List<FullRow> rows, @NonNull List<FullColumn> columns, @NonNull String term) {
        final var normalizedTerm = normalize(term.trim());
        return normalizedTerm.isEmpty()
                ? rows
                : rows.stream()
                .filter(row -> columns.stream().anyMatch(column ->
                        normalize(getText(row, column)).contains(normalizedTerm)))
                .toList();
    }

    /// @param groups a row has to match all rules of at least one group
    @NonNull
    public List<FullRow> filter(@NonNull List<FullRow> rows, @NonNull List<FullColumn> columns, @NonNull List<List<FilterRule>> groups) {
        final var relevantGroups = groups.stream().filter(group -> !group.isEmpty()).toList();
        return relevantGroups.isEmpty()
                ? rows
                : rows.stream()
                .filter(row -> relevantGroups.stream().anyMatch(group -> group.stream().allMatch(rule -> matches(row, columns, rule))))
                .toList();
    }

    /// @return whether the value can be compared with values of the given type
    public boolean isValid(@NonNull EDataType dataType, @NonNull FilterOperator operator, @NonNull String value) {
        if (!operator.needsValue) {
            return true;
        }

        return switch (dataType) {
            case NUMBER, NUMBER_PROGRESS, NUMBER_STARS -> parseNumber(resolve(value)) != null;
            case DATETIME, DATETIME_DATE -> parseDateTime(resolve(value)) != null;
            case DATETIME_TIME -> parseTime(resolve(value)) != null;
            default -> !value.isBlank();
        };
    }

    /// Rules for unknown columns are ignored
    private boolean matches(@NonNull FullRow row, @NonNull List<FullColumn> columns, @NonNull FilterRule rule) {
        final var operator = rule.operator();
        final var value = resolve(rule.value());

        if (rule.columnRemoteId() == SortRule.META_ID) {
            return compareValues(operator, toDouble(row.getRow().getRemoteId()), parseNumber(value));
        } else if (rule.columnRemoteId() == SortRule.META_CREATED_BY) {
            return compareUser(operator, row.getRow().getCreatedBy(), value);
        } else if (rule.columnRemoteId() == SortRule.META_LAST_EDIT_BY) {
            return compareUser(operator, row.getRow().getLastEditBy(), value);
        } else if (rule.columnRemoteId() == SortRule.META_CREATED_AT) {
            return compareDateTime(operator, row.getRow().getCreatedAt(), value);
        } else if (rule.columnRemoteId() == SortRule.META_LAST_EDIT_AT) {
            return compareDateTime(operator, row.getRow().getLastEditAt(), value);
        }

        return columns.stream()
                .filter(column -> Objects.equals(column.getColumn().getRemoteId(), rule.columnRemoteId()))
                .findAny()
                .map(column -> matches(row, column, operator, rule.value(), value))
                .orElse(true);
    }

    private boolean matches(@NonNull FullRow row,
                            @NonNull FullColumn column,
                            @NonNull FilterOperator operator,
                            @NonNull String rawValue,
                            @NonNull String value) {
        final var fullData = getCell(row, column);
        final var cell = Optional.ofNullable(fullData).map(data -> data.getData().getValue());
        final var itemId = FilterPlaceholder.getItemId(rawValue);

        return switch (column.getColumn().getDataType()) {
            case NUMBER, NUMBER_PROGRESS, NUMBER_STARS ->
                    compareValues(operator, cell.map(v -> v.getDoubleValue()).orElse(null), parseNumber(value));
            case DATETIME_DATE ->
                    compareValues(operator, cell.map(v -> v.getDateValue()).orElse(null), Optional.ofNullable(parseDateTime(value)).map(LocalDateTime::toLocalDate).orElse(null));
            case DATETIME_TIME ->
                    compareValues(operator, cell.map(v -> v.getTimeValue()).map(time -> time.truncatedTo(ChronoUnit.MINUTES)).orElse(null), parseTime(value));
            case DATETIME ->
                    compareDateTime(operator, cell.map(v -> v.getInstantValue()).orElse(null), value);
            case SELECTION_CHECK ->
                    compareChecked(operator, cell.map(v -> v.getBooleanValue()).orElse(null), value);
            case SELECTION, SELECTION_MULTI -> itemId.isPresent()
                    ? compareItems(operator, fullData == null ? List.of() : fullData.getSelectionOptions().stream().map(option -> option.getRemoteId()).toList(), itemId.get())
                    : compareText(operator, getText(row, column), value, true);
            case RELATION -> itemId.isPresent()
                    ? compareItems(operator, cell.map(v -> v.getRelationRowRemoteId()).map(List::of).orElseGet(List::of), itemId.get())
                    : compareText(operator, getText(row, column), value, true);
            case USERGROUP -> isMe(rawValue)
                    ? compareItems(operator, fullData == null ? List.of() : fullData.getUserGroups().stream()
                    .filter(userGroup -> userGroup.getType() == EUserGroupType.USER)
                    .map(userGroup -> userGroup.getRemoteId())
                    .toList(), userId)
                    : compareText(operator, getText(row, column), value, true);
            case TEXT_LINE, TEXT_LONG, TEXT_RICH, TEXT_LINK, UNKNOWN ->
                    compareText(operator, getText(row, column), value, false);
        };
    }

    private static boolean isMe(@NonNull String value) {
        return FilterPlaceholder.findByValue(value).filter(placeholder -> placeholder == FilterPlaceholder.ME).isPresent();
    }

    /// @param emptyMatchesNegation the web app hides empty texts for negated operators, but not other empty values
    private boolean compareText(@NonNull FilterOperator operator, @NonNull String text, @NonNull String value, boolean emptyMatchesNegation) {
        final var cell = normalize(text);
        final var expected = normalize(value);
        final var negationPossible = emptyMatchesNegation || !cell.isEmpty();

        return switch (operator) {
            case CONTAINS, CONTAINS_ITEM -> cell.contains(expected);
            case DOES_NOT_CONTAIN -> negationPossible && !cell.contains(expected);
            case BEGINS_WITH -> cell.startsWith(expected);
            case ENDS_WITH -> cell.endsWith(expected);
            case IS_EQUAL -> cell.equals(expected);
            case IS_NOT_EQUAL -> negationPossible && !cell.equals(expected);
            case IS_EMPTY -> cell.isEmpty();
            case IS_NOT_EMPTY -> !cell.isEmpty();
            case IS_GREATER_THAN, IS_GREATER_THAN_OR_EQUAL, IS_LOWER_THAN, IS_LOWER_THAN_OR_EQUAL ->
                    false;
        };
    }

    private boolean compareUser(@NonNull FilterOperator operator, @Nullable String user, @NonNull String value) {
        // The database only knows the ID of the user, but filters usually contain the name
        final var isMe = user != null && user.equals(userId) && value.equals(displayName);
        return compareText(operator, user == null ? "" : user, isMe ? user : value, true);
    }

    private static <T> boolean compareItems(@NonNull FilterOperator operator, @NonNull List<T> items, @Nullable T item) {
        return switch (operator) {
            case CONTAINS, CONTAINS_ITEM -> items.contains(item);
            case DOES_NOT_CONTAIN -> !items.contains(item);
            case IS_EQUAL -> items.size() == 1 && items.contains(item);
            case IS_NOT_EQUAL -> !(items.size() == 1 && items.contains(item));
            case IS_EMPTY -> items.isEmpty();
            case IS_NOT_EMPTY -> !items.isEmpty();
            default -> false;
        };
    }

    private static boolean compareChecked(@NonNull FilterOperator operator, @Nullable Boolean checked, @NonNull String value) {
        final var expected = List.of("true", "yes", "1").contains(value.trim().toLowerCase(Locale.ROOT));
        return switch (operator) {
            case IS_EQUAL -> Boolean.TRUE.equals(checked) == expected;
            case IS_NOT_EQUAL -> Boolean.TRUE.equals(checked) != expected;
            case IS_EMPTY -> checked == null;
            case IS_NOT_EMPTY -> checked != null;
            default -> false;
        };
    }

    private boolean compareDateTime(@NonNull FilterOperator operator, @Nullable Instant instant, @NonNull String value) {
        final var expected = parseDateTime(value);
        final var cell = instant == null ? null : instant.atZone(clock.getZone()).toLocalDateTime().truncatedTo(ChronoUnit.MINUTES);

        // A date without time means the whole day
        return parseDate(value) != null && (operator == FilterOperator.IS_EQUAL || operator == FilterOperator.IS_NOT_EQUAL)
                ? compareValues(operator, cell == null ? null : cell.toLocalDate(), parseDate(value))
                : compareValues(operator, cell, expected);
    }

    /// Empty cells are neither greater nor lower than any value
    private static <T extends Comparable<? super T>> boolean compareValues(@NonNull FilterOperator operator, @Nullable T cell, @Nullable T expected) {
        if (operator == FilterOperator.IS_EMPTY) {
            return cell == null;
        } else if (operator == FilterOperator.IS_NOT_EMPTY) {
            return cell != null;
        } else if (cell == null || expected == null) {
            return operator == FilterOperator.IS_NOT_EQUAL && expected != null;
        }

        final int result = cell.compareTo(expected);
        return switch (operator) {
            case IS_EQUAL -> result == 0;
            case IS_NOT_EQUAL -> result != 0;
            case IS_GREATER_THAN -> result > 0;
            case IS_GREATER_THAN_OR_EQUAL -> result >= 0;
            case IS_LOWER_THAN -> result < 0;
            case IS_LOWER_THAN_OR_EQUAL -> result <= 0;
            default -> false;
        };
    }

    /// @return the value a placeholder stands for, unknown placeholders are treated as text
    @NonNull
    private String resolve(@NonNull String value) {
        final var today = LocalDate.now(clock);
        return FilterPlaceholder.findByValue(value).map(placeholder -> switch (placeholder) {
            case ME -> Objects.requireNonNullElse(userId, "");
            case MY_NAME -> Objects.requireNonNullElse(displayName, "");
            case CHECKED -> "true";
            case UNCHECKED -> "false";
            case STARS_0 -> "0";
            case STARS_1 -> "1";
            case STARS_2 -> "2";
            case STARS_3 -> "3";
            case STARS_4 -> "4";
            case STARS_5 -> "5";
            case TODAY -> today.toString();
            case START_OF_WEEK -> today.with(TemporalAdjusters.previousOrSame(getFirstDayOfWeek())).toString();
            case START_OF_MONTH -> today.withDayOfMonth(1).toString();
            case START_OF_YEAR -> today.withDayOfYear(1).toString();
            case NOW -> LocalDateTime.now(clock).format(DATE_TIME);
            case TIME_NOW -> LocalTime.now(clock).format(TIME);
            case EXACT_DATE -> FilterPlaceholder.getParameter(value);
            case DAYS_AHEAD -> parseDays(value).map(days -> today.plusDays(days).toString()).orElse("");
            case DAYS_AGO -> parseDays(value).map(days -> today.minusDays(days).toString()).orElse("");
        }).orElse(value);
    }

    @NonNull
    private DayOfWeek getFirstDayOfWeek() {
        return WeekFields.of(locale).getFirstDayOfWeek();
    }

    @NonNull
    private static Optional<Integer> parseDays(@NonNull String value) {
        try {
            return Optional.of(Integer.parseInt(FilterPlaceholder.getParameter(value).trim())).map(days -> Math.max(0, days));
        } catch (NumberFormatException e) {
            return Optional.empty();
        }
    }

    @Nullable
    private static Double parseNumber(@NonNull String value) {
        try {
            return Double.valueOf(value.trim().replace(',', '.'));
        } catch (NumberFormatException e) {
            return null;
        }
    }

    @Nullable
    private static Double toDouble(@Nullable Long value) {
        return value == null ? null : value.doubleValue();
    }

    @Nullable
    private static LocalDate parseDate(@NonNull String value) {
        try {
            return LocalDate.parse(value.trim());
        } catch (DateTimeParseException e) {
            return null;
        }
    }

    @Nullable
    private static LocalDateTime parseDateTime(@NonNull String value) {
        final var date = parseDate(value);
        if (date != null) {
            return date.atStartOfDay();
        }

        try {
            return LocalDateTime.parse(value.trim(), DATE_TIME);
        } catch (DateTimeParseException e) {
            return null;
        }
    }

    @Nullable
    private static LocalTime parseTime(@NonNull String value) {
        try {
            return LocalTime.parse(value.trim(), TIME);
        } catch (DateTimeParseException e) {
            return null;
        }
    }

    @NonNull
    private String getText(@NonNull FullRow row, @NonNull FullColumn column) {
        return CellText.get(column, getCell(row, column), clock.getZone());
    }

    @Nullable
    private static FullData getCell(@NonNull FullRow row, @NonNull FullColumn column) {
        return row.getFullData().stream()
                .filter(data -> data.getData().getColumnId() == column.getColumn().getId())
                .findAny()
                .orElse(null);
    }

    @NonNull
    private String normalize(@NonNull String text) {
        return text.toLowerCase(locale);
    }
}
