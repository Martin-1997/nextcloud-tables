package it.niedermann.nextcloud.tables.features.history;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import android.app.Application;
import android.view.View;
import android.widget.FrameLayout;
import android.widget.TextView;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.annotation.Config;
import org.robolectric.shadows.ShadowLooper;

import java.time.Instant;
import java.util.List;
import java.util.concurrent.CompletableFuture;

import it.niedermann.nextcloud.tables.R;
import it.niedermann.nextcloud.tables.database.entity.Account;
import it.niedermann.nextcloud.tables.repository.ActivityRepository;
import it.niedermann.nextcloud.tables.repository.activity.Activity;
import it.niedermann.nextcloud.tables.repository.activity.ActivityPage;
import it.niedermann.nextcloud.tables.repository.activity.ActivityTarget;

@RunWith(RobolectricTestRunner.class)
@Config(application = Application.class, qualifiers = "en")
public class HistoryViewModelTest {

    private static final ActivityTarget TARGET = new ActivityTarget(ActivityTarget.Type.TABLE, 5, "Tasks");
    private static final Activity NEW = new Activity(9, "Bob created a row", Instant.now());
    private static final Activity OLD = new Activity(3, "Alice created a table", null);

    private final Account account = new Account();
    private final ActivityRepository repository = mock(ActivityRepository.class);
    private final HistoryViewModel viewModel = new HistoryViewModel(RuntimeEnvironment.getApplication(), repository);

    @Test
    public void appendsOlderActivities() {
        when(repository.getActivities(account, TARGET, ActivityRepository.LATEST)).thenReturn(CompletableFuture.completedFuture(new ActivityPage(List.of(NEW), 9L)));
        when(repository.getActivities(account, TARGET, 9)).thenReturn(CompletableFuture.completedFuture(new ActivityPage(List.of(OLD), null)));

        loadMore();
        assertEquals(new HistoryViewModel.State(List.of(NEW), 9L, false, null), viewModel.getState().getValue());
        loadMore();
        assertEquals(new HistoryViewModel.State(List.of(NEW, OLD), null, false, null), viewModel.getState().getValue());
        loadMore();
        verify(repository, times(2)).getActivities(any(), any(), anyLong());
    }

    @Test
    public void allowsToRetryAfterFailure() {
        when(repository.getActivities(account, TARGET, ActivityRepository.LATEST))
                .thenReturn(CompletableFuture.failedFuture(new IllegalStateException()))
                .thenReturn(CompletableFuture.completedFuture(new ActivityPage(List.of(NEW), null)));
        loadMore();
        assertNotNull(viewModel.getState().getValue().exception());
        loadMore();
        assertNull(viewModel.getState().getValue().exception());
        assertEquals(List.of(NEW), viewModel.getState().getValue().activities());
    }

    @Test
    public void displaysActivities() {
        final var intent = HistoryActivity.createIntent(RuntimeEnvironment.getApplication(), account, TARGET);
        try (final var controller = Robolectric.buildActivity(HistoryActivity.class, intent)) {
            final var activity = controller.get();
            activity.setTheme(R.style.AppTheme);
            controller.create();
            assertEquals("Activity", activity.getTitle().toString());

            final var adapter = new HistoryAdapter();
            adapter.submitList(List.of(NEW, OLD));
            final var holder = adapter.onCreateViewHolder(new FrameLayout(activity), 0);
            adapter.onBindViewHolder(holder, 0);
            assertEquals("Bob created a row", holder.itemView.<TextView>findViewById(R.id.text).getText().toString());
            assertTrue(holder.itemView.<TextView>findViewById(R.id.dateTime).length() > 0);
            adapter.onBindViewHolder(holder, 1);
            assertEquals(View.GONE, holder.itemView.findViewById(R.id.dateTime).getVisibility());
        }
    }

    private void loadMore() {
        viewModel.loadMore(account, TARGET);
        ShadowLooper.idleMainLooper();
    }
}
