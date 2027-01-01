package it.niedermann.nextcloud.tables.remote;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import androidx.annotation.NonNull;

import com.google.gson.Gson;
import com.google.gson.reflect.TypeToken;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;

import java.time.Instant;
import java.util.List;

import it.niedermann.nextcloud.tables.remote.ocs.OcsApiProvider;
import it.niedermann.nextcloud.tables.remote.ocs.model.CapabilitiesResponse;
import it.niedermann.nextcloud.tables.remote.tablesV1.TablesV1ApiProvider;
import it.niedermann.nextcloud.tables.remote.tablesV1.model.FetchRowResponseV1Dto;
import it.niedermann.nextcloud.tables.remote.tablesV2.TablesV2ApiProvider;
import it.niedermann.nextcloud.tables.remote.tablesV2.model.ColumnV2Dto;
import it.niedermann.nextcloud.tables.remote.tablesV2.model.InitV2Dto;
import it.niedermann.nextcloud.tables.remote.tablesV2.model.TableV2Dto;

/// Responses have been recorded with Nextcloud 35 and Tables 2.5.0.
/// Responses of older versions are the same without the properties which did not exist yet.
@RunWith(RobolectricTestRunner.class)
public class ServerResponsesTest {

    private final Gson v1 = TablesV1ApiProvider.createGsonBuilder().create();
    private final Gson v2 = TablesV2ApiProvider.createGsonBuilder().create();

    @Test
    public void capabilities() {
        final var capabilities = OcsApiProvider.createGsonBuilder().create().fromJson("""
                {
                  "version":{"major":35,"minor":0,"micro":4,"string":"35.0.4","edition":"","extendedSupport":false},
                  "capabilities":{
                    "tables":{"enabled":true,"version":"2.5.0","apiVersions":["1.0","2.0","2.1"],"features":["favorite","archive"],"isCirclesEnabled":true,"column_types":["text-line"]},
                    "theming":{"color":"#00679e","color-text":"#ffffff"}
                  }
                }""", CapabilitiesResponse.class);

        assertTrue(capabilities.capabilities().tables().enabled());
        assertEquals("2.5.0", capabilities.capabilities().tables().version());
        assertNull("The Activity app is not installed", capabilities.capabilities().activity());
    }

    @Test
    public void table() {
        final var table = v2.fromJson("""
                {"id":221,"uuid":"01a2d0d1-8a6c-726f-b7be-9fc8bfcf07c7","title":"Welcome to Nextcloud Tables!","emoji":"🚀","ownership":"carol","ownerDisplayName":"carol",
                "createdBy":"carol","createdAt":"2027-01-01 10:35:23","lastEditBy":"carol","lastEditAt":"2027-01-01 10:35:23","archived":false,"isShared":true,"favorite":true,
                "onSharePermissions":{"read":true,"create":false,"update":false,"delete":false,"manage":false},"hasShares":false,"rowsCount":7,"columnsCount":4,"description":"",
                "columnOrder":[{"columnId":523,"order":0},{"columnId":520,"order":1}],"sort":[{"columnId":520,"mode":"ASC"}],"isFederated":false}""", TableV2Dto.class);

        assertEquals(Long.valueOf(221), table.remoteId());
        assertEquals("🚀", table.emoji());
        assertEquals(Instant.parse("2027-01-01T10:35:23Z"), table.createdAt());
        assertEquals(Boolean.TRUE, table.favorite());
        assertNotNull(table.onSharePermissions());
        assertEquals(Boolean.TRUE, table.onSharePermissions().read());
        assertEquals(Boolean.FALSE, table.onSharePermissions().create());
        assertNotNull(table.columnOrder());
        assertEquals(2, table.columnOrder().size());
        assertNotNull(table.sort());
        assertEquals(1, table.sort().size());
    }

    @Test
    public void tableOfOlderVersion() {
        final var table = v2.fromJson("{\"id\":1,\"title\":\"Old\",\"emoji\":\"\",\"ownership\":\"carol\",\"isShared\":false,\"onSharePermissions\":null}", TableV2Dto.class);

        assertEquals("Old", table.title());
        assertNull(table.onSharePermissions());
        assertNull(table.columnOrder());
        assertNull(table.sort());
        assertNull(table.createdAt());
    }

    @Test
    public void columns() {
        final List<ColumnV2Dto> columns = v2.fromJson("""
                [
                  {"id":520,"tableId":221,"title":"What","createdAt":"2027-01-01 10:35:23","type":"text","subtype":"line","mandatory":false,"description":"",
                  "numberDefault":null,"numberMin":null,"numberMax":null,"numberDecimals":0,"numberPrefix":"","numberSuffix":"","textDefault":null,"textAllowedPattern":null,
                  "textMaxLength":null,"textUnique":false,"selectionOptions":[],"selectionDefault":"null","datetimeDefault":null,"usergroupDefault":[],"usergroupMultipleItems":false,
                  "usergroupSelectUsers":false,"usergroupSelectGroups":false,"usergroupSelectTeams":false,"showUserStatus":false,"customSettings":[]},
                  {"id":524,"title":"Shop","type":"selection","subtype":"multi","mandatory":true,"selectionOptions":[{"id":0,"label":"Market"},{"id":1,"label":"Bakery"}],"selectionDefault":"[1]","customSettings":{"width":200}},
                  {"id":525,"title":"Who","type":"usergroup","subtype":"","usergroupDefault":[{"id":"bob","type":0}],"usergroupMultipleItems":true,"usergroupSelectUsers":true}
                ]""", new TypeToken<List<ColumnV2Dto>>() {
        }.getType());

        final var text = columns.get(0);
        assertEquals("line", text.subtype());
        assertEquals(Integer.valueOf(0), text.numberDecimals());
        assertNotNull(text.customSettings());
        assertTrue("The server sends an array if there are no settings", text.customSettings().isJsonArray());

        final var selection = columns.get(1);
        assertEquals(Boolean.TRUE, selection.mandatory());
        assertNotNull(selection.selectionOptions());
        assertEquals("Bakery", selection.selectionOptions().get(1).label());

        final var userGroup = columns.get(2);
        assertNotNull(userGroup.usergroupDefault());
        assertEquals(1, userGroup.usergroupDefault().size());
        assertNull("Not known by this version", userGroup.usergroupSelectTeams());
    }

    @Test
    public void views() {
        final var init = v2.fromJson("""
                {"tables":[{"id":221,"title":"Welcome","views":[{"id":29,"tableId":221,"title":"Check yourself!","emoji":"🏁","columns":[520,521],
                "columnSettings":[{"columnId":520,"order":0,"readonly":true,"mandatory":false}],"sort":[],"isShared":false,"favorite":false,"onSharePermissions":null,
                "layout":"table","viewSettings":{"cardBackgroundSource":null,"cardTitleSource":null},"filter":[[{"columnId":523,"operator":"is-equal","value":"@unchecked"}]]}]}],"views":[]}""", InitV2Dto.class);

        assertNotNull(init.tables());
        assertNotNull(init.tables().get(0).views());
        final var view = init.tables().get(0).views().get(0);
        assertEquals(List.of(520L, 521L), view.columns());
        assertNotNull(view.columnSettings());
        assertEquals(Boolean.TRUE, view.columnSettings().get(0).readonly());
        assertNotNull(view.filter());
        assertTrue(view.filter().isJsonArray());
    }

    @Test
    public void rows() {
        final List<FetchRowResponseV1Dto> rows = v1.fromJson("""
                [{"id":260,"tableId":221,"createdBy":"carol","createdAt":"2027-01-01 10:35:23","lastEditBy":"bob","lastEditAt":"2027-01-02 11:00:00",
                "data":[{"columnId":520,"value":"Open the tables app"},{"columnId":522,"value":5},{"columnId":523,"value":"true"},{"columnId":524,"value":[1]},{"columnId":525,"value":null}],
                "dataByAlias":{"column_520":{"columnId":520,"value":"Open the tables app"}}}]""", new TypeToken<List<FetchRowResponseV1Dto>>() {
        }.getType());

        final var row = rows.get(0);
        assertEquals(Instant.parse("2027-01-02T11:00:00Z"), row.lastEditAt());
        assertNotNull(row.data());
        assertEquals(5, row.data().size());
        assertEquals(5, value(row, 1).getAsInt());
        assertTrue(value(row, 3).isJsonArray());
        final var empty = row.data().get(4).value();
        assertFalse("Empty values must not be displayed as text", empty != null && !empty.isJsonNull());
    }

    @NonNull
    private static com.google.gson.JsonElement value(@NonNull FetchRowResponseV1Dto row, int index) {
        assertNotNull(row.data());
        final var value = row.data().get(index).value();
        assertNotNull(value);
        return value;
    }
}
