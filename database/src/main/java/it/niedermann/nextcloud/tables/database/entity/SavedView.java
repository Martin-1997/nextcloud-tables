package it.niedermann.nextcloud.tables.database.entity;

import it.niedermann.nextcloud.tables.database.model.EViewLayout;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.room.ColumnInfo;
import androidx.room.Embedded;
import androidx.room.Entity;
import androidx.room.ForeignKey;
import androidx.room.Ignore;

import java.util.List;
import java.util.Objects;

import it.niedermann.nextcloud.tables.database.model.SortRule;
import it.niedermann.nextcloud.tables.database.model.ViewColumn;
import it.niedermann.nextcloud.tables.database.model.ViewFilter;

/// A view of a [Table]. The name avoids confusion with views of Android.
@Entity(
        inheritSuperIndices = true,
        foreignKeys = {
                @ForeignKey(
                        entity = Table.class,
                        parentColumns = "id",
                        childColumns = "tableId",
                        onDelete = ForeignKey.CASCADE
                ),
                @ForeignKey(
                        entity = Account.class,
                        parentColumns = "id",
                        childColumns = "accountId",
                        onDelete = ForeignKey.CASCADE
                )
        }
)
public class SavedView extends AbstractTableRelatedEntity {

    @NonNull
    @ColumnInfo(defaultValue = "")
    private String title = "";

    @NonNull
    @ColumnInfo(defaultValue = "")
    private String emoji = "";

    @ColumnInfo(defaultValue = "0")
    private boolean favorite;

    /// `false` if the user owns the view
    @ColumnInfo(defaultValue = "0")
    private boolean isShared;

    @NonNull
    @Embedded
    private OnSharePermission onSharePermission = new OnSharePermission();

    /// Displayed columns in their order, empty if all columns are displayed
    @Nullable
    private List<ViewColumn> columns;

    /// Raw value, see [ViewFilter]
    @Nullable
    private String filter;

    @Nullable
    private List<SortRule> sort;

    /// Rows which belong to the view according to the server. `null` if the user knows the filter, so it can be applied locally.
    @Nullable
    private List<Long> rowRemoteIds;

    /// Raw value, see [EViewLayout]. `null` if the server does not support layouts.
    @Nullable
    private String layout;

    /// Remote ID of the column whose image is displayed on cards
    @Nullable
    private Long cardBackgroundSource;

    /// Remote ID of the column whose value is the title of cards
    @Nullable
    private Long cardTitleSource;

    public SavedView() {
        // Default constructor
    }

    @Ignore
    public SavedView(@NonNull SavedView view) {
        super(view);
        this.title = view.getTitle();
        this.emoji = view.getEmoji();
        this.favorite = view.isFavorite();
        this.isShared = view.isShared();
        this.onSharePermission = new OnSharePermission(view.getOnSharePermission());
        this.columns = view.getColumns();
        this.filter = view.getFilter();
        this.sort = view.getSort();
        this.rowRemoteIds = view.getRowRemoteIds();
        this.layout = view.getLayout();
        this.cardBackgroundSource = view.getCardBackgroundSource();
        this.cardTitleSource = view.getCardTitleSource();
    }

    /// @return [EViewLayout#TABLE] if the layout is unknown
    @NonNull
    public EViewLayout getLayoutOrDefault() {
        return EViewLayout.findByRemoteId(layout).orElse(EViewLayout.TABLE);
    }

    @Nullable
    public String getLayout() {
        return layout;
    }

    public void setLayout(@Nullable String layout) {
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

    public boolean hasCreatePermission() {
        return !isShared || onSharePermission.isManage() || onSharePermission.isCreate();
    }

    public boolean hasUpdatePermission() {
        return !isShared || onSharePermission.isManage() || onSharePermission.isUpdate();
    }

    public boolean hasDeletePermission() {
        return !isShared || onSharePermission.isManage() || onSharePermission.isDelete();
    }

    public boolean hasManagePermission() {
        return !isShared || onSharePermission.isManage();
    }

    /// @return whether values of the column must not be changed using this view
    public boolean isReadonly(@Nullable Long columnRemoteId) {
        return columns != null && columns.stream().anyMatch(column -> column.readonly() && Objects.equals(column.columnRemoteId(), columnRemoteId));
    }

    @NonNull
    public String getTitleWithEmoji() {
        return (emoji + " " + title).trim();
    }

    @NonNull
    public String getTitle() {
        return title;
    }

    public void setTitle(@NonNull String title) {
        this.title = title;
    }

    @NonNull
    public String getEmoji() {
        return emoji;
    }

    public void setEmoji(@NonNull String emoji) {
        this.emoji = emoji;
    }

    public boolean isFavorite() {
        return favorite;
    }

    public void setFavorite(boolean favorite) {
        this.favorite = favorite;
    }

    public boolean isShared() {
        return isShared;
    }

    public void setShared(boolean shared) {
        this.isShared = shared;
    }

    @NonNull
    public OnSharePermission getOnSharePermission() {
        return onSharePermission;
    }

    public void setOnSharePermission(@NonNull OnSharePermission onSharePermission) {
        this.onSharePermission = onSharePermission;
    }

    @Nullable
    public List<ViewColumn> getColumns() {
        return columns;
    }

    public void setColumns(@Nullable List<ViewColumn> columns) {
        this.columns = columns;
    }

    @Nullable
    public String getFilter() {
        return filter;
    }

    public void setFilter(@Nullable String filter) {
        this.filter = filter;
    }

    @Nullable
    public List<SortRule> getSort() {
        return sort;
    }

    public void setSort(@Nullable List<SortRule> sort) {
        this.sort = sort;
    }

    @Nullable
    public List<Long> getRowRemoteIds() {
        return rowRemoteIds;
    }

    public void setRowRemoteIds(@Nullable List<Long> rowRemoteIds) {
        this.rowRemoteIds = rowRemoteIds;
    }

    @NonNull
    @Override
    public String toString() {
        return getTitleWithEmoji();
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (o == null || getClass() != o.getClass()) return false;
        if (!super.equals(o)) return false;
        SavedView that = (SavedView) o;
        return Objects.equals(title, that.title) && Objects.equals(emoji, that.emoji) && favorite == that.favorite && isShared == that.isShared && Objects.equals(onSharePermission, that.onSharePermission) && Objects.equals(columns, that.columns) && Objects.equals(filter, that.filter) && Objects.equals(sort, that.sort) && Objects.equals(rowRemoteIds, that.rowRemoteIds) && Objects.equals(layout, that.layout) && Objects.equals(cardBackgroundSource, that.cardBackgroundSource) && Objects.equals(cardTitleSource, that.cardTitleSource);
    }

    @Override
    public int hashCode() {
        return Objects.hash(super.hashCode(), title, emoji, favorite, isShared, onSharePermission, columns, filter, sort, rowRemoteIds, layout, cardBackgroundSource, cardTitleSource);
    }
}
