package it.niedermann.nextcloud.tables.features.row;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;

import android.app.Application;
import android.content.Intent;
import android.view.ViewGroup;
import android.widget.EditText;

import androidx.annotation.NonNull;

import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.annotation.Config;
import org.robolectric.fakes.RoboMenuItem;
import org.robolectric.shadows.ShadowLooper;

import java.util.List;
import java.util.Map;
import java.util.concurrent.CompletableFuture;
import java.util.function.BooleanSupplier;
import java.util.function.Supplier;

import it.niedermann.nextcloud.tables.R;
import it.niedermann.nextcloud.tables.database.DBStatus;
import it.niedermann.nextcloud.tables.database.TablesDatabase;
import it.niedermann.nextcloud.tables.database.entity.Account;
import it.niedermann.nextcloud.tables.database.entity.Column;
import it.niedermann.nextcloud.tables.database.entity.Row;
import it.niedermann.nextcloud.tables.database.entity.SavedView;
import it.niedermann.nextcloud.tables.database.entity.Table;
import it.niedermann.nextcloud.tables.database.model.EDataType;
import it.niedermann.nextcloud.tables.database.model.FullData;
import it.niedermann.nextcloud.tables.database.model.FullRow;
import it.niedermann.nextcloud.tables.database.model.ViewColumn;

@RunWith(RobolectricTestRunner.class)
@Config(application = Application.class, qualifiers = "en")
public class EditRowActivityTest {

    private final Application context = RuntimeEnvironment.getApplication();
    private final TablesDatabase db = TablesDatabase.getInstance(context);
    private final Account account = new Account();
    private final Table table = new Table();
    private Column name;
    private Column amount;

    @Before
    public void setup() {
        background(() -> {
            account.setAccountName("alice" + System.nanoTime()); // All tests share the same database
            account.setUserName(account.getAccountName());
            account.setUrl("https://example.com");
            account.setId(db.getAccountDao().insert(account));
            table.setAccountId(account.getId());
            table.setTitle("Groceries");
            table.setEmoji("");
            table.setId(db.getTableDao().insert(table));
            name = insertColumn("Name", 11, EDataType.TEXT_LINE);
            amount = insertColumn("Amount", 12, EDataType.NUMBER);
            return null;
        });
    }

    @Test
    public void addsRow() throws InterruptedException {
        final var activity = start(EditRowActivity.createAddIntent(context, account, table, null), 2);
        input(activity, 0).setText("Bread");
        input(activity, 1).setText("2");
        save(activity);

        await(() -> locallyCreatedRows().size() == 1);
        final var row = locallyCreatedRows().get(0).getRow();
        assertEquals(account.getUserName(), row.getCreatedBy());
        final var cells = cells(row.getId());
        assertEquals("Bread", cells.get(name.getId()).getData().getValue().getStringValue());
        assertEquals(Double.valueOf(2), cells.get(amount.getId()).getData().getValue().getDoubleValue());
    }

    @Test
    public void editsRowWithoutTouchingOtherCells() throws InterruptedException {
        final var row = insertRow();
        final var activity = start(EditRowActivity.createEditIntent(context, account, table, null, row), 2);
        assertEquals("Bread", input(activity, 0).getText().toString());
        input(activity, 0).setText("Rolls");
        save(activity);

        await(() -> "Rolls".equals(cells(row.getId()).get(name.getId()).getData().getValue().getStringValue()));
        assertEquals(Double.valueOf(1.5), cells(row.getId()).get(amount.getId()).getData().getValue().getDoubleValue());
        final var changes = background(() -> db.getLocalChangeDao().getByRow(row.getId()));
        assertEquals("Only the changed cell is sent to the server", 1, changes.size());
        assertEquals(name.getId(), changes.get(0).getColumnId());
        assertEquals(DBStatus.LOCAL_EDITED, background(() -> db.getRowDao().get(row.getId())).getStatus());
    }

    @Test
    public void duplicatesRow() throws InterruptedException {
        final var row = insertRow();
        final var activity = start(EditRowActivity.createDuplicateIntent(context, account, table, null, row), 2);
        save(activity);

        await(() -> locallyCreatedRows().size() == 1);
        final var copy = locallyCreatedRows().get(0).getRow();
        assertTrue(copy.getId() != row.getId());
        assertEquals("Bread", cells(copy.getId()).get(name.getId()).getData().getValue().getStringValue());
        assertEquals("Bread", cells(row.getId()).get(name.getId()).getData().getValue().getStringValue());
    }

    @Test
    public void respectsColumnSettingsOfView() {
        final var view = new SavedView();
        view.setTableId(table.getId());
        view.setColumns(List.of(new ViewColumn(11, false, true), new ViewColumn(12, true, false)));

        final var columns = new EditRowViewModel(context).getEditableColumns(table, view).join();

        assertEquals("Read-only columns can not be changed", 1, columns.size());
        assertEquals(name.getId(), columns.get(0).getColumn().getId());
        assertTrue(columns.get(0).getColumn().isMandatory());
        assertEquals(2, new EditRowViewModel(context).getEditableColumns(table, null).join().size());
    }

    @NonNull
    private EditRowActivity start(@NonNull Intent intent, int expectedEditors) throws InterruptedException {
        final var controller = Robolectric.buildActivity(EditRowActivity.class, intent);
        controller.get().setTheme(R.style.AppTheme);
        final var activity = controller.setup().get();
        final ViewGroup columns = activity.findViewById(R.id.columns);
        await(() -> columns.getChildCount() == expectedEditors);
        return activity;
    }

    @NonNull
    private static EditText input(@NonNull EditRowActivity activity, int position) {
        return activity.<ViewGroup>findViewById(R.id.columns).getChildAt(position).findViewById(R.id.editText);
    }

    private static void save(@NonNull EditRowActivity activity) {
        activity.onOptionsItemSelected(new RoboMenuItem(R.id.save));
        assertTrue(activity.isFinishing());
    }

    @NonNull
    private Row insertRow() {
        return background(() -> {
            final var row = new Row();
            row.setAccountId(account.getId());
            row.setTableId(table.getId());
            row.setRemoteId(101L);
            row.setId(db.getRowDao().insert(row));
            final var text = new FullData(EDataType.TEXT_LINE);
            text.getData().setRowId(row.getId());
            text.getData().setColumnId(name.getId());
            text.getData().setRemoteColumnId(11);
            text.getData().getValue().setStringValue("Bread");
            db.getDataDao().insert(text.getData());
            final var number = new FullData(EDataType.NUMBER);
            number.getData().setRowId(row.getId());
            number.getData().setColumnId(amount.getId());
            number.getData().setRemoteColumnId(12);
            number.getData().getValue().setDoubleValue(1.5);
            db.getDataDao().insert(number.getData());
            return row;
        });
    }

    @NonNull
    private Column insertColumn(@NonNull String title, long remoteId, @NonNull EDataType dataType) {
        final var column = new Column();
        column.setAccountId(account.getId());
        column.setTableId(table.getId());
        column.setRemoteId(remoteId);
        column.setTitle(title);
        column.setDataType(dataType);
        column.setId(db.getColumnDao().insert(column));
        return column;
    }

    @NonNull
    private List<FullRow> locallyCreatedRows() {
        return background(() -> db.getRowDao().getLocallyCreatedRows(account.getId(), table.getId()));
    }

    @NonNull
    private Map<Long, FullData> cells(long rowId) {
        final var cells = background(() -> db.getDataDao().getColumnIdAndFullData(rowId));
        assertNotNull(cells);
        return cells;
    }

    private static <T> T background(@NonNull Supplier<T> supplier) {
        return CompletableFuture.supplyAsync(supplier).join();
    }

    private static void await(@NonNull BooleanSupplier condition) throws InterruptedException {
        for (int i = 0; i < 100 && !condition.getAsBoolean(); i++) {
            Thread.sleep(50);
            ShadowLooper.idleMainLooper();
        }
        assertTrue(condition.getAsBoolean());
    }
}
