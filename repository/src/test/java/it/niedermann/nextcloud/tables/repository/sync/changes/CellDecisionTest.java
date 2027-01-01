package it.niedermann.nextcloud.tables.repository.sync.changes;

import static org.junit.Assert.assertEquals;
import static it.niedermann.nextcloud.tables.repository.sync.changes.CellDecision.ALREADY_ON_SERVER;
import static it.niedermann.nextcloud.tables.repository.sync.changes.CellDecision.CONFLICT;
import static it.niedermann.nextcloud.tables.repository.sync.changes.CellDecision.PUSH;
import static it.niedermann.nextcloud.tables.repository.sync.changes.CellDecision.decide;

import org.junit.Test;

public class CellDecisionTest {

    @Test
    public void pushesWhenServerStillHasTheBaseValue() {
        assertEquals(PUSH, decide(true, "old", "mine", "old"));
        assertEquals(PUSH, decide(true, null, "mine", null));
        assertEquals(PUSH, decide(true, "old", null, "old"));
    }

    @Test
    public void asksWhenBothSidesChanged() {
        assertEquals(CONFLICT, decide(true, "old", "mine", "theirs"));
        assertEquals(CONFLICT, decide(true, "old", "mine", null));
        assertEquals(CONFLICT, decide(true, "old", null, "theirs"));
    }

    @Test
    public void nothingToDoWhenBothSidesHaveTheSameValue() {
        assertEquals(ALREADY_ON_SERVER, decide(true, "old", "same", "same"));
        assertEquals(ALREADY_ON_SERVER, decide(false, null, "same", "same"));
        assertEquals(ALREADY_ON_SERVER, decide(true, "old", null, null));
    }

    @Test
    public void asksWhenTheBaseIsUnknown() {
        assertEquals(CONFLICT, decide(false, null, "mine", null));
        assertEquals(CONFLICT, decide(false, null, "mine", "theirs"));
    }
}
