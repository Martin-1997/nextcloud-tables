package it.niedermann.nextcloud.tables.repository.importer;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

import java.util.List;

import it.niedermann.nextcloud.tables.database.model.EDataType;

public class ColumnMappingTest {

    @Test
    public void suggestsMostLikelyTarget() {
        assertEquals(new ColumnMapping.Existing(5, "Name"), ColumnMapping.suggest(new ImportColumn("Name", EDataType.TEXT_RICH, 5L), true));
        assertEquals(new ColumnMapping.Create("Amount", EDataType.NUMBER), ColumnMapping.suggest(new ImportColumn("Amount", EDataType.NUMBER, null), true));
        assertEquals("Needs further settings, therefore text is used",
                new ColumnMapping.Create("State", EDataType.TEXT_LINE), ColumnMapping.suggest(new ImportColumn("State", EDataType.SELECTION, null), true));
        assertEquals("Columns can only be created with the permission to manage the table",
                new ColumnMapping.Ignore(), ColumnMapping.suggest(new ImportColumn("Amount", EDataType.NUMBER, null), false));
    }

    @Test
    public void detectsDuplicates() {
        final var name = new ColumnMapping.Existing(5, "Name");
        assertFalse(ColumnMapping.hasDuplicates(List.of(name, new ColumnMapping.Existing(6, "Name"), new ColumnMapping.Ignore(), new ColumnMapping.Ignore())));
        assertTrue(ColumnMapping.hasDuplicates(List.of(name, new ColumnMapping.Ignore(), new ColumnMapping.Existing(5, "Name"))));
    }

    @Test
    public void providesExamplesAndTitle() {
        final var preview = new ImportPreview(List.of(), List.of(List.of("a", ""), List.of("b"), List.of("c", "x"), List.of("d", "y")));
        assertEquals(List.of("a", "b", "c"), preview.getExamples(0));
        assertEquals("Skips empty and missing values", List.of("x", "y"), preview.getExamples(1));

        assertEquals("My.Tasks", new ImportFile("My.Tasks.csv", "text/csv", new byte[0]).getTitle());
        assertEquals("Tasks", new ImportFile("Tasks", "text/csv", new byte[0]).getTitle());
        assertEquals(".csv", new ImportFile(".csv", "text/csv", new byte[0]).getTitle());
    }
}
