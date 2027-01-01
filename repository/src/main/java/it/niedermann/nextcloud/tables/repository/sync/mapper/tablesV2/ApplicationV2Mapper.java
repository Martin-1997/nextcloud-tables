package it.niedermann.nextcloud.tables.repository.sync.mapper.tablesV2;

import androidx.annotation.NonNull;

import java.util.Comparator;
import java.util.HashMap;
import java.util.Map;
import java.util.Optional;
import java.util.stream.IntStream;

import it.niedermann.nextcloud.tables.database.entity.TablesApplication;
import it.niedermann.nextcloud.tables.database.model.ApplicationNode;
import it.niedermann.nextcloud.tables.remote.tablesV2.model.ContextRequestV2Dto;
import it.niedermann.nextcloud.tables.remote.tablesV2.model.ContextV2Dto;
import it.niedermann.nextcloud.tables.remote.tablesV2.model.ENodeTypeV2Dto;

public class ApplicationV2Mapper {

    /// @return without local IDs
    @NonNull
    public TablesApplication toEntity(@NonNull ContextV2Dto dto) {
        final var orders = new HashMap<Long, Integer>();
        Optional.ofNullable(dto.pages()).orElse(Map.of()).values().stream()
                .flatMap(page -> Optional.ofNullable(page.content()).orElse(Map.of()).values().stream())
                .forEach(content -> orders.merge(content.nodeRelationId(), content.order(), Math::min));

        final var application = new TablesApplication();
        application.setRemoteId(dto.remoteId());
        application.setName(Optional.ofNullable(dto.name()).orElse(""));
        application.setIconName(Optional.ofNullable(dto.iconName()).orElse(""));
        application.setDescription(Optional.ofNullable(dto.description()).orElse(""));
        application.setOwner(dto.owner());
        application.setNodes(Optional.ofNullable(dto.nodes()).orElse(Map.of()).values().stream()
                .filter(node -> node.nodeType() == ENodeTypeV2Dto.TABLE.id || node.nodeType() == ENodeTypeV2Dto.VIEW.id)
                .sorted(Comparator
                        .comparingInt((ContextV2Dto.ContextNodeV2Dto node) -> orders.getOrDefault(node.id(), Integer.MAX_VALUE))
                        .thenComparingLong(ContextV2Dto.ContextNodeV2Dto::id))
                .map(node -> new ApplicationNode(node.nodeId(), node.nodeType() == ENodeTypeV2Dto.VIEW.id, node.permissions()))
                .toList());
        return application;
    }

    @NonNull
    public ContextRequestV2Dto toRequest(@NonNull TablesApplication application) {
        final var nodes = application.getNodes();
        return new ContextRequestV2Dto(
                application.getName(),
                application.getIconName(),
                application.getDescription(),
                IntStream.range(0, nodes.size())
                        .mapToObj(i -> new ContextRequestV2Dto.NodeV2Dto(
                                nodes.get(i).remoteId(),
                                nodes.get(i).isView() ? ENodeTypeV2Dto.VIEW.id : ENodeTypeV2Dto.TABLE.id,
                                nodes.get(i).permissions(),
                                (i + 1) * 10))
                        .toList());
    }
}
