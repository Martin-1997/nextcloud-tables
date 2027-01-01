package it.niedermann.nextcloud.tables.repository.query;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import java.math.BigDecimal;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.Objects;
import java.util.Optional;
import java.util.stream.Collectors;
import java.util.stream.Stream;

import it.niedermann.nextcloud.tables.database.entity.LinkValue;
import it.niedermann.nextcloud.tables.database.entity.SelectionOption;
import it.niedermann.nextcloud.tables.database.entity.UserGroup;
import it.niedermann.nextcloud.tables.database.model.FullColumn;
import it.niedermann.nextcloud.tables.database.model.FullData;
import it.niedermann.nextcloud.tables.database.model.LinkValueWithProviderId;

/// Text representation of cells for searching, filtering and sorting
class CellText {

    private static final DateTimeFormatter DATE_TIME = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm");
    private static final DateTimeFormatter TIME = DateTimeFormatter.ofPattern("HH:mm");

    private CellText() {
        throw new UnsupportedOperationException("Do not instantiate this util class");
    }

    /// @return empty string if the cell does not have a value
    @NonNull
    static String get(@NonNull FullColumn column, @Nullable FullData fullData, @NonNull ZoneId zone) {
        if (fullData == null) {
            return "";
        }

        final var value = fullData.getData().getValue();
        final var text = switch (column.getColumn().getDataType()) {
            case TEXT_LINE, TEXT_LONG, TEXT_RICH, UNKNOWN -> value.getStringValue();
            case TEXT_LINK -> Optional.ofNullable(fullData.getLinkValueWithProviderRemoteId())
                    .map(LinkValueWithProviderId::getLinkValue)
                    .map(CellText::getLinkText)
                    .orElse(null);
            case NUMBER, NUMBER_PROGRESS, NUMBER_STARS -> Optional.ofNullable(value.getDoubleValue())
                    .map(number -> BigDecimal.valueOf(number).stripTrailingZeros().toPlainString())
                    .orElse(null);
            case DATETIME -> Optional.ofNullable(value.getInstantValue())
                    .map(instant -> DATE_TIME.format(instant.atZone(zone)))
                    .orElse(null);
            case DATETIME_DATE ->
                    Optional.ofNullable(value.getDateValue()).map(Object::toString).orElse(null);
            case DATETIME_TIME ->
                    Optional.ofNullable(value.getTimeValue()).map(TIME::format).orElse(null);
            case SELECTION, SELECTION_MULTI -> join(fullData.getSelectionOptions().stream()
                    .map(SelectionOption::getLabel));
            case USERGROUP -> join(fullData.getUserGroups().stream().map(CellText::getName));
            case RELATION ->
                    column.getRelationLabel(value.getRelationRowRemoteId()).orElse(null);
            // There is no text which could be searched for
            case SELECTION_CHECK -> null;
        };
        return text == null ? "" : text;
    }

    @NonNull
    private static String getLinkText(@NonNull LinkValue linkValue) {
        final var url = linkValue.getValue() == null ? null : linkValue.getValue().toString();
        return Stream.of(linkValue.getTitle(), url)
                .filter(Objects::nonNull)
                .distinct()
                .collect(Collectors.joining(" "));
    }

    @Nullable
    private static String getName(@NonNull UserGroup userGroup) {
        return userGroup.getDisplayName() == null ? userGroup.getRemoteId() : userGroup.getDisplayName();
    }

    @NonNull
    private static String join(@NonNull Stream<String> texts) {
        return texts.filter(Objects::nonNull).collect(Collectors.joining(", "));
    }
}
