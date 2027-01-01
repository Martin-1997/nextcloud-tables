package it.niedermann.nextcloud.tables.remote.tablesV1.model;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import com.google.gson.Gson;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;

import org.junit.Test;

import it.niedermann.nextcloud.tables.remote.tablesV1.TablesV1ApiProvider;

public class ColumnRequestV1DtoTest {

    private final Gson gson = TablesV1ApiProvider.createGsonBuilder().create();

    @Test
    public void unsupportedPropertiesAreKept() {
        final var request = request("{\"title\":\"old\",\"textUnique\":true,\"customSettings\":{\"width\":200}}");

        assertEquals("new", request.get("title").getAsString());
        assertEquals(1, request.get("textUnique").getAsInt());
        assertEquals(200, request.getAsJsonObject("customSettings").get("width").getAsInt());
    }

    @Test
    public void missingPropertiesAreNotSent() {
        final var request = request("{\"textUnique\":null}");

        assertFalse(request.has("textUnique"));
        assertFalse(request.has("customSettings"));
        assertTrue(request.has("title"));
    }

    private JsonObject request(String remoteColumn) {
        return gson.toJsonTree(gson.fromJson("{\"title\":\"new\"}", ColumnRequestV1Dto.class)
                .withUnsupportedProperties(JsonParser.parseString(remoteColumn).getAsJsonObject())).getAsJsonObject();
    }
}
