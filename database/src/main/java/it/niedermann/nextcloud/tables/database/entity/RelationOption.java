package it.niedermann.nextcloud.tables.database.entity;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.room.Entity;
import androidx.room.ForeignKey;
import androidx.room.Ignore;

import java.io.Serializable;
import java.util.Objects;

/// A row of another table or view that can be linked by cells of a [Column].
/// Cached because neither the other table nor its rows have to be available on this device.
@Entity(
        primaryKeys = {"columnId", "rowRemoteId"},
        foreignKeys = {
                @ForeignKey(
                        entity = Column.class,
                        parentColumns = "id",
                        childColumns = "columnId",
                        onDelete = ForeignKey.CASCADE
                )
        }
)
public class RelationOption implements Serializable {

    private long columnId;

    private long rowRemoteId;

    @Nullable
    private String label;

    public RelationOption() {
        // Default constructor
    }

    @Ignore
    public RelationOption(long columnId, long rowRemoteId, @Nullable String label) {
        this.columnId = columnId;
        this.rowRemoteId = rowRemoteId;
        this.label = label;
    }

    public long getColumnId() {
        return columnId;
    }

    public void setColumnId(long columnId) {
        this.columnId = columnId;
    }

    public long getRowRemoteId() {
        return rowRemoteId;
    }

    public void setRowRemoteId(long rowRemoteId) {
        this.rowRemoteId = rowRemoteId;
    }

    @Nullable
    public String getLabel() {
        return label;
    }

    public void setLabel(@Nullable String label) {
        this.label = label;
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (o == null || getClass() != o.getClass()) return false;
        final RelationOption that = (RelationOption) o;
        return columnId == that.columnId && rowRemoteId == that.rowRemoteId && Objects.equals(label, that.label);
    }

    @Override
    public int hashCode() {
        return Objects.hash(columnId, rowRemoteId, label);
    }

    /// Does not contain the label, because it is content of another table and might end up in logs
    @NonNull
    @Override
    public String toString() {
        return "RelationOption{columnId=" + columnId + ", rowRemoteId=" + rowRemoteId + '}';
    }
}
