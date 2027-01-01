package it.niedermann.nextcloud.tables.features.table.view.card;

import android.content.Context;
import android.net.Uri;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.function.Function;
import java.util.stream.Collectors;

import it.niedermann.nextcloud.tables.database.entity.Account;
import it.niedermann.nextcloud.tables.database.entity.LinkValue;
import it.niedermann.nextcloud.tables.database.entity.SavedView;
import it.niedermann.nextcloud.tables.database.model.EViewLayout;
import it.niedermann.nextcloud.tables.database.model.FullColumn;
import it.niedermann.nextcloud.tables.database.model.FullData;
import it.niedermann.nextcloud.tables.database.model.FullTable;
import it.niedermann.nextcloud.tables.database.model.LinkValueWithProviderId;
import it.niedermann.nextcloud.tables.util.CellValueFormatter;
import it.niedermann.nextcloud.tables.util.FilePreviewUtil;

public class CardFactory {

    private static final int MAX_DETAILS = 4;
    private final CellValueFormatter formatter;

    public CardFactory(@NonNull Context context) {
        this.formatter = new CellValueFormatter(context);
    }

    @NonNull
    public List<Card> createCards(@NonNull Account account, @NonNull FullTable fullTable, @NonNull SavedView view) {
        final var columns = fullTable.getColumns();
        final var imageColumn = findColumn(columns, view.getCardBackgroundSource());
        final var titleColumn = findColumn(columns, view.getCardTitleSource()).or(() -> columns.stream()
                // Same as in the web app: The first column often contains the image
                .skip(columns.size() > 1 ? 1 : 0)
                .findFirst());

        return fullTable.getRows().stream().map(row -> {
            final Map<Long, FullData> cells = row.getFullData().stream()
                    .collect(Collectors.toMap(data -> data.getData().getColumnId(), Function.identity(), (a, b) -> a));
            final var title = titleColumn.flatMap(column -> format(column, cells)).orElse("");
            final var image = imageColumn
                    .map(column -> cells.get(column.getColumn().getId()))
                    .map(FullData::getLinkValueWithProviderRemoteId)
                    .map(LinkValueWithProviderId::getLinkValue)
                    .map(LinkValue::getValue)
                    .map(Uri::toString)
                    .flatMap(link -> FilePreviewUtil.findFileId(account, link));

            final List<Card.Detail> details = view.getLayoutOrDefault() != EViewLayout.GALLERY
                    ? List.of()
                    : columns.stream()
                    .filter(column -> titleColumn.filter(c -> c == column).isEmpty() && imageColumn.filter(c -> c == column).isEmpty())
                    .flatMap(column -> format(column, cells)
                            .map(value -> new Card.Detail(column.getColumn().getTitle(), value))
                            .stream())
                    .limit(MAX_DETAILS)
                    .toList();
            return new Card(row, title, image.orElse(null), details);
        }).toList();
    }

    @NonNull
    private Optional<String> format(@NonNull FullColumn column, @NonNull Map<Long, FullData> cells) {
        return formatter.format(column, cells.get(column.getColumn().getId()));
    }

    @NonNull
    private static Optional<FullColumn> findColumn(@NonNull List<FullColumn> columns, @Nullable Long remoteId) {
        return remoteId == null
                ? Optional.empty()
                : columns.stream().filter(column -> Objects.equals(column.getColumn().getRemoteId(), remoteId)).findAny();
    }
}
