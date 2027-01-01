package it.niedermann.nextcloud.tables.features.transfer;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import android.app.Application;
import android.content.Context;
import android.view.View;

import androidx.appcompat.view.ContextThemeWrapper;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.annotation.Config;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CompletableFuture;

import it.niedermann.nextcloud.tables.R;
import it.niedermann.nextcloud.tables.database.entity.Account;
import it.niedermann.nextcloud.tables.database.entity.Table;
import it.niedermann.nextcloud.tables.features.main.TableContextPopupMenu;
import it.niedermann.nextcloud.tables.repository.SearchRepository;
import it.niedermann.nextcloud.tables.repository.ShareRepository;
import it.niedermann.nextcloud.tables.repository.share.ShareTarget;

@RunWith(RobolectricTestRunner.class)
@Config(application = Application.class)
public class TransferTableViewModelTest {

    private static final ShareTarget TABLE = new ShareTarget(5, ShareTarget.Type.TABLE, "Tasks");

    private final Account account = new Account();
    private final List<String> calls = new ArrayList<>();
    private final ShareRepository shareRepository = mock(ShareRepository.class);

    @Test
    public void synchronizesBeforeAndAfterTheTransfer() {
        when(shareRepository.transferTable(account, 5, "bob")).thenAnswer(invocation -> {
            calls.add("transfer");
            return CompletableFuture.completedFuture(null);
        });
        createViewModel(CompletableFuture.completedFuture(null)).transfer(account, TABLE, "bob").join();
        assertEquals(List.of("sync", "transfer", "sync"), calls);
    }

    @Test
    public void transfersApplications() {
        when(shareRepository.transferApplication(account, 5, "bob")).thenReturn(CompletableFuture.completedFuture(null));
        final var application = new ShareTarget(5, ShareTarget.Type.APPLICATION, "Tasks");
        createViewModel(CompletableFuture.completedFuture(null)).transfer(account, application, "bob").join();
        verify(shareRepository).transferApplication(account, 5, "bob");
        verify(shareRepository, never()).transferTable(any(), anyLong(), any());
    }

    @Test
    public void doesNotTransferIfLocalChangesCouldNotBeSent() {
        final var result = createViewModel(CompletableFuture.failedFuture(new IllegalStateException())).transfer(account, TABLE, "bob");
        assertTrue(result.isCompletedExceptionally());
        verify(shareRepository, never()).transferTable(any(), anyLong(), any());
        assertEquals(List.of("sync"), calls);
    }

    @Test
    public void isOnlyOfferedToTheOwner() {
        final var table = new Table();
        table.setRemoteId(5L);
        assertTrue(isOffered(table));
        table.setShared(true);
        assertEquals(false, isOffered(table));
        table.setShared(false);
        table.setRemoteId(null);
        assertEquals("Not synchronized yet", false, isOffered(table));
    }

    private static boolean isOffered(Table table) {
        final Context context = new ContextThemeWrapper(RuntimeEnvironment.getApplication(), R.style.AppTheme);
        return new TableContextPopupMenu(context, new View(context), table).getMenu().findItem(R.id.transfer_table).isVisible();
    }

    private TransferTableViewModel createViewModel(CompletableFuture<Void> synchronization) {
        return new TransferTableViewModel(RuntimeEnvironment.getApplication(), shareRepository, mock(SearchRepository.class), account -> {
            calls.add("sync");
            return synchronization;
        });
    }
}
