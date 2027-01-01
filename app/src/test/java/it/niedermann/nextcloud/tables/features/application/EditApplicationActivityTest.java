package it.niedermann.nextcloud.tables.features.application;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;

import android.app.Application;
import android.view.View;
import android.widget.TextView;

import com.google.android.material.textfield.TextInputLayout;

import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.annotation.Config;
import org.robolectric.fakes.RoboMenuItem;
import org.robolectric.shadows.ShadowDialog;

import java.util.List;
import java.util.concurrent.CompletableFuture;

import it.niedermann.nextcloud.tables.R;
import it.niedermann.nextcloud.tables.database.TablesDatabase;
import it.niedermann.nextcloud.tables.database.entity.Account;
import it.niedermann.nextcloud.tables.database.entity.SavedApplication;
import it.niedermann.nextcloud.tables.database.model.ApplicationNode;

@RunWith(RobolectricTestRunner.class)
@Config(application = Application.class, qualifiers = "en")
public class EditApplicationActivityTest {

    /// Activities query the database in the background. If a test ends while Robolectric still loads SQLite,
    /// the database is broken for all following tests.
    @Before
    public void openDatabase() {
        final var db = TablesDatabase.getInstance(RuntimeEnvironment.getApplication());
        assertTrue(CompletableFuture.supplyAsync(() -> db.getOpenHelper().getWritableDatabase().isOpen()).join());
    }

    @Test
    public void displaysApplication() {
        final var application = new SavedApplication();
        application.setName("Projects");
        application.setIconName("rocket");
        application.setDescription("All projects");
        application.setNodes(List.of(new ApplicationNode(5, false, ApplicationNode.PERMISSION_READ)));

        final var intent = EditApplicationActivity.createIntent(RuntimeEnvironment.getApplication(), new Account(), application);
        try (final var controller = Robolectric.buildActivity(EditApplicationActivity.class, intent)) {
            final var activity = controller.get();
            activity.setTheme(R.style.AppTheme);
            controller.setup();
            assertEquals("Edit application", activity.getTitle().toString());
            assertEquals("Projects", activity.<TextView>findViewById(R.id.name).getText().toString());
            assertEquals("All projects", activity.<TextView>findViewById(R.id.description).getText().toString());
            assertEquals(View.GONE, activity.findViewById(R.id.empty).getVisibility());

            activity.findViewById(R.id.icon).performClick();
            assertTrue(ShadowDialog.getLatestDialog().isShowing());
            activity.findViewById(R.id.add).performClick();
            assertTrue(ShadowDialog.getLatestDialog().isShowing());
        }
    }

    @Test
    public void requiresName() {
        final var intent = EditApplicationActivity.createIntent(RuntimeEnvironment.getApplication(), new Account(), null);
        try (final var controller = Robolectric.buildActivity(EditApplicationActivity.class, intent)) {
            final var activity = controller.get();
            activity.setTheme(R.style.AppTheme);
            controller.setup();
            assertEquals("Create application", activity.getTitle().toString());
            assertEquals(View.VISIBLE, activity.findViewById(R.id.empty).getVisibility());

            activity.onOptionsItemSelected(new RoboMenuItem(R.id.save));
            assertNotNull(activity.<TextInputLayout>findViewById(R.id.nameWrapper).getError());
            assertFalse(activity.isFinishing());
        }
    }
}
