package it.niedermann.nextcloud.tables.features.importfile;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import android.app.Application;

import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.annotation.Config;
import org.robolectric.shadows.ShadowLooper;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CompletableFuture;

import it.niedermann.nextcloud.tables.database.entity.Account;
import it.niedermann.nextcloud.tables.database.entity.Column;
import it.niedermann.nextcloud.tables.database.model.EDataType;
import it.niedermann.nextcloud.tables.database.model.FullColumn;
import it.niedermann.nextcloud.tables.repository.ImportRepository;
import it.niedermann.nextcloud.tables.repository.importer.ColumnMapping;
import it.niedermann.nextcloud.tables.repository.importer.ImportColumn;
import it.niedermann.nextcloud.tables.repository.importer.ImportFile;
import it.niedermann.nextcloud.tables.repository.importer.ImportPreview;
import it.niedermann.nextcloud.tables.repository.importer.ImportResult;

@RunWith(RobolectricTestRunner.class)
@Config(application = Application.class, qualifiers = "en")
public class ImportViewModelTest {

    private static final ImportFile FILE = new ImportFile("Tasks.csv", "text/csv", new byte[0]);
    private static final ImportResult RESULT = new ImportResult(false, 1, 2, 0, 3, 0);

    private final Account account = new Account();
    private final ImportRepository repository = mock(ImportRepository.class);
    private final List<Account> synchronizedAccounts = new ArrayList<>();
    private ImportViewModel viewModel;

    @Before
    public void setup() {
        viewModel = new ImportViewModel(RuntimeEnvironment.getApplication(), repository, synchronizedAccounts::add);
        when(repository.createTable(any(), any())).thenReturn(CompletableFuture.completedFuture(7L));
        when(repository.deleteTable(any(), anyLong())).thenReturn(CompletableFuture.completedFuture(null));
        when(repository.getPreview(any(), anyLong(), any())).thenReturn(CompletableFuture.completedFuture(new ImportPreview(
                List.of(new ImportColumn("Name", EDataType.TEXT_LINE, 5L), new ImportColumn("Done", EDataType.DATETIME, null)), List.of())));
        when(repository.importFile(any(), anyLong(), any(), any())).thenReturn(CompletableFuture.completedFuture(RESULT));
    }

    @Test
    public void importsWithChangedMapping() {
        viewModel.openFile(account, 3L, true, FILE).join();
        ShadowLooper.idleMainLooper();
        viewModel.setMapping(1, new ColumnMapping.Create("Done", EDataType.SELECTION_CHECK));
        assertEquals(RESULT, viewModel.startImport(account).join());

        verify(repository).importFile(account, 3, FILE, List.of(new ColumnMapping.Existing(5, "Name"), new ColumnMapping.Create("Done", EDataType.SELECTION_CHECK)));
        verify(repository, never()).createTable(any(), any());
        assertEquals(List.of(account), synchronizedAccounts);

        viewModel.onCleared();
        verify(repository, never()).deleteTable(any(), anyLong());
    }

    @Test
    public void deletesNewTableIfNothingHasBeenImported() {
        viewModel.openFile(account, null, true, FILE).join();
        viewModel.openFile(account, null, true, FILE).join();
        verify(repository).createTable(account, "Tasks");

        viewModel.onCleared();
        verify(repository).deleteTable(account, 7);
    }

    @Test
    public void keepsNewTableEvenIfTheResponseGetsLost() {
        when(repository.importFile(any(), anyLong(), any(), any())).thenReturn(CompletableFuture.failedFuture(new IllegalStateException()));
        viewModel.openFile(account, null, true, FILE).join();
        ShadowLooper.idleMainLooper();
        assertTrue(viewModel.startImport(account).isCompletedExceptionally());

        viewModel.onCleared();
        verify(repository, never()).deleteTable(any(), anyLong());
        assertEquals("The rows might have been imported", List.of(account), synchronizedAccounts);
    }

    @Test
    public void offersTargetsAndDisplaysResult() {
        final var column = new Column();
        column.setRemoteId(5L);
        column.setTitle("Name");
        final var existing = List.of(new FullColumn(column));
        assertEquals(List.of(new ColumnMapping.Ignore(), new ColumnMapping.Existing(5, "Name")), ImportActivity.getOptions("Done", existing, false));
        assertTrue(ImportActivity.getOptions("Done", existing, true).contains(new ColumnMapping.Create("Done", EDataType.SELECTION_CHECK)));

        final var context = RuntimeEnvironment.getApplication();
        assertEquals("New rows: 2\nNew columns: 1\nValues that did not match their column and were left empty: 3", ImportActivity.getMessage(context, RESULT));
        assertTrue(ImportActivity.getMessage(context, new ImportResult(true, 0, 0, 0, 0, 0)).contains("background"));
    }
}
