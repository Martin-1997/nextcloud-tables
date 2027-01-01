package it.niedermann.nextcloud.tables.repository.scheme;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertThrows;
import static org.junit.Assert.assertTrue;

import com.google.gson.Gson;
import com.google.gson.JsonParser;

import org.junit.Test;

import java.util.List;

import it.niedermann.nextcloud.tables.remote.tablesV2.model.PreviewSchemeRequestV2Dto;
import it.niedermann.nextcloud.tables.remote.tablesV2.model.SchemeV2Dto;

public class TableSchemeTest {

    private static final String SCHEME = """
            {"title":"Tasks","emoji":null,"columns":[{"id":1,"uuid":"a","title":"Name","textDefault":null}],"views":[{"title":"Open"}]}""";
    private static final String PREVIEW = """
            {"title":{"from":"Tasks","to":"Tasks"},"emoji":{"from":null,"to":""},"description":{"from":"","to":""},
            "columns":{"addColumns":{"c":{"title":"New"}},"removeColumns":[],"modifyColumns":{"a":{"from":{"title":"Old name"},"to":{"title":"Name"}}}},
            "views":{"addViews":[],"removeViews":{"v":{"title":"Closed"}},"modifyViews":[]},
            "columnOrderChanges":{"from":[{"columnId":1,"columnUuid":"a","order":1}],"to":[{"columnUuid":"a","order":1}]},
            "sortChanges":{"from":[{"columnId":1,"columnUuid":"a","mode":"ASC"}],"to":[{"columnUuid":"a","mode":"ASC"}]}}""";

    @Test
    public void readsFiles() {
        final var scheme = TableScheme.parse(SCHEME);
        assertEquals("Tasks", scheme.getTitle());
        assertEquals(List.of("Name"), scheme.getColumns());
        assertEquals(List.of("Open"), scheme.getViews());
        assertEquals("Required by the server", "", scheme.json().get("emoji").getAsString());
        assertTrue(scheme.json().getAsJsonArray("sort").isEmpty());
        assertEquals(scheme, TableScheme.parse(scheme.toFileContent()));
    }

    @Test
    public void rejectsOtherFiles() {
        for (final var content : List.of("", "abc", "[]", "{}", "{\"title\":\"a\"}", "{\"title\":null,\"columns\":[]}", "{\"title\":\"a\",\"columns\":[1]}", "{\"title\":\"a\",\"columns\":{}}")) {
            assertThrows(content, TableScheme.InvalidSchemeException.class, () -> TableScheme.parse(content));
        }
    }

    @Test
    public void describesChanges() {
        final var changes = SchemeChanges.of(TableScheme.parse(SCHEME), JsonParser.parseString(PREVIEW).getAsJsonObject());
        assertEquals(List.of("New"), changes.addedColumns());
        assertEquals("Users know the previous title", List.of("Old name"), changes.modifiedColumns());
        assertEquals(List.of(), changes.removedColumns());
        assertEquals(List.of("Closed"), changes.removedViews());
        assertFalse("No emoji is the same as an empty one", changes.properties());
        assertFalse(changes.arrangement());
        assertFalse(changes.isEmpty());

        assertEquals("New", changes.request().getAsJsonObject("columns").getAsJsonObject("addColumns").getAsJsonObject("c").get("title").getAsString());
        assertTrue("Must not sort by every column", changes.request().getAsJsonArray("sort").isEmpty());
    }

    @Test
    public void sendsNullValues() {
        final var request = new PreviewSchemeRequestV2Dto(new SchemeV2Dto(TableScheme.parse(SCHEME).json()));
        assertTrue("Would be considered as change otherwise", new Gson().toJson(request).contains("\"textDefault\":null"));
    }
}
