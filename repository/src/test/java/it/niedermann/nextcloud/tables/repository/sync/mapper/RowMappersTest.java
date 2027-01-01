package it.niedermann.nextcloud.tables.repository.sync.mapper;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertThrows;
import static org.junit.Assert.assertTrue;

import androidx.annotation.NonNull;

import com.google.gson.JsonElement;
import com.google.gson.JsonParser;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;

import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.ZoneId;
import java.util.List;
import java.util.Map;

import it.niedermann.nextcloud.tables.database.entity.Column;
import it.niedermann.nextcloud.tables.database.entity.SelectionOption;
import it.niedermann.nextcloud.tables.database.model.EDataType;
import it.niedermann.nextcloud.tables.database.model.EUserGroupType;
import it.niedermann.nextcloud.tables.database.model.FullColumn;
import it.niedermann.nextcloud.tables.database.model.FullData;
import it.niedermann.nextcloud.tables.database.model.TablesVersion;
import it.niedermann.nextcloud.tables.remote.shared.model.DataResponseDto;
import it.niedermann.nextcloud.tables.remote.tablesV1.model.FetchRowResponseV1Dto;
import it.niedermann.nextcloud.tables.remote.tablesV2.model.CreateRowResponseV2Dto;
import it.niedermann.nextcloud.tables.repository.sync.mapper.tablesV1.FetchAndPutRowV1Mapper;
import it.niedermann.nextcloud.tables.repository.sync.mapper.tablesV2.CreateRowResponseV2Mapper;

/// Values of each column type, from the server and back to the server
@RunWith(RobolectricTestRunner.class)
public class RowMappersTest {

    private static final TablesVersion VERSION = new TablesVersion("2.5.0", 2, 5, 0);
    private static final long COLUMN = 11L;

    private final FetchAndPutRowV1Mapper fetchMapper = new FetchAndPutRowV1Mapper();
    private final CreateRowResponseV2Mapper createMapper = new CreateRowResponseV2Mapper();

    @Test
    public void text() {
        for (final var type : List.of(EDataType.TEXT_LINE, EDataType.TEXT_RICH, EDataType.TEXT_LONG)) {
            assertEquals("Hello \"World\"", roundTrip(type, "\"Hello \\\"World\\\"\"").getData().getValue().getStringValue());
            assertEquals("", roundTrip(type, "\"\"").getData().getValue().getStringValue());
            assertNull(roundTrip(type, "null").getData().getValue().getStringValue());
        }
    }

    @Test
    public void link() {
        final var value = "{\"title\":\"Nextcloud\",\"subline\":\"Website\",\"resourceUrl\":\"https://nextcloud.com\",\"value\":\"https://nextcloud.com\",\"providerId\":\"url\"}";
        final var json = new com.google.gson.JsonPrimitive(value).toString();
        final var link = toFullData(EDataType.TEXT_LINK, json).getLinkValueWithProviderRemoteId();

        assertNotNull(link);
        assertEquals("url", link.getProviderId());
        assertEquals("Nextcloud", link.getLinkValue().getTitle());
        assertEquals("Website", link.getLinkValue().getSubline());
        assertEquals("https://nextcloud.com", link.getLinkValue().getValue().toString());
        assertEquals(JsonParser.parseString(value), JsonParser.parseString(toRemote(toFullData(EDataType.TEXT_LINK, json)).getAsString()));

        assertNull(toFullData(EDataType.TEXT_LINK, "null").getLinkValueWithProviderRemoteId());
        assertNull(toFullData(EDataType.TEXT_LINK, "\"\"").getLinkValueWithProviderRemoteId());
        assertTrue(toRemote(toFullData(EDataType.TEXT_LINK, "null")).isJsonNull());
    }

    @Test
    public void numbers() {
        assertEquals(Double.valueOf(-1.5), toFullData(EDataType.NUMBER, "-1.5").getData().getValue().getDoubleValue());
        assertEquals(-1.5, toRemote(toFullData(EDataType.NUMBER, "-1.5")).getAsDouble(), 0);
        assertEquals("80", toRemote(toFullData(EDataType.NUMBER_PROGRESS, "80")).toString());
        assertEquals("4", toRemote(toFullData(EDataType.NUMBER_STARS, "4")).toString());

        for (final var type : List.of(EDataType.NUMBER, EDataType.NUMBER_PROGRESS, EDataType.NUMBER_STARS)) {
            assertNull(roundTrip(type, "null").getData().getValue().getDoubleValue());
        }
    }

    @Test
    public void datesAndTimes() {
        assertEquals(LocalDate.of(2026, 1, 2), roundTrip(EDataType.DATETIME_DATE, "\"2026-01-02\"").getData().getValue().getDateValue());
        assertEquals(LocalTime.of(8, 5), roundTrip(EDataType.DATETIME_TIME, "\"08:05\"").getData().getValue().getTimeValue());
        assertEquals("The server does not send a time zone, so it is the one of the user",
                LocalDateTime.of(2026, 1, 2, 8, 5).atZone(ZoneId.systemDefault()).toInstant(),
                roundTrip(EDataType.DATETIME, "\"2026-01-02 08:05\"").getData().getValue().getInstantValue());
    }

    @Test
    public void emptyDatesAndTimes() {
        for (final var empty : List.of("null", "\"\"", "\"none\"")) {
            assertNull(toFullData(EDataType.DATETIME_DATE, empty).getData().getValue().getDateValue());
            assertNull(toFullData(EDataType.DATETIME_TIME, empty).getData().getValue().getTimeValue());
            assertNull(toFullData(EDataType.DATETIME, empty).getData().getValue().getInstantValue());
        }
        // The server stores both as an empty value
        assertEquals("\"\"", toRemote(toFullData(EDataType.DATETIME_DATE, "null")).toString());
        assertEquals("\"\"", toRemote(toFullData(EDataType.DATETIME_TIME, "null")).toString());
        assertEquals("null", toRemote(toFullData(EDataType.DATETIME, "null")).toString());
    }

    @Test
    public void selections() {
        assertEquals("Green", roundTrip(EDataType.SELECTION, "1").getSelectionOptions().get(0).getLabel());
        assertTrue(roundTrip(EDataType.SELECTION, "null").getSelectionOptions().isEmpty());
        assertTrue("This option has been deleted", toFullData(EDataType.SELECTION, "99").getSelectionOptions().isEmpty());

        assertEquals(List.of("Green", "Red"), roundTrip(EDataType.SELECTION_MULTI, "[1,0]").getSelectionOptions().stream().map(SelectionOption::getLabel).toList());
        assertEquals("[0]", toRemote(toFullData(EDataType.SELECTION_MULTI, "[99,0]")).toString());
        assertEquals("[]", toRemote(toFullData(EDataType.SELECTION_MULTI, "null")).toString());

        assertEquals(Boolean.TRUE, roundTrip(EDataType.SELECTION_CHECK, "\"true\"").getData().getValue().getBooleanValue());
        assertEquals(Boolean.FALSE, roundTrip(EDataType.SELECTION_CHECK, "\"false\"").getData().getValue().getBooleanValue());
        assertEquals("\"true\"", toRemote(toFullData(EDataType.SELECTION_CHECK, "true")).toString());
    }

    @Test
    public void usersAndGroups() {
        final var fullData = toFullData(EDataType.USERGROUP, "[{\"id\":\"bob\",\"type\":0,\"displayName\":\"Bob\"},{\"id\":\"staff\",\"type\":1}]");

        assertEquals(2, fullData.getUserGroups().size());
        assertEquals("Bob", fullData.getUserGroups().get(0).getDisplayName());
        assertEquals(EUserGroupType.findByRemoteId(1), fullData.getUserGroups().get(1).getType());
        assertEquals("[{\"id\":\"bob\",\"type\":0},{\"id\":\"staff\",\"type\":1}]", toRemote(fullData).toString());
    }

    @Test
    public void relation() {
        assertEquals(Long.valueOf(42), roundTrip(EDataType.RELATION, "42").getData().getValue().getRelationRowRemoteId());
        assertNull(roundTrip(EDataType.RELATION, "null").getData().getValue().getRelationRowRemoteId());
    }

    @Test
    public void unknownTypesAreNotSent() {
        final var fullData = toFullData(EDataType.UNKNOWN, "{\"foo\":1}");
        assertEquals("{\"foo\":1}", fullData.getData().getValue().getStringValue());
        assertTrue(createMapper.toCreateRowV2Dto(VERSION, List.of(fullData)).data().isEmpty());
    }

    @Test
    public void rowProperties() {
        final var created = Instant.parse("2026-01-02T08:05:00Z");
        final var edited = Instant.parse("2026-02-03T09:06:00Z");

        final var fetched = fetchMapper.toEntity(5, new FetchRowResponseV1Dto(100L, "alice", created, "bob", edited, null), Map.of(), Map.of(), VERSION);
        final var createdRow = createMapper.toEntity(5, new CreateRowResponseV2Dto(100L, "alice", created, "bob", edited, null), Map.of(), VERSION);

        for (final var fullRow : List.of(fetched, createdRow)) {
            assertTrue(fullRow.getFullData().isEmpty());
            final var row = fullRow.getRow();
            assertEquals(5, row.getAccountId());
            assertEquals(Long.valueOf(100), row.getRemoteId());
            assertEquals("alice", row.getCreatedBy());
            assertEquals(created, row.getCreatedAt());
            assertEquals("bob", row.getLastEditBy());
            assertEquals(edited, row.getLastEditAt());
        }
    }

    @Test
    public void invalidValuesAreReportedWithoutTheirContent() {
        final var exception = assertThrows(RuntimeException.class, () -> toFullData(EDataType.DATETIME_DATE, "\"secret\""));
        assertTrue(String.valueOf(exception.getMessage()), !String.valueOf(exception.getMessage()).contains("secret"));
    }

    /// Ensures that the server gets exactly the same value back
    @NonNull
    private FullData roundTrip(@NonNull EDataType type, @NonNull String json) {
        final var fullData = toFullData(type, json);
        final var expected = switch (type) {
            case DATETIME_DATE, DATETIME_TIME -> json.equals("null") ? "\"\"" : json;
            default -> json;
        };
        assertEquals(type.toString(), expected, toRemote(fullData).toString());
        return fullData;
    }

    /// Both mappers must come to the same result
    @NonNull
    private FullData toFullData(@NonNull EDataType type, @NonNull String json) {
        final var column = new Column();
        column.setId(1);
        column.setRemoteId(COLUMN);
        column.setDataType(type);
        final var fullColumn = new FullColumn(column);
        fullColumn.setSelectionOptions(List.of(new SelectionOption(0L, "Red"), new SelectionOption(1L, "Green")));
        final var columns = Map.of(COLUMN, fullColumn);
        final var data = List.of(new DataResponseDto(COLUMN, JsonParser.parseString(json)));

        final var fetched = fetchMapper.toEntity(5, new FetchRowResponseV1Dto(100L, null, null, null, null, data), columns, Map.of(), VERSION).getFullData();
        final var created = createMapper.toEntity(5, new CreateRowResponseV2Dto(100L, null, null, null, null, data), columns, VERSION).getFullData();

        assertEquals(1, fetched.size());
        assertEquals(1, created.size());
        assertEquals(fetched.get(0).getData(), created.get(0).getData());
        assertEquals(type, fetched.get(0).getDataType());
        assertEquals(COLUMN, fetched.get(0).getData().getRemoteColumnId());
        return fetched.get(0);
    }

    @NonNull
    private JsonElement toRemote(@NonNull FullData fullData) {
        final var value = createMapper.toCreateRowV2Dto(VERSION, List.of(fullData)).data().get(COLUMN);
        assertNotNull(value);
        return value;
    }
}
