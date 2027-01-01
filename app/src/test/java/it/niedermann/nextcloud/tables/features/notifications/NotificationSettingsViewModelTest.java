package it.niedermann.nextcloud.tables.features.notifications;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoMoreInteractions;
import static org.mockito.Mockito.when;

import android.app.Application;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.annotation.Config;
import org.robolectric.shadows.ShadowLooper;

import java.util.Set;
import java.util.concurrent.CompletableFuture;

import it.niedermann.nextcloud.tables.database.entity.Account;
import it.niedermann.nextcloud.tables.repository.NotificationRepository;
import it.niedermann.nextcloud.tables.repository.notification.NotificationSetting;
import it.niedermann.nextcloud.tables.repository.share.ShareTarget;

@RunWith(RobolectricTestRunner.class)
@Config(application = Application.class)
public class NotificationSettingsViewModelTest {

    private static final ShareTarget TARGET = new ShareTarget(5, ShareTarget.Type.TABLE, "Tasks");

    private final Account account = new Account();
    private final NotificationRepository repository = mock(NotificationRepository.class);
    private final NotificationSettingsViewModel viewModel = new NotificationSettingsViewModel(RuntimeEnvironment.getApplication(), repository);

    @Test
    public void savesChangesImmediately() {
        load(Set.of(NotificationSetting.ASSIGNED));
        final var request = new CompletableFuture<Void>();
        when(repository.setEnabled(account, TARGET, NotificationSetting.CONTENT, true)).thenReturn(request);

        viewModel.setEnabled(account, TARGET, NotificationSetting.CONTENT, true);
        assertState(Set.of(NotificationSetting.ASSIGNED, NotificationSetting.CONTENT), Set.of(NotificationSetting.CONTENT));
        request.complete(null);
        ShadowLooper.idleMainLooper();
        assertState(Set.of(NotificationSetting.ASSIGNED, NotificationSetting.CONTENT), Set.of());
    }

    @Test
    public void displaysPreviousValueAfterFailure() {
        load(Set.of(NotificationSetting.ASSIGNED));
        when(repository.setEnabled(account, TARGET, NotificationSetting.ASSIGNED, false)).thenReturn(CompletableFuture.failedFuture(new IllegalStateException()));

        final var result = viewModel.setEnabled(account, TARGET, NotificationSetting.ASSIGNED, false);
        ShadowLooper.idleMainLooper();
        assertTrue(result.isCompletedExceptionally());
        assertState(Set.of(NotificationSetting.ASSIGNED), Set.of());
    }

    @Test
    public void ignoresChangesBeforeTheSettingsAreKnown() {
        viewModel.setEnabled(account, TARGET, NotificationSetting.ASSIGNED, true);
        verifyNoMoreInteractions(repository);
    }

    private void load(Set<NotificationSetting> enabled) {
        when(repository.getSettings(account, TARGET)).thenReturn(CompletableFuture.completedFuture(enabled));
        viewModel.load(account, TARGET);
        ShadowLooper.idleMainLooper();
        verify(repository).getSettings(account, TARGET);
        assertState(enabled, Set.of());
    }

    private void assertState(Set<NotificationSetting> enabled, Set<NotificationSetting> saving) {
        assertEquals(new NotificationSettingsViewModel.State(enabled, saving), viewModel.getState().getValue());
    }
}
