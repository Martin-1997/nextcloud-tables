package it.niedermann.nextcloud.tables.repository.sync.mapper.shared.type.usergroup;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;

import com.google.gson.JsonParser;

import org.junit.Test;

import it.niedermann.nextcloud.tables.database.entity.Column;
import it.niedermann.nextcloud.tables.database.model.EDataType;
import it.niedermann.nextcloud.tables.database.model.EUserGroupType;
import it.niedermann.nextcloud.tables.database.model.FullColumn;
import it.niedermann.nextcloud.tables.database.model.TablesVersion;

public class UserGroupDataV1MapperTest {

    private static final TablesVersion VERSION = new TablesVersion("2.5.0", 2, 5, 0);

    /// Response of Tables 2.5.0
    @Test
    public void keepsDisplayNames() {
        final var column = new Column();
        column.setAccountId(1);
        column.setDataType(EDataType.USERGROUP);
        final var fullColumn = new FullColumn();
        fullColumn.setColumn(column);

        final var mapper = new UserGroupDataV1Mapper();
        final var fullData = mapper.toFullData(1, JsonParser.parseString("""
                [{"id":"bob","type":0,"displayName":"Bob"},{"id":"admin","type":1},{"id":"abc","type":2,"displayName":null}]
                """), fullColumn, VERSION);

        final var userGroups = fullData.getUserGroups();
        assertEquals(3, userGroups.size());
        assertEquals("Bob", userGroups.get(0).getDisplayName());
        assertEquals(EUserGroupType.GROUP, userGroups.get(1).getType());
        assertNull(userGroups.get(1).getDisplayName());
        assertEquals(EUserGroupType.TEAM, userGroups.get(2).getType());

        assertEquals(
                "[{\"id\":\"bob\",\"type\":0},{\"id\":\"admin\",\"type\":1},{\"id\":\"abc\",\"type\":2}]",
                mapper.toRemoteValue(fullData, EDataType.USERGROUP, VERSION).toString());
    }
}
