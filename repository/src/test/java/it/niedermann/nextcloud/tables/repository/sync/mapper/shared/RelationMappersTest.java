package it.niedermann.nextcloud.tables.repository.sync.mapper.shared;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;

import com.google.gson.JsonElement;
import com.google.gson.JsonNull;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;

import org.junit.Test;

import java.util.List;

import it.niedermann.nextcloud.tables.database.entity.Column;
import it.niedermann.nextcloud.tables.database.entity.RelationOption;
import it.niedermann.nextcloud.tables.database.entity.attributes.RelationAttributes;
import it.niedermann.nextcloud.tables.database.model.EDataType;
import it.niedermann.nextcloud.tables.database.model.FullColumn;
import it.niedermann.nextcloud.tables.database.model.TablesVersion;
import it.niedermann.nextcloud.tables.repository.sync.mapper.shared.type.relation.RelationDataV1Mapper;
import it.niedermann.nextcloud.tables.repository.sync.mapper.tablesV1.ColumnRequestV1Mapper;

public class RelationMappersTest {

    @Test
    public void settings() {
        final var attributes = new RelationAttributes("table", 37L, 84L);
        final var json = JsonParser.parseString("{\"relationType\":\"table\",\"targetId\":37,\"labelColumn\":84}");

        assertEquals(json, RelationSettingsMapper.toCustomSettings(attributes));
        assertEquals(attributes, RelationSettingsMapper.toAttributes(json));
        assertEquals(attributes, RelationSettingsMapper.toAttributes(JsonParser.parseString("{\"relationType\":\"table\",\"targetId\":\"37\",\"labelColumn\":\"84\"}")));
        assertEquals(new RelationAttributes(), RelationSettingsMapper.toAttributes(JsonParser.parseString("[]")));
        assertEquals(new RelationAttributes(), RelationSettingsMapper.toAttributes(null));
    }

    @Test
    public void options() {
        final var json = JsonParser.parseString("""
                {"5": {"12": {"id": 12, "label": "Bob"}, "3": {"id": 3, "label": null}, "4": {"id": 4, "label": 42}}, "6": []}
                """);

        assertEquals(List.of(
                new RelationOption(1, 3, null),
                new RelationOption(1, 4, "42"),
                new RelationOption(1, 12, "Bob")
        ), RelationOptionsMapper.toOptions(json, 1, 5));
        assertEquals(List.of(), RelationOptionsMapper.toOptions(json, 1, 6));
        assertEquals(List.of(), RelationOptionsMapper.toOptions(json, 1, 7));
        assertEquals(List.of(), RelationOptionsMapper.toOptions(JsonParser.parseString("[]"), 1, 5));
    }

    @Test
    public void values() {
        assertEquals(Long.valueOf(7), toEntity(JsonParser.parseString("7")));
        assertEquals(Long.valueOf(7), toEntity(JsonParser.parseString("\"7\"")));
        assertNull(toEntity(JsonParser.parseString("\"\"")));
        assertNull(toEntity(JsonNull.INSTANCE));
    }

    private Long toEntity(JsonElement json) {
        final var column = new Column();
        column.setDataType(EDataType.RELATION);
        final var mapper = new RelationDataV1Mapper();
        final var fullData = mapper.toFullData(1, json, new FullColumn(column), TablesVersion.V_2_2_1);
        final var value = fullData.getData().getValue().getRelationRowRemoteId();
        assertEquals(value == null ? JsonNull.INSTANCE : JsonParser.parseString("7"), mapper.toRemoteValue(fullData, EDataType.RELATION, TablesVersion.V_2_2_1));
        return value;
    }

    /// For example the width of the column and the user who chose the target must be kept
    @Test
    public void unknownSettingsAreKept() {
        final var column = new Column();
        column.setDataType(EDataType.RELATION);
        column.setRelationAttributes(new RelationAttributes("table", 37L, 85L));
        final var remote = new JsonObject();
        remote.add("customSettings", JsonParser.parseString("{\"width\":100,\"relationType\":\"table\",\"targetId\":37,\"labelColumn\":84,\"targetSetBy\":\"alice\"}"));

        assertEquals(
                JsonParser.parseString("{\"width\":100,\"relationType\":\"table\",\"targetId\":37,\"labelColumn\":85,\"targetSetBy\":\"alice\"}"),
                new ColumnRequestV1Mapper().apply(new FullColumn(column)).withUnsupportedProperties(remote).customSettings());
    }
}
