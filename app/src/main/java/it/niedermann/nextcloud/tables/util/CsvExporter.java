package it.niedermann.nextcloud.tables.util;

import android.content.Context;

import androidx.annotation.NonNull;

import java.io.IOException;
import java.io.OutputStream;
import java.io.OutputStreamWriter;
import java.nio.charset.StandardCharsets;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

import it.niedermann.nextcloud.tables.database.entity.Table;
import it.niedermann.nextcloud.tables.database.model.FullData;
import it.niedermann.nextcloud.tables.database.model.FullTable;

/// Writes the rows of a table as comma separated values according to RFC 4180
public class CsvExporter {

    public static final String MIME_TYPE = "text/csv";

    private static final DateTimeFormatter FILE_NAME_DATE = DateTimeFormatter.ofPattern("yyyy-MM-dd_HH-mm");
    private static final Pattern NOT_ALLOWED_IN_FILE_NAMES = Pattern.compile("[^\\p{L}\\p{N} ._-]+");
    private static final Pattern NUMBER = Pattern.compile("[+-]?\\d+([.,]\\d+)*");
    private static final int MAX_TITLE_LENGTH = 80;

    private final CellValueFormatter formatter;

    public CsvExporter(@NonNull Context context) {
        this.formatter = new CellValueFormatter(context);
    }

    /// @param fullTable rows and columns are written in the given order
    public void write(@NonNull FullTable fullTable, @NonNull OutputStream outputStream) throws IOException {
        final var writer = new OutputStreamWriter(outputStream, StandardCharsets.UTF_8);
        final var columns = fullTable.getColumns();

        // Spreadsheet applications don't recognize UTF-8 without a byte order mark
        writer.write('\uFEFF');

        final var header = new ArrayList<String>();
        header.add("ID");
        columns.forEach(column -> header.add(column.getColumn().getTitle()));
        writer.write(toLine(header));

        for (final var row : fullTable.getRows()) {
            final var cells = new HashMap<Long, FullData>();
            row.getFullData().forEach(data -> cells.put(data.getData().getColumnId(), data));

            final var values = new ArrayList<String>();
            final var remoteId = row.getRow().getRemoteId();
            values.add(remoteId == null ? "" : String.valueOf(remoteId));
            for (final var column : columns) {
                values.add(formatter.format(column, cells.get(column.getColumn().getId())).orElse(""));
            }
            writer.write(toLine(values));
        }
        writer.flush();
    }

    /// @return name which is valid on common file systems
    @NonNull
    public static String getFileName(@NonNull Table table, @NonNull LocalDateTime now) {
        var title = table.getTitle() == null ? "" : NOT_ALLOWED_IN_FILE_NAMES.matcher(table.getTitle()).replaceAll(" ").replaceAll(" +", " ").trim();
        if (title.codePointCount(0, title.length()) > MAX_TITLE_LENGTH) {
            title = title.substring(0, title.offsetByCodePoints(0, MAX_TITLE_LENGTH)).trim();
        }
        return FILE_NAME_DATE.format(now) + (title.isEmpty() ? "" : "_" + title) + ".csv";
    }

    @NonNull
    private static String toLine(@NonNull List<String> values) {
        return values.stream().map(CsvExporter::escape).collect(Collectors.joining(",", "", "\r\n"));
    }

    @NonNull
    private static String escape(String value) {
        if (value == null || value.isEmpty()) {
            return "";
        }

        // Values of other users must not be executed as formula by spreadsheet applications
        final var safeValue = "=+-@\t\r".indexOf(value.charAt(0)) >= 0 && !NUMBER.matcher(value).matches()
                ? "'" + value
                : value;

        return safeValue.chars().anyMatch(c -> c == ',' || c == ';' || c == '"' || c == '\n' || c == '\r' || c == '\t')
                || Character.isWhitespace(safeValue.charAt(0))
                || Character.isWhitespace(safeValue.charAt(safeValue.length() - 1))
                ? '"' + safeValue.replace("\"", "\"\"") + '"'
                : safeValue;
    }
}
