package it.niedermann.nextcloud.tables.features;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;

import android.app.Application;
import android.widget.AutoCompleteTextView;
import android.widget.FrameLayout;

import androidx.fragment.app.FragmentActivity;
import androidx.lifecycle.MutableLiveData;

import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;
import org.robolectric.shadows.ShadowLooper;

import java.util.List;
import java.util.concurrent.CompletableFuture;

import it.niedermann.nextcloud.tables.R;
import it.niedermann.nextcloud.tables.database.entity.Account;
import it.niedermann.nextcloud.tables.database.entity.Column;
import it.niedermann.nextcloud.tables.database.entity.RelationOption;
import it.niedermann.nextcloud.tables.database.entity.Table;
import it.niedermann.nextcloud.tables.database.entity.attributes.RelationAttributes;
import it.niedermann.nextcloud.tables.database.model.EDataType;
import it.niedermann.nextcloud.tables.database.model.FullColumn;
import it.niedermann.nextcloud.tables.database.model.FullData;
import it.niedermann.nextcloud.tables.features.column.edit.types.ColumnEditViewFactory;
import it.niedermann.nextcloud.tables.features.row.editor.type.relation.RelationEditor;
import it.niedermann.nextcloud.tables.features.table.view.viewholder.CellViewHolderFactory;
import it.niedermann.nextcloud.tables.repository.TablesRepository.RelationTarget;
import it.niedermann.nextcloud.tables.repository.defaults.DataTypeDefaultServiceRegistry;

/// Creates the views to find broken layouts
@RunWith(RobolectricTestRunner.class)
@Config(application = Application.class, qualifiers = "en")
public class EditorsAndViewHoldersTest {

    private FragmentActivity activity;
    private final Account account = new Account();

    @Before
    public void setup() {
        account.setAccountName("alice@example.com");
        account.setUserName("alice");
        account.setUrl("https://example.com");
        final var controller = Robolectric.buildActivity(FragmentActivity.class);
        activity = controller.get();
        activity.setTheme(R.style.AppTheme);
        controller.setup();
    }

    @Test
    public void columnEditorsOfAllTypes() {
        final var factory = createColumnEditViewFactory(List.of());
        for (final var dataType : EDataType.values()) {
            final var view = factory.createColumnEditView(dataType);
            view.setFullColumn(new FullColumn(column(dataType)));
            assertNotNull(dataType.name(), view.getFullColumn());
        }
    }

    @Test
    public void viewHoldersOfAllTypes() {
        final var factory = new CellViewHolderFactory(new DataTypeDefaultServiceRegistry());
        for (final var dataType : EDataType.values()) {
            final var holder = factory.getService(dataType, new FrameLayout(activity));
            holder.bindPending();
        }
    }

    @Test
    public void relationEditor() {
        final var column = column(EDataType.RELATION);
        column.setMandatory(true);
        final var fullColumn = new FullColumn(column);
        fullColumn.setRelationOptions(List.of(new RelationOption(1, 7, "Bob"), new RelationOption(1, 8, "Ada")));

        final var editor = new RelationEditor(activity, fullColumn);
        editor.setFullData(new FullData(EDataType.RELATION));
        assertTrue(editor.validate().isPresent());

        final AutoCompleteTextView input = editor.findViewById(R.id.relation);
        // Sorted by label
        input.getOnItemClickListener().onItemClick(adapterView(input), null, 0, 0);
        assertEquals(Long.valueOf(8), editor.getFullData().getData().getValue().getRelationRowRemoteId());
        assertFalse(editor.validate().isPresent());

        input.setText("");
        assertEquals(null, editor.getFullData().getData().getValue().getRelationRowRemoteId());
    }

    @Test
    public void relationManager() {
        final var table = new Table();
        table.setTitle("People");
        table.setEmoji("");
        table.setRemoteId(5L);
        final var name = column(EDataType.TEXT_LINE);
        name.setRemoteId(11L);
        final var mail = column(EDataType.TEXT_LINE);
        mail.setRemoteId(12L);

        final var manager = createColumnEditViewFactory(List.of(new RelationTarget(table, List.of(name, mail)))).createColumnEditView(EDataType.RELATION);
        manager.setFullColumn(new FullColumn(column(EDataType.RELATION)));
        ShadowLooper.idleMainLooper();
        assertFalse(manager.isValid());

        final AutoCompleteTextView target = manager.findViewById(R.id.target);
        target.getOnItemClickListener().onItemClick(null, null, 0, 0);
        assertTrue(manager.isValid());
        assertEquals(new RelationAttributes("table", 5L, 11L), manager.getFullColumn().getColumn().getRelationAttributes());

        final AutoCompleteTextView label = manager.findViewById(R.id.label);
        label.getOnItemClickListener().onItemClick(null, null, 1, 0);
        assertEquals(new RelationAttributes("table", 5L, 12L), manager.getFullColumn().getColumn().getRelationAttributes());
    }

    private android.widget.ListView adapterView(AutoCompleteTextView input) {
        final var listView = new android.widget.ListView(activity);
        listView.setAdapter(input.getAdapter());
        return listView;
    }

    private ColumnEditViewFactory createColumnEditViewFactory(List<RelationTarget> targets) {
        return new ColumnEditViewFactory(activity, activity.getSupportFragmentManager(),
                accountId -> new MutableLiveData<>(List.of()),
                account,
                (account, column, term) -> new MutableLiveData<>(List.of()),
                () -> CompletableFuture.completedFuture(targets));
    }

    private Column column(EDataType dataType) {
        final var column = new Column();
        column.setTitle(dataType.name());
        column.setDataType(dataType);
        return column;
    }
}
