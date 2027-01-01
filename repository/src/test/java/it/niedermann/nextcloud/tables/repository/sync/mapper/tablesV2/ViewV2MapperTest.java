package it.niedermann.nextcloud.tables.repository.sync.mapper.tablesV2;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import com.google.gson.Gson;
import com.google.gson.JsonParser;

import org.junit.Test;

import java.util.List;

import it.niedermann.nextcloud.tables.database.model.SortRule;
import it.niedermann.nextcloud.tables.database.model.ViewColumn;
import it.niedermann.nextcloud.tables.remote.tablesV2.model.ViewV2Dto;

public class ViewV2MapperTest {

    private final ViewV2Mapper mapper = new ViewV2Mapper();

    @Test
    public void keepsAllSettings() {
        final var view = mapper.toEntity(parse("""
                {"id": 5, "tableId": 3, "title": "View", "emoji": "👀", "favorite": true, "isShared": true,
                 "onSharePermissions": {"read": true, "create": false, "update": true, "delete": false, "manage": false},
                 "columns": [2, 1],
                 "columnSettings": [{"columnId": 1, "order": 1, "readonly": true, "mandatory": false}, {"columnId": 2, "order": 0, "readonly": false, "mandatory": true}],
                 "sort": [{"columnId": 1, "mode": "DESC"}],
                 "filter": [[{"columnId": 1, "operator": "from-the-future", "value": "x"}]]}
                """));

        assertEquals(Long.valueOf(5), view.getRemoteId());
        assertTrue(view.isFavorite());
        assertTrue(view.hasUpdatePermission());
        assertFalse(view.hasCreatePermission());
        assertEquals(List.of(new ViewColumn(2, false, true), new ViewColumn(1, true, false)), view.getColumns());
        assertEquals(List.of(new SortRule(1, true)), view.getSort());

        assertEquals(JsonParser.parseString("""
                {"title": "View", "emoji": "👀",
                 "columnSettings": [{"columnId": 2, "order": 0, "readonly": false, "mandatory": true}, {"columnId": 1, "order": 1, "readonly": true, "mandatory": false}],
                 "sort": [{"columnId": 1, "mode": "DESC"}],
                 "filter": [[{"columnId": 1, "operator": "from-the-future", "value": "x"}]]}
                """), mapper.toUpdateRequest(view).data());
    }

    @Test
    public void olderServersOnlySendColumnIds() {
        final var view = mapper.toEntity(parse("{\"id\": 5, \"tableId\": 3, \"columns\": [2, 1]}"));

        assertEquals(List.of(new ViewColumn(2), new ViewColumn(1)), view.getColumns());
        assertEquals("", view.getTitle());
        assertNull(view.getFilter());
        assertFalse(mapper.toUpdateRequest(view).data().has("filter"));
    }

    @Test
    public void layoutIsOnlySentToServersSupportingIt() {
        final var view = mapper.toEntity(parse("{\"id\": 5, \"layout\": \"gallery\", \"viewSettings\": {\"cardBackgroundSource\": 3, \"cardTitleSource\": null}}"));
        final var data = mapper.toUpdateRequest(view).data();
        assertEquals("gallery", data.get("layout").getAsString());
        assertEquals(JsonParser.parseString("{\"cardBackgroundSource\": 3, \"cardTitleSource\": null}"), data.get("viewSettings"));

        final var unsupported = mapper.toUpdateRequest(mapper.toEntity(parse("{\"id\": 5}"))).data();
        assertFalse(unsupported.has("layout"));
        assertFalse(unsupported.has("viewSettings"));
    }

    private static ViewV2Dto parse(String json) {
        return new Gson().fromJson(json, ViewV2Dto.class);
    }
}
