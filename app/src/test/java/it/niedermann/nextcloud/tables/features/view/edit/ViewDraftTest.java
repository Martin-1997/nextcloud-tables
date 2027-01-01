package it.niedermann.nextcloud.tables.features.view.edit;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import it.niedermann.nextcloud.tables.database.model.EViewLayout;
import org.junit.Test;

import java.util.List;
import java.util.stream.Stream;

import it.niedermann.nextcloud.tables.database.entity.Column;
import it.niedermann.nextcloud.tables.database.entity.SavedView;
import it.niedermann.nextcloud.tables.database.entity.Table;
import it.niedermann.nextcloud.tables.database.model.FilterOperator;
import it.niedermann.nextcloud.tables.database.model.FilterRule;
import it.niedermann.nextcloud.tables.database.model.FullColumn;
import it.niedermann.nextcloud.tables.database.model.FullTable;
import it.niedermann.nextcloud.tables.database.model.SortRule;
import it.niedermann.nextcloud.tables.database.model.ViewColumn;
import it.niedermann.nextcloud.tables.database.model.ViewFilter;
import it.niedermann.nextcloud.tables.repository.query.TableQuery;

public class ViewDraftTest {

    private static final FilterRule RULE_A = new FilterRule(1, FilterOperator.IS_EQUAL, "a");
    private static final FilterRule RULE_B = new FilterRule(2, FilterOperator.IS_EMPTY, "");
    private static final String UNSUPPORTED = "[[{\"columnId\":1,\"operator\":\"from-the-future\",\"value\":\"x\"}]]";

    @Test
    public void newViewsDisplayAllSynchronizedColumns() {
        final var draft = new ViewDraft(new SavedView(), columns(1L, null, 2L));
        assertEquals(List.of(new ViewColumn(1), new ViewColumn(2)), draft.toView("", "").getColumns());
    }

    @Test
    public void keepsOrderPropertiesAndMetaColumns() {
        final var readonly = new ViewColumn(3, true, false);
        final var meta = new ViewColumn(SortRule.META_CREATED_AT);
        final var view = new SavedView();
        view.setColumns(List.of(readonly, meta, new ViewColumn(1), new ViewColumn(99)));
        final var draft = new ViewDraft(view, columns(1L, 2L, 3L));

        assertEquals("Deleted columns are removed", List.of(readonly, meta, new ViewColumn(1)), draft.toView("", "").getColumns());

        draft.setSelected(2, true);
        draft.setSelected(1, false);
        draft.moveColumn(3, 0);
        assertEquals(List.of(new ViewColumn(2), readonly, meta), draft.toView("", "").getColumns());
    }

    @Test
    public void requiresColumnWhichCanBeDisplayed() {
        final var view = new SavedView();
        view.setColumns(List.of(new ViewColumn(SortRule.META_ID), new ViewColumn(1)));
        final var draft = new ViewDraft(view, columns(1L));
        assertTrue(draft.hasSelectedColumns());
        draft.setSelected(1, false);
        assertFalse(draft.hasSelectedColumns());
    }

    @Test
    public void filterGroups() {
        final var draft = new ViewDraft(new SavedView(), columns(1L, 2L));
        draft.addCondition(Integer.MAX_VALUE, RULE_A);
        draft.addCondition(0, RULE_B);
        draft.addCondition(Integer.MAX_VALUE, RULE_B);
        assertEquals(List.of(List.of(RULE_A, RULE_B), List.of(RULE_B)), ViewFilter.parse(draft.toView("", "").getFilter()));

        draft.removeCondition(1, RULE_B);
        assertEquals(List.of(List.of(RULE_A, RULE_B)), draft.getFilter());
    }

    @Test
    public void unsupportedConditionsAreKeptUnlessTheFilterIsChanged() {
        final var view = new SavedView();
        view.setFilter(UNSUPPORTED);
        final var draft = new ViewDraft(view, columns(1L));
        assertTrue(draft.hasHiddenConditions());
        assertEquals(UNSUPPORTED, draft.toView("", "").getFilter());

        draft.addCondition(0, RULE_A);
        assertFalse(draft.hasHiddenConditions());
        assertEquals(List.of(List.of(RULE_A)), ViewFilter.parse(draft.toView("", "").getFilter()));
    }

    @Test
    public void sorting() {
        final var draft = new ViewDraft(new SavedView(), columns(1L, 2L));
        draft.addSort(1);
        draft.addSort(1);
        draft.addSort(SortRule.META_ID);
        draft.toggleSort(new SortRule(1, false));
        assertEquals(List.of(new SortRule(1, true), new SortRule(SortRule.META_ID, false)), draft.toView("", "").getSort());
        draft.removeSort(new SortRule(1, true));
        assertEquals(List.of(new SortRule(SortRule.META_ID, false)), draft.getSort());
    }

    @Test
    public void createsViewFromDisplayedTable() {
        final var fullTable = new FullTable();
        fullTable.setTable(new Table());
        final var query = new TableQuery(0).withFilter(RULE_A).withFilter(RULE_B).withNextSorting(2);
        final var created = ViewDraft.createView(fullTable, query);
        assertEquals(List.of(List.of(RULE_A, RULE_B)), ViewFilter.parse(created.getFilter()));
        assertEquals(List.of(new SortRule(2, false)), created.getSort());

        // Each group of the current view is restricted further
        final var view = new SavedView();
        view.setId(7);
        view.setFilter(ViewFilter.toJson(List.of(List.of(RULE_A), List.of(RULE_B))));
        fullTable.setView(view);
        final var additional = new FilterRule(3, FilterOperator.IS_EQUAL, "c");
        final var copy = ViewDraft.createView(fullTable, new TableQuery(0, 7L).withFilter(additional));
        assertEquals(0, copy.getId());
        assertEquals(List.of(List.of(RULE_A, additional), List.of(RULE_B, additional)), ViewFilter.parse(copy.getFilter()));

        view.setFilter(UNSUPPORTED);
        assertTrue(ViewDraft.createView(fullTable, new TableQuery(0, 7L).withFilter(RULE_A)).getFilter().contains("from-the-future"));
    }

    @Test
    public void layoutIsOnlySetIfSupportedOrChosen() {
        final var draft = new ViewDraft(new SavedView(), columns(1L));
        assertNull(draft.toView("", "").getLayout());
        draft.setLayout(EViewLayout.GALLERY);
        draft.setCardTitleSource(1L);
        assertEquals("gallery", draft.toView("", "").getLayout());
        assertEquals(Long.valueOf(1), draft.toView("", "").getCardTitleSource());

        final var unknown = new SavedView();
        unknown.setLayout("from-the-future");
        assertEquals("from-the-future", new ViewDraft(unknown, columns(1L)).toView("", "").getLayout());
    }

    private static List<FullColumn> columns(Long... remoteIds) {
        return Stream.of(remoteIds).map(remoteId -> {
            final var column = new Column();
            column.setRemoteId(remoteId);
            return new FullColumn(column);
        }).toList();
    }
}
