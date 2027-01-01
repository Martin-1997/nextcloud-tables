package it.niedermann.nextcloud.tables.util;

import static org.junit.Assert.assertEquals;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.annotation.Config;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

import it.niedermann.nextcloud.tables.database.entity.Column;
import it.niedermann.nextcloud.tables.database.entity.Table;
import it.niedermann.nextcloud.tables.database.model.EDataType;
import it.niedermann.nextcloud.tables.database.model.FullColumn;
import it.niedermann.nextcloud.tables.database.model.FullData;
import it.niedermann.nextcloud.tables.database.model.FullRow;
import it.niedermann.nextcloud.tables.database.model.FullTable;

@RunWith(RobolectricTestRunner.class)
@Config(sdk = {26, 33})
public class CsvExporterTest {

    @Test
    public void writesHeaderAndValuesInTheOrderOfTheColumns() throws IOException {
        final var fullTable = table(List.of(column(2, "Größe"), column(1, "Name, full")),
                row(10L, "Jörg \"J\"", "a\nb"),
                row(null, null, ""));

        assertEquals("\uFEFFID,Größe,\"Name, full\"\r\n"
                + "10,\"a\nb\",\"Jörg \"\"J\"\"\"\r\n"
                + ",,\r\n", export(fullTable));
    }

    @Test
    public void formulasAreNotExecuted() throws IOException {
        final var fullTable = table(List.of(column(1, "=1+1")),
                row(1L, "=cmd()"), row(2L, "@SUM(A1)"), row(3L, "-12.5"), row(4L, "-2+3"), row(5L, "+49 30 123"));

        assertEquals("\uFEFFID,'=1+1\r\n1,'=cmd()\r\n2,'@SUM(A1)\r\n3,-12.5\r\n4,'-2+3\r\n5,'+49 30 123\r\n", export(fullTable));
    }

    @Test
    public void tableWithoutRows() throws IOException {
        assertEquals("\uFEFFID,Name\r\n", export(table(List.of(column(1, "Name")))));
    }

    @Test
    public void fileName() {
        final var now = LocalDateTime.of(2027, 1, 2, 3, 4);
        final var table = new Table();
        assertEquals("2027-01-02_03-04.csv", CsvExporter.getFileName(table, now));
        table.setTitle("../Bücher / 2027: 📚");
        assertEquals("2027-01-02_03-04_.. Bücher 2027.csv", CsvExporter.getFileName(table, now));
        table.setTitle("x".repeat(300));
        assertEquals("2027-01-02_03-04_" + "x".repeat(80) + ".csv", CsvExporter.getFileName(table, now));
    }

    private String export(FullTable fullTable) throws IOException {
        final var outputStream = new ByteArrayOutputStream();
        new CsvExporter(RuntimeEnvironment.getApplication()).write(fullTable, outputStream);
        return outputStream.toString(StandardCharsets.UTF_8.name());
    }

    private static FullTable table(List<FullColumn> columns, FullRow... rows) {
        final var fullTable = new FullTable();
        fullTable.setTable(new Table());
        fullTable.setColumns(columns);
        fullTable.setRows(List.of(rows));
        return fullTable;
    }

    private static FullColumn column(long id, String title) {
        final var column = new Column();
        column.setId(id);
        column.setTitle(title);
        column.setDataType(EDataType.TEXT_LINE);
        return new FullColumn(column);
    }

    /// @param values index + 1 is the ID of the column
    private static FullRow row(Long remoteId, String... values) {
        final var row = new FullRow();
        row.getRow().setRemoteId(remoteId);
        final var cells = new ArrayList<FullData>();
        for (int i = 0; i < values.length; i++) {
            final var data = new FullData();
            data.getData().setColumnId(i + 1);
            data.getData().getValue().setStringValue(values[i]);
            cells.add(data);
        }
        row.setFullData(cells);
        return row;
    }
}
