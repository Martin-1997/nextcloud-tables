package it.niedermann.nextcloud.tables.features.view.edit;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;

import android.app.Application;
import android.view.View;
import android.widget.TextView;

import androidx.emoji2.text.EmojiCompat;
import androidx.recyclerview.widget.RecyclerView;

import com.google.android.material.chip.Chip;
import com.google.android.material.chip.ChipGroup;
import com.google.android.material.textfield.TextInputLayout;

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
import java.util.concurrent.CompletableFuture;

import it.niedermann.nextcloud.tables.R;
import it.niedermann.nextcloud.tables.database.TablesDatabase;
import it.niedermann.nextcloud.tables.database.entity.Account;
import it.niedermann.nextcloud.tables.database.entity.Column;
import it.niedermann.nextcloud.tables.database.entity.SavedView;
import it.niedermann.nextcloud.tables.database.entity.Table;
import it.niedermann.nextcloud.tables.database.model.EDataType;
import it.niedermann.nextcloud.tables.database.model.FilterOperator;
import it.niedermann.nextcloud.tables.database.model.FilterRule;
import it.niedermann.nextcloud.tables.database.model.SortRule;
import it.niedermann.nextcloud.tables.database.model.ViewFilter;

@RunWith(RobolectricTestRunner.class)
@Config(application = Application.class, qualifiers = "en")
public class EditViewActivityTest {

    @Before
    public void setup() {
        // Usually done by a content provider on startup
        EmojiCompat.init(new EmojiCompat.Config(callback -> {
        }) {
        });
    }

    @Test
    public void displaysAndChangesView() throws InterruptedException {
        final var db = TablesDatabase.getInstance(RuntimeEnvironment.getApplication());
        final var table = new Table();
        CompletableFuture.runAsync(() -> {
            final var account = new Account();
            account.setAccountName("alice" + System.nanoTime()); // All tests share the same database
            account.setId(db.getAccountDao().insert(account));
            table.setAccountId(account.getId());
            table.setId(db.getTableDao().insert(table));
            for (final var column : List.of(column(1, "Title"), column(2, "Owner"))) {
                column.setAccountId(account.getId());
                column.setTableId(table.getId());
                db.getColumnDao().insert(column);
            }
        }).join();

        final var view = new SavedView();
        view.setId(3);
        view.setTitle("Open tasks");
        view.setFilter(ViewFilter.toJson(List.of(
                List.of(new FilterRule(1, FilterOperator.IS_EQUAL, "a")),
                List.of(new FilterRule(1, FilterOperator.IS_EMPTY, "")))));
        view.setSort(List.of(new SortRule(1, false)));

        final var intent = EditViewActivity.createIntent(RuntimeEnvironment.getApplication(), new Account(), table, view);
        try (final var controller = Robolectric.buildActivity(EditViewActivity.class, intent)) {
            final var activity = controller.get();
            activity.setTheme(R.style.AppTheme);
            controller.setup();
            awaitColumns(activity);

            assertEquals("Open tasks", activity.<TextView>findViewById(R.id.title).getText().toString());
            assertEquals(View.VISIBLE, activity.findViewById(R.id.content).getVisibility());
            assertEquals(2, activity.<RecyclerView>findViewById(R.id.columns).getAdapter().getItemCount());
            assertEquals(2, activity.<android.view.ViewGroup>findViewById(R.id.filterGroups).getChildCount());

            final ChipGroup sort = activity.findViewById(R.id.sort);
            assertTrue(((Chip) sort.getChildAt(0)).getText().toString().contains("Title"));
            sort.getChildAt(0).performClick();
            assertTrue(((Chip) sort.getChildAt(0)).getText().toString().contains("↓"));

            activity.<TextView>findViewById(R.id.title).setText(" ");
            activity.onOptionsItemSelected(new RoboMenuItem(R.id.save));
            assertNotNull(activity.<TextInputLayout>findViewById(R.id.titleWrapper).getError());
            assertFalse(activity.isFinishing());

            controller.recreate();
            awaitColumns(controller.get());
            final ChipGroup restored = controller.get().findViewById(R.id.sort);
            assertTrue("Changes survive a rotation", ((Chip) restored.getChildAt(0)).getText().toString().contains("↓"));
        }
    }

    /// The columns are loaded in background
    private static void awaitColumns(EditViewActivity activity) throws InterruptedException {
        for (int i = 0; i < 100 && activity.findViewById(R.id.content).getVisibility() != View.VISIBLE; i++) {
            Thread.sleep(50);
            ShadowLooper.idleMainLooper();
        }
    }

    private static Column column(long remoteId, String title) {
        final var column = new Column();
        column.setRemoteId(remoteId);
        column.setTitle(title);
        column.setDataType(EDataType.TEXT_LINE);
        return column;
    }
}
