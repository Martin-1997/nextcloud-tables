package it.niedermann.nextcloud.tables.remote.tablesV2.adapter;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import com.google.gson.JsonObject;

import org.junit.Test;

import it.niedermann.nextcloud.tables.remote.tablesV2.TablesV2ApiProvider;
import it.niedermann.nextcloud.tables.remote.tablesV2.model.ColumnV2Dto;
import it.niedermann.nextcloud.tables.remote.tablesV2.model.columns.CreateUserGroupColumnV2Dto;

public class UserGroupV2ListAdapterTest {

    @Test
    public void defaultUserGroupsAreSentAsString() {
        final var json = createRequest("{\"title\":\"foo\",\"usergroupDefault\":[{\"id\":\"bob\",\"key\":\"Bob\",\"type\":0}],\"showUserStatus\":true}");

        assertEquals("[{\"id\":\"bob\",\"key\":\"Bob\",\"type\":0}]", json.get("usergroupDefault").getAsString());
        assertTrue(json.get("showUserStatus").getAsBoolean());
    }

    @Test
    public void missingDefaultIsSentAsEmptyListString() {
        assertEquals("[]", createRequest("{\"title\":\"foo\"}").get("usergroupDefault").getAsString());
    }

    private JsonObject createRequest(String column) {
        final var gson = TablesV2ApiProvider.createGsonBuilder().create();
        return gson.toJsonTree(new CreateUserGroupColumnV2Dto(1L, gson.fromJson(column, ColumnV2Dto.class))).getAsJsonObject();
    }
}
