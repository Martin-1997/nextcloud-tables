package it.niedermann.nextcloud.tables.features.application;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

import it.niedermann.nextcloud.tables.database.entity.TablesApplication;
import it.niedermann.nextcloud.tables.database.model.ApplicationNode;

/// Application which is currently edited
public class ApplicationDraft {

    private final TablesApplication application;
    private final List<ApplicationNode> nodes;
    private String iconName;

    public ApplicationDraft(@Nullable TablesApplication application) {
        this.application = application == null ? new TablesApplication() : application;
        this.nodes = new ArrayList<>(this.application.getNodes());
        this.iconName = application == null ? ApplicationIcon.DEFAULT : application.getIconName();
    }

    @NonNull
    public String getIconName() {
        return iconName;
    }

    public void setIconName(@NonNull String iconName) {
        this.iconName = iconName;
    }

    @NonNull
    public List<ApplicationNode> getNodes() {
        return Collections.unmodifiableList(nodes);
    }

    public void add(@NonNull ApplicationNode node) {
        if (nodes.stream().noneMatch(node::isSameNode)) {
            nodes.add(node);
        }
    }

    public void remove(int position) {
        nodes.remove(position);
    }

    public void move(int from, int to) {
        nodes.add(to, nodes.remove(from));
    }

    /// Reading is always allowed
    public void setPermissions(int position, int permissions) {
        final var node = nodes.get(position);
        nodes.set(position, new ApplicationNode(node.remoteId(), node.isView(), permissions | ApplicationNode.PERMISSION_READ));
    }

    /// @return items which can be added
    @NonNull
    public List<ApplicationItem> getAvailableItems(@NonNull List<ApplicationItem> items) {
        return items.stream()
                .filter(ApplicationItem::managePermission)
                .filter(item -> nodes.stream().noneMatch(item.node()::isSameNode))
                .toList();
    }

    @NonNull
    public TablesApplication build(@NonNull String name, @NonNull String description) {
        final var result = new TablesApplication(application);
        result.setName(name.trim());
        result.setDescription(description.trim());
        result.setIconName(iconName);
        result.setNodes(List.copyOf(nodes));
        return result;
    }
}
