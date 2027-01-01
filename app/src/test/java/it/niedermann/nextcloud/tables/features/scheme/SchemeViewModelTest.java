package it.niedermann.nextcloud.tables.features.scheme;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertThrows;
import static org.junit.Assert.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import android.app.Application;
import android.view.View;

import com.google.gson.JsonObject;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.annotation.Config;
import org.robolectric.shadows.ShadowLooper;

import java.util.List;
import java.util.concurrent.CompletableFuture;

import it.niedermann.nextcloud.tables.R;
import it.niedermann.nextcloud.tables.database.entity.Account;
import it.niedermann.nextcloud.tables.repository.SchemeRepository;
import it.niedermann.nextcloud.tables.repository.scheme.SchemeChanges;
import it.niedermann.nextcloud.tables.repository.scheme.TableScheme;

@RunWith(RobolectricTestRunner.class)
@Config(application = Application.class, qualifiers = "en")
public class SchemeViewModelTest {

    private static final String SCHEME = "{\"title\":\"Tasks\",\"columns\":[{\"title\":\"Name\"}]}";

    private final Account account = new Account();
    private final SchemeRepository repository = mock(SchemeRepository.class);
    private final SchemeViewModel viewModel = new SchemeViewModel(RuntimeEnvironment.getApplication(), repository, account -> CompletableFuture.completedFuture(null));

    @Test
    public void createsTable() {
        when(repository.createTable(any(), any())).thenReturn(CompletableFuture.completedFuture(null));
        viewModel.open(account, null, SCHEME).join();
        ShadowLooper.idleMainLooper();
        assertEquals("Table: Tasks\n\nColumns: Name", format());

        viewModel.apply(account, null).join();
        verify(repository).createTable(account, TableScheme.parse(SCHEME));
    }

    @Test
    public void appliesPreviewedChanges() {
        final var changes = new SchemeChanges(new JsonObject(), List.of("New"), List.of(), List.of("Old", "Older"), List.of(), List.of(), List.of(), false, true);
        when(repository.getChanges(eq(account), eq(5L), any())).thenReturn(CompletableFuture.completedFuture(changes));
        when(repository.applyChanges(any(), eq(5L), any())).thenReturn(CompletableFuture.completedFuture(null));
        viewModel.open(account, 5L, SCHEME).join();
        ShadowLooper.idleMainLooper();
        assertEquals("""
                Columns that will be deleted: Old, Older

                New columns: New

                The order of the columns or the sorting will change.""", format());

        viewModel.apply(account, 5L).join();
        verify(repository).applyChanges(account, 5, changes);
    }

    @Test
    public void doesNotSendInvalidFiles() {
        assertThrows(TableScheme.InvalidSchemeException.class, () -> viewModel.open(account, 5L, "[]"));
        assertTrue("Nothing has been chosen", viewModel.apply(account, 5L).isCompletedExceptionally());
        verifyNoInteractions(repository);
    }

    @Test
    public void onlyOffersExportForExistingTables() {
        try (final var controller = Robolectric.buildActivity(SchemeActivity.class, SchemeActivity.createIntent(RuntimeEnvironment.getApplication(), account, null))) {
            final var activity = controller.get();
            activity.setTheme(R.style.AppTheme);
            controller.setup();
            assertEquals(View.GONE, activity.findViewById(R.id.exportFile).getVisibility());
            assertEquals(View.VISIBLE, activity.findViewById(R.id.chooseFile).getVisibility());
            assertEquals(false, activity.findViewById(R.id.apply).isEnabled());
        }
    }

    private String format() {
        return SchemeFormatter.format(RuntimeEnvironment.getApplication(), viewModel.getState().getValue());
    }
}
