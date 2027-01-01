package it.niedermann.nextcloud.tables.features.view.edit;

import it.niedermann.nextcloud.tables.database.model.EViewLayout;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import java.io.Serializable;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Objects;
import java.util.Optional;

import it.niedermann.nextcloud.tables.database.entity.SavedView;
import it.niedermann.nextcloud.tables.database.model.FilterRule;
import it.niedermann.nextcloud.tables.database.model.FullColumn;
import it.niedermann.nextcloud.tables.database.model.FullTable;
import it.niedermann.nextcloud.tables.database.model.SortRule;
import it.niedermann.nextcloud.tables.database.model.ViewColumn;
import it.niedermann.nextcloud.tables.database.model.ViewFilter;
import it.niedermann.nextcloud.tables.repository.query.TableQuery;

/// Unsaved state of the editor for views
public class ViewDraft implements Serializable {

    private final SavedView view;
    private final List<DraftColumn> columns = new ArrayList<>();
    private final List<ArrayList<FilterRule>> filter = new ArrayList<>();
    private final List<SortRule> sort = new ArrayList<>();
    private boolean filterChanged = false;
    @NonNull
    private EViewLayout layout;
    @Nullable
    private Long cardBackgroundSource;
    @Nullable
    private Long cardTitleSource;

    /// @param columns all columns of the table in their order
    public ViewDraft(@NonNull SavedView view, @NonNull List<FullColumn> columns) {
        this.view = new SavedView(view);
        ViewFilter.parse(view.getFilter()).forEach(group -> filter.add(new ArrayList<>(group)));
        layout = view.getLayoutOrDefault();
        cardBackgroundSource = view.getCardBackgroundSource();
        cardTitleSource = view.getCardTitleSource();
        sort.addAll(Optional.ofNullable(view.getSort()).orElseGet(List::of));

        final var viewColumns = Optional.ofNullable(view.getColumns()).orElseGet(List::of);
        final var added = new HashSet<Long>();
        // Columns of the view come first. Meta data like the creation date have negative IDs and must not get lost.
        viewColumns.stream()
                .filter(column -> column.columnRemoteId() < 0 || columns.stream().anyMatch(c -> Objects.equals(c.getColumn().getRemoteId(), column.columnRemoteId())))
                .filter(column -> added.add(column.columnRemoteId()))
                .forEach(column -> this.columns.add(new DraftColumn(column, true)));
        columns.stream()
                .map(column -> column.getColumn().getRemoteId())
                // The server does not know columns which are not synchronized yet
                .filter(Objects::nonNull)
                .filter(added::add)
                .forEach(remoteId -> this.columns.add(new DraftColumn(new ViewColumn(remoteId), viewColumns.isEmpty())));
    }

    /// @return new view which displays the same as the given table or view
    @NonNull
    public static SavedView createView(@NonNull FullTable fullTable, @NonNull TableQuery query) {
        final var current = fullTable.getView();
        final var view = new SavedView();
        view.setColumns(current == null ? null : current.getColumns());
        if (current != null) {
            view.setLayout(current.getLayout());
            view.setCardBackgroundSource(current.getCardBackgroundSource());
            view.setCardTitleSource(current.getCardTitleSource());
        }
        view.setFilter(ViewFilter.and(current == null ? null : current.getFilter(), query.filters()));
        view.setSort(!query.sort().isEmpty()
                ? query.sort()
                : current == null ? fullTable.getTable().getSort() : current.getSort());
        return view;
    }

    /// @return copy of the original view with all changes
    @NonNull
    public SavedView toView(@NonNull String title, @NonNull String emoji) {
        final var result = new SavedView(view);
        result.setTitle(title);
        result.setEmoji(emoji);
        result.setColumns(new ArrayList<>(columns.stream().filter(DraftColumn::selected).map(DraftColumn::column).toList()));
        result.setSort(new ArrayList<>(sort));
        // Layouts must not be sent to servers which do not support them
        if (layout != view.getLayoutOrDefault() || view.getLayout() != null) {
            result.setLayout(layout == view.getLayoutOrDefault() ? view.getLayout() : layout.remoteId);
            result.setCardBackgroundSource(cardBackgroundSource);
            result.setCardTitleSource(cardTitleSource);
        }
        if (filterChanged) {
            result.setFilter(ViewFilter.toJson(new ArrayList<>(filter)));
        }
        return result;
    }

    @NonNull
    public EViewLayout getLayout() {
        return layout;
    }

    public void setLayout(@NonNull EViewLayout layout) {
        this.layout = layout;
    }

    @Nullable
    public Long getCardBackgroundSource() {
        return cardBackgroundSource;
    }

    public void setCardBackgroundSource(@Nullable Long cardBackgroundSource) {
        this.cardBackgroundSource = cardBackgroundSource;
    }

    @Nullable
    public Long getCardTitleSource() {
        return cardTitleSource;
    }

    public void setCardTitleSource(@Nullable Long cardTitleSource) {
        this.cardTitleSource = cardTitleSource;
    }

    public boolean hasSelectedColumns() {
        return columns.stream().anyMatch(column -> column.selected() && column.column().columnRemoteId() >= 0);
    }

    /// @return whether there are conditions which will be lost when changing the filter
    public boolean hasHiddenConditions() {
        return !filterChanged && ViewFilter.hasUnsupportedRules(view.getFilter());
    }

    @NonNull
    public List<DraftColumn> getColumns() {
        return List.copyOf(columns);
    }

    public void setSelected(long columnRemoteId, boolean selected) {
        columns.replaceAll(column -> column.column().columnRemoteId() == columnRemoteId ? new DraftColumn(column.column(), selected) : column);
    }

    public void moveColumn(int from, int to) {
        columns.add(to, columns.remove(from));
    }

    @NonNull
    public List<List<FilterRule>> getFilter() {
        return List.copyOf(filter);
    }

    /// @param group position of the group, a new one is created if it does not exist
    public void addCondition(int group, @NonNull FilterRule rule) {
        if (group >= filter.size()) {
            filter.add(new ArrayList<>(List.of(rule)));
        } else if (!filter.get(group).contains(rule)) {
            filter.get(group).add(rule);
        }
        filterChanged = true;
    }

    public void removeCondition(int group, @NonNull FilterRule rule) {
        filter.get(group).remove(rule);
        if (filter.get(group).isEmpty()) {
            filter.remove(group);
        }
        filterChanged = true;
    }

    @NonNull
    public List<SortRule> getSort() {
        return List.copyOf(sort);
    }

    public void addSort(long columnRemoteId) {
        if (sort.stream().noneMatch(rule -> rule.columnRemoteId() == columnRemoteId)) {
            sort.add(new SortRule(columnRemoteId, false));
        }
    }

    public void toggleSort(@NonNull SortRule rule) {
        sort.replaceAll(r -> r.equals(rule) ? new SortRule(r.columnRemoteId(), !r.descending()) : r);
    }

    public void removeSort(@NonNull SortRule rule) {
        sort.remove(rule);
    }

    public record DraftColumn(@NonNull ViewColumn column, boolean selected) implements Serializable {
    }
}
