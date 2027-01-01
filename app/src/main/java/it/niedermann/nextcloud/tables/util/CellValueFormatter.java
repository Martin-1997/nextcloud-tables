package it.niedermann.nextcloud.tables.util;

import static java.util.function.Predicate.not;
import static java.util.stream.Collectors.joining;

import android.content.Context;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.time.format.FormatStyle;
import java.util.Locale;
import java.util.Optional;

import it.niedermann.nextcloud.tables.database.model.FullColumn;
import it.niedermann.nextcloud.tables.R;
import it.niedermann.nextcloud.tables.database.entity.Column;
import it.niedermann.nextcloud.tables.database.entity.SelectionOption;
import it.niedermann.nextcloud.tables.database.model.FullData;
import it.niedermann.nextcloud.tables.database.model.LinkValueWithProviderId;

/// Formats values of cells as human readable plain text
public class CellValueFormatter {

    private final Context context;

    public CellValueFormatter(@NonNull Context context) {
        this.context = context;
    }

    /// @return [Optional#empty()] if the cell has no value
    @NonNull
    public Optional<String> format(@NonNull FullColumn fullColumn, @Nullable FullData fullData) {
        if (fullData == null) {
            return Optional.empty();
        }

        final var column = fullColumn.getColumn();
        final var value = fullData.getData().getValue();

        return Optional.ofNullable(switch (column.getDataType()) {
            case TEXT_LINE, TEXT_LONG, TEXT_RICH, UNKNOWN -> value.getStringValue();
            case TEXT_LINK -> Optional
                    .ofNullable(fullData.getLinkValueWithProviderRemoteId())
                    .map(LinkValueWithProviderId::getLinkValue)
                    .map(linkValue -> TextLinkUtil.getLinkAsDisplayValue(context, linkValue))
                    .orElse(null);
            case DATETIME -> Optional
                    .ofNullable(value.getInstantValue())
                    .map(instant -> instant.atZone(ZoneId.systemDefault()))
                    .map(DateTimeFormatter.ofLocalizedDateTime(FormatStyle.MEDIUM)::format)
                    .orElse(null);
            case DATETIME_DATE -> Optional
                    .ofNullable(value.getDateValue())
                    .map(DateTimeFormatter.ofLocalizedDate(FormatStyle.MEDIUM)::format)
                    .orElse(null);
            case DATETIME_TIME -> Optional
                    .ofNullable(value.getTimeValue())
                    .map(DateTimeFormatter.ofLocalizedTime(FormatStyle.MEDIUM)::format)
                    .orElse(null);
            case SELECTION, SELECTION_MULTI -> fullData.getSelectionOptions().stream()
                    .map(SelectionOption::getLabel)
                    .collect(joining(", "));
            case SELECTION_CHECK -> value.getBooleanValue() == null
                    ? null
                    : context.getString(value.getBooleanValue() ? R.string.simple_yes : R.string.simple_no);
            case NUMBER -> value.getDoubleValue() == null
                    ? null
                    : formatNumber(column, value.getDoubleValue());
            case NUMBER_PROGRESS -> value.getDoubleValue() == null
                    ? null
                    : context.getString(R.string.format_percent, value.getDoubleValue().intValue());
            case NUMBER_STARS -> value.getDoubleValue() == null
                    ? null
                    : context.getString(R.string.format_stars, value.getDoubleValue().intValue());
            case USERGROUP -> fullData.getUserGroups().stream()
                    .map(UserGroupUtil::getLabel)
                    .collect(joining(", "));
            case RELATION -> formatRelation(context, fullColumn, value.getRelationRowRemoteId());
        }).filter(not(String::isBlank));
    }

    @Nullable
    public static String formatRelation(@NonNull Context context, @NonNull FullColumn fullColumn, @Nullable Long rowRemoteId) {
        return rowRemoteId == null
                ? null
                : fullColumn.getRelationLabel(rowRemoteId)
                .filter(not(String::isBlank))
                .orElseGet(() -> context.getString(R.string.relation_unknown_row, rowRemoteId));
    }

    @NonNull
    private String formatNumber(@NonNull Column column, double value) {
        final var attributes = column.getNumberAttributes();
        final var decimals = Optional.ofNullable(attributes.numberDecimals()).orElse(0);
        return Optional.ofNullable(attributes.numberPrefix()).orElse("")
                + String.format(Locale.getDefault(), "%." + decimals + "f", value)
                + Optional.ofNullable(attributes.numberSuffix()).orElse("");
    }
}
