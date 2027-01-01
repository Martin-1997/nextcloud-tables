package it.niedermann.nextcloud.tables.remote.tablesV1.adapter;

import static org.junit.Assert.assertEquals;

import com.google.gson.JsonNull;
import com.google.gson.JsonParser;

import org.junit.Test;

import java.util.Map;
import java.util.TreeMap;

import it.niedermann.nextcloud.tables.remote.tablesV1.TablesV1ApiProvider;
import it.niedermann.nextcloud.tables.remote.tablesV1.model.UpdateRowRequestV1Dto;

public class UpdateRowRequestV1AdapterTest {

    @Test
    public void clearedCellsAreSent() {
        final var gson = TablesV1ApiProvider.createGsonBuilder().create();
        final var dto = new UpdateRowRequestV1Dto(null, new TreeMap<>(Map.of(
                1L, JsonNull.INSTANCE,
                2L, JsonParser.parseString("[1,2]"),
                3L, JsonParser.parseString("\"foo\""))));

        assertEquals("{\"data\":{\"1\":null,\"2\":[1,2],\"3\":\"foo\"}}", gson.toJson(dto));
    }

    @Test
    public void viewIsSentIfItGrantsThePermission() {
        final var gson = TablesV1ApiProvider.createGsonBuilder().create();
        final var json = gson.toJsonTree(new UpdateRowRequestV1Dto(7L, Map.of(1L, JsonNull.INSTANCE))).getAsJsonObject();

        assertEquals(7, json.get("viewId").getAsInt());
    }
}
