package it.niedermann.nextcloud.tables.repository.sync.mapper.tablesV2;

import org.mapstruct.InheritInverseConfiguration;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;
import org.mapstruct.factory.Mappers;

import java.util.Comparator;
import java.util.List;
import java.util.stream.IntStream;

import it.niedermann.nextcloud.tables.database.entity.Table;
import it.niedermann.nextcloud.tables.database.model.SortRule;
import it.niedermann.nextcloud.tables.remote.tablesV2.model.ColumnOrderV2Dto;
import it.niedermann.nextcloud.tables.remote.tablesV2.model.SortRuleV2Dto;
import it.niedermann.nextcloud.tables.remote.tablesV2.model.TableV2Dto;
import it.niedermann.nextcloud.tables.repository.sync.mapper.RemoteMapper;

@Mapper(uses = OnSharePermissionV2Mapper.class)
public interface TableV2Mapper extends RemoteMapper<TableV2Dto, Table> {

    TableV2Mapper INSTANCE = Mappers.getMapper(TableV2Mapper.class);

    @Mapping(source = "shared", target = "isShared")
    @Mapping(source = "onSharePermission", target = "onSharePermissions")
    @Override
    TableV2Dto toDto(Table entity);

    @Mapping(target = "id", ignore = true)
    @Mapping(target = "accountId", ignore = true)
    @Mapping(target = "status", ignore = true)
    @Mapping(target = "ETag", ignore = true)
    @Mapping(target = "synchronizationContext", ignore = true)
    @Mapping(target = "currentRow", ignore = true)
    @Mapping(target = "columnOrderChanged", ignore = true)
    @Mapping(target = "viewOnly", ignore = true)
    @InheritInverseConfiguration
    @Override
    Table toEntity(TableV2Dto dto);

    default List<Long> toColumnOrder(List<ColumnOrderV2Dto> columnOrder) {
        return columnOrder == null ? null : columnOrder.stream()
                .sorted(Comparator.comparingInt(ColumnOrderV2Dto::order))
                .map(ColumnOrderV2Dto::columnId)
                .toList();
    }

    default List<ColumnOrderV2Dto> toColumnOrderDto(List<Long> columnOrder) {
        return columnOrder == null ? null : IntStream.range(0, columnOrder.size())
                .mapToObj(position -> new ColumnOrderV2Dto(columnOrder.get(position), position))
                .toList();
    }

    default List<SortRule> toSortRules(List<SortRuleV2Dto> sort) {
        return sort == null ? null : sort.stream()
                .map(rule -> new SortRule(rule.columnId(), SortRuleV2Dto.MODE_DESC.equals(rule.mode())))
                .toList();
    }

    default List<SortRuleV2Dto> toSortRuleDtos(List<SortRule> sort) {
        return sort == null ? null : sort.stream()
                .map(rule -> new SortRuleV2Dto(rule.columnRemoteId(), rule.descending() ? SortRuleV2Dto.MODE_DESC : SortRuleV2Dto.MODE_ASC))
                .toList();
    }
}
