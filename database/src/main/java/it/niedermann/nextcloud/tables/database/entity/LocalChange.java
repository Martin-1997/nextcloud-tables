package it.niedermann.nextcloud.tables.database.entity;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.room.ColumnInfo;
import androidx.room.Entity;
import androidx.room.ForeignKey;
import androidx.room.Ignore;
import androidx.room.Index;

import java.io.Serializable;
import java.util.Objects;

/// Marks a single cell as changed on this device but not yet accepted by the server.
///
/// Only cells having a [LocalChange] are pushed. [#baseValue] is the value both sides last agreed on,
/// which allows to tell a local change from a change which has been made on the server in the meantime.
@Entity(
        primaryKeys = {"rowId", "columnId"},
        foreignKeys = {
                @ForeignKey(
                        entity = Row.class,
                        parentColumns = "id",
                        childColumns = "rowId",
                        onDelete = ForeignKey.CASCADE
                ),
                @ForeignKey(
                        entity = Column.class,
                        parentColumns = "id",
                        childColumns = "columnId",
                        onDelete = ForeignKey.CASCADE
                )
        },
        indices = {
                @Index(value = "columnId"),
        }
)
public class LocalChange implements Serializable {

    private long rowId;
    private long columnId;

    /// Comparable representation of the value before it has been changed locally
    @Nullable
    private String baseValue;

    /// `false` if the cell has been edited before the app started to track changes.
    /// In this case it is unknown whether a different value on the server is newer.
    @ColumnInfo(defaultValue = "1")
    private boolean baseKnown = true;

    /// Increases with each local edit. Used to recognize edits that happen while a push is running.
    @ColumnInfo(defaultValue = "1")
    private long revision = 1;

    /// The same cell has been changed on the server, too. Won't be pushed until the user decided.
    @ColumnInfo(defaultValue = "0")
    private boolean conflict;

    /// JSON value as sent by the server, only relevant if [#conflict] is `true`
    @Nullable
    private String serverValue;

    /// The whole row no longer exists on the server. Won't be pushed until the user decided.
    @ColumnInfo(defaultValue = "0")
    private boolean rowDeletedOnServer;

    public LocalChange() {
        // Default constructor
    }

    @Ignore
    public LocalChange(long rowId, long columnId, @Nullable String baseValue) {
        this.rowId = rowId;
        this.columnId = columnId;
        this.baseValue = baseValue;
    }

    public long getRowId() {
        return rowId;
    }

    public void setRowId(long rowId) {
        this.rowId = rowId;
    }

    public long getColumnId() {
        return columnId;
    }

    public void setColumnId(long columnId) {
        this.columnId = columnId;
    }

    @Nullable
    public String getBaseValue() {
        return baseValue;
    }

    public void setBaseValue(@Nullable String baseValue) {
        this.baseValue = baseValue;
    }

    public boolean isBaseKnown() {
        return baseKnown;
    }

    public void setBaseKnown(boolean baseKnown) {
        this.baseKnown = baseKnown;
    }

    public long getRevision() {
        return revision;
    }

    public void setRevision(long revision) {
        this.revision = revision;
    }

    public boolean isConflict() {
        return conflict;
    }

    public void setConflict(boolean conflict) {
        this.conflict = conflict;
    }

    @Nullable
    public String getServerValue() {
        return serverValue;
    }

    public void setServerValue(@Nullable String serverValue) {
        this.serverValue = serverValue;
    }

    public boolean isRowDeletedOnServer() {
        return rowDeletedOnServer;
    }

    public void setRowDeletedOnServer(boolean rowDeletedOnServer) {
        this.rowDeletedOnServer = rowDeletedOnServer;
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (o == null || getClass() != o.getClass()) return false;
        final LocalChange that = (LocalChange) o;
        return rowId == that.rowId && columnId == that.columnId && baseKnown == that.baseKnown && revision == that.revision && conflict == that.conflict && rowDeletedOnServer == that.rowDeletedOnServer && Objects.equals(baseValue, that.baseValue) && Objects.equals(serverValue, that.serverValue);
    }

    @Override
    public int hashCode() {
        return Objects.hash(rowId, columnId, baseValue, baseKnown, revision, conflict, serverValue, rowDeletedOnServer);
    }

    /// Does not contain any cell values, because it might end up in logs
    @NonNull
    @Override
    public String toString() {
        return "LocalChange{" +
                "rowId=" + rowId +
                ", columnId=" + columnId +
                ", revision=" + revision +
                ", conflict=" + conflict +
                ", rowDeletedOnServer=" + rowDeletedOnServer +
                '}';
    }
}
