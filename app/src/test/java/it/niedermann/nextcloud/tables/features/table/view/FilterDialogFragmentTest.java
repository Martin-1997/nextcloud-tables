package it.niedermann.nextcloud.tables.features.table.view;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import android.app.Application;
import android.widget.AutoCompleteTextView;
import android.widget.ListView;
import android.widget.TextView;

import androidx.appcompat.app.AlertDialog;
import androidx.fragment.app.FragmentActivity;

import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;
import org.robolectric.shadows.ShadowLooper;

import java.util.List;

import it.niedermann.nextcloud.tables.R;
import it.niedermann.nextcloud.tables.database.entity.Account;
import it.niedermann.nextcloud.tables.database.entity.Column;
import it.niedermann.nextcloud.tables.database.entity.SelectionOption;
import it.niedermann.nextcloud.tables.database.model.EDataType;
import it.niedermann.nextcloud.tables.database.model.FilterOperator;
import it.niedermann.nextcloud.tables.database.model.FilterRule;
import it.niedermann.nextcloud.tables.database.model.FullColumn;

@RunWith(RobolectricTestRunner.class)
@Config(application = Application.class, qualifiers = "en")
public class FilterDialogFragmentTest {

    private FragmentActivity activity;
    private FilterRule result;

    @Before
    public void setup() {
        final var controller = Robolectric.buildActivity(FragmentActivity.class);
        activity = controller.get();
        activity.setTheme(R.style.AppTheme);
        controller.setup();
        activity.getSupportFragmentManager().setFragmentResultListener(FilterDialogFragment.REQUEST_KEY, activity,
                (key, bundle) -> result = FilterDialogFragment.getFilter(bundle));
    }

    @Test
    public void typedValue() {
        final var dialog = open(column(EDataType.NUMBER));
        apply(dialog);
        assertNull("Value is missing", result);

        dialog.<TextView>findViewById(R.id.value).setText("42");
        apply(dialog);
        assertEquals(new FilterRule(5, FilterOperator.IS_EQUAL, "42"), result);
    }

    @Test
    public void suggestedOption() {
        final var column = column(EDataType.SELECTION);
        column.setSelectionOptions(List.of(new SelectionOption(3L, "Three")));
        final var dialog = open(column);
        selectSuggestion(dialog, 0);
        assertEquals("Three", dialog.<TextView>findViewById(R.id.value).getText().toString());

        apply(dialog);
        assertEquals(new FilterRule(5, FilterOperator.CONTAINS, "@selection-id-3"), result);
    }

    @Test
    public void placeholderWithNumberOfDays() {
        final var dialog = open(column(EDataType.DATETIME_DATE));
        final AutoCompleteTextView value = dialog.findViewById(R.id.value);
        selectSuggestion(dialog, value.getAdapter().getCount() - 1);
        apply(dialog);
        assertNull("Number of days is missing", result);

        dialog.<TextView>findViewById(R.id.days).setText("7");
        apply(dialog);
        assertEquals(new FilterRule(5, FilterOperator.IS_EQUAL, "@datetime-days-ago:7"), result);
    }

    @Test
    public void operatorWithoutValue() {
        final var dialog = open(column(EDataType.TEXT_LINE));
        final AutoCompleteTextView operator = dialog.findViewById(R.id.operator);
        operator.getOnItemClickListener().onItemClick(null, null, FilterOperator.getSupportedOperators(EDataType.TEXT_LINE).indexOf(FilterOperator.IS_EMPTY), 0);
        apply(dialog);
        assertEquals(new FilterRule(5, FilterOperator.IS_EMPTY, ""), result);
    }

    private AlertDialog open(FullColumn column) {
        final var fragment = FilterDialogFragment.newInstance(new Account(), column);
        fragment.show(activity.getSupportFragmentManager(), "filter");
        ShadowLooper.idleMainLooper();
        assertNotNull(fragment.getDialog());
        assertTrue(fragment.getDialog().isShowing());
        return (AlertDialog) fragment.getDialog();
    }

    private void selectSuggestion(AlertDialog dialog, int position) {
        final AutoCompleteTextView value = dialog.findViewById(R.id.value);
        final var listView = new ListView(activity);
        listView.setAdapter(value.getAdapter());
        value.getOnItemClickListener().onItemClick(listView, null, position, 0);
    }

    private void apply(AlertDialog dialog) {
        dialog.getButton(AlertDialog.BUTTON_POSITIVE).performClick();
        ShadowLooper.idleMainLooper();
    }

    private FullColumn column(EDataType dataType) {
        final var column = new Column();
        column.setTitle("Column");
        column.setRemoteId(5L);
        column.setDataType(dataType);
        return new FullColumn(column);
    }
}
