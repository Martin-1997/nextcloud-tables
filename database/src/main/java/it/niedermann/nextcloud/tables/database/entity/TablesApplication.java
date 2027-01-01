package it.niedermann.nextcloud.tables.database.entity;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.room.ColumnInfo;
import androidx.room.Entity;
import androidx.room.ForeignKey;
import androidx.room.Ignore;

import java.io.Serializable;
import java.util.List;
import java.util.Objects;

import it.niedermann.nextcloud.tables.database.model.ApplicationNode;

/// Combines several tables and views. The server calls this a context.
///
/// Only changed by the server: Edits require a connection and are fetched with the next synchronization.
@Entity(
        inheritSuperIndices = true,
        foreignKeys = {
                @ForeignKey(
                        entity = Account.class,
                        parentColumns = "id",
                        childColumns = "accountId",
                        onDelete = ForeignKey.CASCADE
                )
        }
)
public class TablesApplication extends AbstractRemoteEntity implements Serializable {

    @NonNull
    @ColumnInfo(defaultValue = "")
    private String name = "";

    /// Name of an icon from https://pictogrammers.com/library/mdi/
    @NonNull
    @ColumnInfo(defaultValue = "")
    private String iconName = "";

    @NonNull
    @ColumnInfo(defaultValue = "")
    private String description = "";

    /// ID of the user who owns the application
    @Nullable
    private String owner;

    /// In the order in which they are displayed
    @NonNull
    @ColumnInfo(defaultValue = "[]")
    private List<ApplicationNode> nodes = List.of();

    public TablesApplication() {
        // Default constructor
    }

    @Ignore
    public TablesApplication(@NonNull TablesApplication application) {
        super(application);
        this.name = application.getName();
        this.iconName = application.getIconName();
        this.description = application.getDescription();
        this.owner = application.getOwner();
        this.nodes = application.getNodes();
    }

    /// Nobody else is able to change, share, transfer or delete an application
    public boolean isOwnedBy(@NonNull Account account) {
        return owner != null && owner.equals(account.getUserName());
    }

    @NonNull
    public String getName() {
        return name;
    }

    public void setName(@NonNull String name) {
        this.name = name;
    }

    @NonNull
    public String getIconName() {
        return iconName;
    }

    public void setIconName(@NonNull String iconName) {
        this.iconName = iconName;
    }

    @NonNull
    public String getDescription() {
        return description;
    }

    public void setDescription(@NonNull String description) {
        this.description = description;
    }

    @Nullable
    public String getOwner() {
        return owner;
    }

    public void setOwner(@Nullable String owner) {
        this.owner = owner;
    }

    @NonNull
    public List<ApplicationNode> getNodes() {
        return nodes;
    }

    public void setNodes(@NonNull List<ApplicationNode> nodes) {
        this.nodes = nodes;
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (o == null || getClass() != o.getClass()) return false;
        if (!super.equals(o)) return false;
        final var that = (TablesApplication) o;
        return Objects.equals(name, that.name) && Objects.equals(iconName, that.iconName) && Objects.equals(description, that.description) && Objects.equals(owner, that.owner) && Objects.equals(nodes, that.nodes);
    }

    @Override
    public int hashCode() {
        return Objects.hash(super.hashCode(), name, iconName, description, owner, nodes);
    }

    @NonNull
    @Override
    public String toString() {
        return name;
    }
}
