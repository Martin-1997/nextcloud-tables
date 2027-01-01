package it.niedermann.nextcloud.tables.features.row;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;

import android.app.Application;
import android.widget.CompoundButton;
import android.widget.TextView;

import androidx.fragment.app.FragmentActivity;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.annotation.Config;
import org.robolectric.shadows.ShadowLooper;

import java.util.List;
import java.util.concurrent.CompletableFuture;
import java.util.function.BooleanSupplier;

import it.niedermann.nextcloud.tables.R;
import it.niedermann.nextcloud.tables.database.TablesDatabase;
import it.niedermann.nextcloud.tables.database.entity.Account;
import it.niedermann.nextcloud.tables.database.entity.Column;
import it.niedermann.nextcloud.tables.database.entity.Row;
import it.niedermann.nextcloud.tables.database.entity.SavedView;
import it.niedermann.nextcloud.tables.database.entity.Table;
import it.niedermann.nextcloud.tables.database.model.EDataType;
import it.niedermann.nextcloud.tables.database.model.FullColumn;
import it.niedermann.nextcloud.tables.database.model.FullTable;
import it.niedermann.nextcloud.tables.database.model.ViewColumn;

@RunWith(RobolectricTestRunner.class)
@Config(application = Application.class, qualifiers = "en")
public class EditCellBottomSheetTest {

    private final FullTable fullTable = new FullTable();

    @Test
    public void respectsPermissions() {
        fullTable.setTable(new Table());
        final var column = new FullColumn(column("Done", 5));
        assertTrue(EditCellBottomSheet.canEdit(fullTable, column));
        assertTrue(EditCellBottomSheet.isPreferred(column));

        final var view = new SavedView();
        view.setColumns(List.of(new ViewColumn(5, true, false)));
        fullTable.setView(view);
        assertFalse("Read-only in this view", EditCellBottomSheet.canEdit(fullTable, column));

        fullTable.setView(null);
        fullTable.getTable().setShared(true);
        assertFalse("Shared without any permission", EditCellBottomSheet.canEdit(fullTable, column));
    }

    @Test
    public void onlyChangesTheSelectedCell() throws InterruptedException {
        final var db = TablesDatabase.getInstance(RuntimeEnvironment.getApplication());
        final var account = new Account();
        final var table = new Table();
        final var row = new Row();
        final var done = column("Done", 5);
        CompletableFuture.runAsync(() -> {
            account.setAccountName("alice" + System.nanoTime()); // All tests share the same database
            account.setUrl("https://example.com");
            account.setId(db.getAccountDao().insert(account));
            table.setAccountId(account.getId());
            table.setId(db.getTableDao().insert(table));
            for (final var column : List.of(done, column("Other", 6))) {
                column.setAccountId(account.getId());
                column.setTableId(table.getId());
                column.setId(db.getColumnDao().insert(column));
            }
            row.setAccountId(account.getId());
            row.setTableId(table.getId());
            row.setRemoteId(9L);
            row.setId(db.getRowDao().insert(row));
        }).join();
        fullTable.setTable(table);

        final var controller = Robolectric.buildActivity(FragmentActivity.class);
        controller.get().setTheme(R.style.AppTheme);
        final var activity = controller.setup().get();
        final var sheet = EditCellBottomSheet.newInstance(account, fullTable, row, new FullColumn(done));
        sheet.showNow(activity.getSupportFragmentManager(), "cell");

        final var root = sheet.requireView();
        await(() -> root.findViewById(R.id.save).isEnabled());
        assertEquals("Done", root.<TextView>findViewById(R.id.title).getText().toString());
        root.<CompoundButton>findViewById(R.id.data).setChecked(true);
        root.findViewById(R.id.save).performClick();
        await(() -> !sheet.isAdded());

        final var cells = CompletableFuture.supplyAsync(() -> db.getDataDao().getColumnIdAndFullData(row.getId())).join();
        assertEquals("Only one cell has been written", 1, cells.size());
        assertNotNull(cells.get(done.getId()));
        assertEquals(Boolean.TRUE, cells.get(done.getId()).getData().getValue().getBooleanValue());
    }

    private static void await(BooleanSupplier condition) throws InterruptedException {
        for (int i = 0; i < 100 && !condition.getAsBoolean(); i++) {
            Thread.sleep(50);
            ShadowLooper.idleMainLooper();
        }
        assertTrue(condition.getAsBoolean());
    }

    private static Column column(String title, long remoteId) {
        final var column = new Column();
        column.setRemoteId(remoteId);
        column.setTitle(title);
        column.setDataType(EDataType.SELECTION_CHECK);
        return column;
    }
}
