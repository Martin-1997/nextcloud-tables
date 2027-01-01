package it.niedermann.nextcloud.tables.repository.activity;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import com.google.gson.Gson;

import org.junit.Test;

import java.util.Optional;

import it.niedermann.nextcloud.tables.remote.ocs.model.OcsActivity;

public class ActivityTargetTest {

    private static final ActivityTarget TABLE = new ActivityTarget(ActivityTarget.Type.TABLE, 168, "Tasks");
    private static final ActivityTarget VIEW = new ActivityTarget(ActivityTarget.Type.VIEW, 7, "Open");
    private static final ActivityTarget ROW = new ActivityTarget(ActivityTarget.Type.ROW, 201, "Tasks");

    @Test
    public void matchesActivitiesOfTableViewAndRow() {
        final var row = parse("""
                {"activity_id":5,"subject":"a","subject_rich":["{row}",{"table":{"id":"168"},"row":{"id":"201"}}]}""");
        assertEquals(5, row.id());
        assertTrue(TABLE.matches(row));
        assertTrue(ROW.matches(row));
        assertFalse(VIEW.matches(row));

        final var view = parse("""
                {"activity_id":6,"subject":"b","subject_rich":["{view}",{"table":{"id":"168"},"view":{"id":"7"}}]}""");
        assertTrue(VIEW.matches(view));
        assertFalse("Belongs to the view", TABLE.matches(view));

        final var other = parse("""
                {"activity_id":7,"subject":"c","subject_rich":["{table}",{"table":{"id":"1"}}]}""");
        assertFalse(TABLE.matches(other));
    }

    @Test
    public void toleratesMissingParameters() {
        assertEquals("PHP sends an empty object as array", Optional.empty(), parse("""
                {"activity_id":1,"subject_rich":["",[]]}""").getParameterId("table"));
        assertEquals(Optional.empty(), parse("""
                {"activity_id":1,"subject_rich":[]}""").getParameterId("table"));
        assertFalse(TABLE.matches(parse("""
                {"activity_id":1}""")));
    }

    private static OcsActivity parse(String json) {
        return new Gson().fromJson(json, OcsActivity.class);
    }
}
