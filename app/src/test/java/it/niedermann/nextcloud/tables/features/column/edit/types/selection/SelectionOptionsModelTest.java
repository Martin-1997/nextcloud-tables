package it.niedermann.nextcloud.tables.features.column.edit.types.selection;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

import java.util.List;

import it.niedermann.nextcloud.tables.database.entity.SelectionOption;

public class SelectionOptionsModelTest {

    @Test
    public void newOptionsGetUnusedRemoteIds() {
        final var model = new SelectionOptionsModel(false);
        model.set(List.of(option(0L, "a"), option(4L, "b")), List.of());

        model.remove(1);
        model.add();
        model.get(1).setLabel("c");

        // Rows might still contain 4
        assertEquals(List.of(0L, 5L), model.getOptionsToSave().stream().map(SelectionOption::getRemoteId).toList());
        assertEquals(List.of(0L, 5L), model.getOptionsToSave().stream().map(SelectionOption::getRemoteId).toList());
    }

    @Test
    public void firstOptionStartsWithZeroAndBlankOptionsAreSkipped() {
        final var model = new SelectionOptionsModel(false);
        model.add();
        model.add();
        model.get(1).setLabel("a");
        model.setDefault(model.get(0), true);

        assertEquals(1, model.getOptionsToSave().size());
        assertEquals(Long.valueOf(0), model.getOptionsToSave().get(0).getRemoteId());
        assertTrue(model.getDefaultsToSave().isEmpty());
    }

    @Test
    public void onlyOneDefaultForSingleSelection() {
        final var model = new SelectionOptionsModel(false);
        model.set(List.of(option(0L, "a"), option(1L, "b")), List.of(option(1L, "b")));
        assertTrue(model.isDefault(model.get(1)));

        model.setDefault(model.get(0), true);
        assertEquals(List.of(model.get(0)), model.getDefaultsToSave());

        model.clearDefaults();
        assertFalse(model.hasDefault());
    }

    @Test
    public void defaultsSurviveRenamingAndRemovingOthers() {
        final var model = new SelectionOptionsModel(true);
        model.set(List.of(option(0L, "a"), option(1L, "b"), option(2L, "c")), List.of(option(1L, "b"), option(2L, "c")));

        model.get(1).setLabel("renamed");
        model.remove(0);
        assertEquals(List.of("renamed", "c"), model.getDefaultsToSave().stream().map(SelectionOption::getLabel).toList());

        model.setDefault(model.get(0), false);
        assertEquals(List.of("c"), model.getDefaultsToSave().stream().map(SelectionOption::getLabel).toList());

        model.remove(1);
        assertFalse(model.hasDefault());
    }

    private SelectionOption option(long remoteId, String label) {
        return new SelectionOption(remoteId, label);
    }
}
