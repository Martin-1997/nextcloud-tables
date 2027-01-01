package it.niedermann.nextcloud.tables.repository.sync.mapper.tablesV2;

import androidx.annotation.NonNull;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;

import java.util.Collections;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;

import it.niedermann.nextcloud.tables.database.entity.SavedView;
import it.niedermann.nextcloud.tables.database.model.SortRule;
import it.niedermann.nextcloud.tables.database.model.ViewColumn;
import it.niedermann.nextcloud.tables.remote.tablesV1.model.UpdateViewRequestV1Dto;
import it.niedermann.nextcloud.tables.remote.tablesV2.model.SortRuleV2Dto;
import it.niedermann.nextcloud.tables.remote.tablesV2.model.ViewV2Dto;

public class ViewV2Mapper {

    /// @return without local IDs
    @NonNull
    public SavedView toEntity(@NonNull ViewV2Dto dto) {
        final var view = new SavedView();
        view.setRemoteId(dto.remoteId());
        view.setTitle(Optional.ofNullable(dto.title()).orElse(""));
        view.setEmoji(Optional.ofNullable(dto.emoji()).orElse(""));
        view.setFavorite(Boolean.TRUE.equals(dto.favorite()));
        view.setShared(Boolean.TRUE.equals(dto.isShared()));
        view.setOnSharePermission(OnSharePermissionV2Mapper.INSTANCE.toEntity(dto.onSharePermissions()));
        view.setColumns(toColumns(dto));
        view.setFilter(dto.filter() == null || dto.filter().isJsonNull() ? null : dto.filter().toString());
        view.setSort(Optional.ofNullable(dto.sort()).orElseGet(Collections::emptyList).stream()
                .map(rule -> new SortRule(rule.columnId(), SortRuleV2Dto.MODE_DESC.equals(rule.mode())))
                .toList());
        view.setLayout(dto.layout());
        if (dto.viewSettings() != null) {
            view.setCardBackgroundSource(dto.viewSettings().cardBackgroundSource());
            view.setCardTitleSource(dto.viewSettings().cardTitleSource());
        }
        return view;
    }

    @NonNull
    private List<ViewColumn> toColumns(@NonNull ViewV2Dto dto) {
        if (dto.columnSettings() == null || dto.columnSettings().isEmpty()) {
            return Optional.ofNullable(dto.columns()).orElseGet(Collections::emptyList).stream()
                    .map(ViewColumn::new)
                    .toList();
        }

        return dto.columnSettings().stream()
                .sorted(Comparator.comparingInt(ViewV2Dto.ViewColumnV2Dto::order))
                .map(column -> new ViewColumn(column.columnId(), Boolean.TRUE.equals(column.readonly()), Boolean.TRUE.equals(column.mandatory())))
                .toList();
    }

    @NonNull
    public UpdateViewRequestV1Dto toUpdateRequest(@NonNull SavedView view) {
        final var data = new JsonObject();
        data.addProperty("title", view.getTitle());
        data.addProperty("emoji", view.getEmoji());

        if (view.getColumns() != null) {
            final var columns = new JsonArray();
            for (int i = 0; i < view.getColumns().size(); i++) {
                final var viewColumn = view.getColumns().get(i);
                final var column = new JsonObject();
                column.addProperty("columnId", viewColumn.columnRemoteId());
                column.addProperty("order", i);
                column.addProperty("readonly", viewColumn.readonly());
                column.addProperty("mandatory", viewColumn.mandatory());
                columns.add(column);
            }
            data.add("columnSettings", columns);
        }

        if (view.getFilter() != null) {
            data.add("filter", JsonParser.parseString(view.getFilter()));
        }

        if (view.getSort() != null) {
            final var sort = new JsonArray();
            view.getSort().forEach(sortRule -> {
                final var rule = new JsonObject();
                rule.addProperty("columnId", sortRule.columnRemoteId());
                rule.addProperty("mode", sortRule.descending() ? SortRuleV2Dto.MODE_DESC : SortRuleV2Dto.MODE_ASC);
                sort.add(rule);
            });
            data.add("sort", sort);
        }

        if (view.getLayout() != null) {
            final var viewSettings = new JsonObject();
            viewSettings.addProperty("cardBackgroundSource", view.getCardBackgroundSource());
            viewSettings.addProperty("cardTitleSource", view.getCardTitleSource());
            data.addProperty("layout", view.getLayout());
            data.add("viewSettings", viewSettings);
        }

        return new UpdateViewRequestV1Dto(data);
    }
}
