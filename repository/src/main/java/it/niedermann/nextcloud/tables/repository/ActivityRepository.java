package it.niedermann.nextcloud.tables.repository;

import android.content.Context;

import androidx.annotation.AnyThread;
import androidx.annotation.NonNull;
import androidx.annotation.VisibleForTesting;

import java.net.HttpURLConnection;
import java.time.DateTimeException;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CompletionException;

import it.niedermann.nextcloud.tables.database.entity.Account;
import it.niedermann.nextcloud.tables.remote.RequestHelper;
import it.niedermann.nextcloud.tables.remote.ocs.model.OcsActivity;
import it.niedermann.nextcloud.tables.repository.activity.Activity;
import it.niedermann.nextcloud.tables.repository.activity.ActivityPage;
import it.niedermann.nextcloud.tables.repository.activity.ActivityTarget;

/// Provides the entries of the Activity app of the server
public class ActivityRepository {

    /// Passed as position to start with the latest activity
    public static final long LATEST = 0;
    @VisibleForTesting
    static final int PAGE_SIZE = 50;
    /// The server can not filter by table or view, so other activities have to be skipped
    private static final int MAX_REQUESTS = 5;

    private final RequestHelper requestHelper;
    private final ServerErrorHandler serverErrorHandler;

    public ActivityRepository(@NonNull Context context) {
        this(context, new RequestHelper(context));
    }

    @VisibleForTesting
    public ActivityRepository(@NonNull Context context, @NonNull RequestHelper requestHelper) {
        this.requestHelper = requestHelper;
        this.serverErrorHandler = new ServerErrorHandler(context.getApplicationContext());
    }

    /// The result might be empty even if there are older activities
    ///
    /// @param since [#LATEST] or [ActivityPage#next()] of the previous page
    @AnyThread
    @NonNull
    public CompletableFuture<ActivityPage> getActivities(@NonNull Account account, @NonNull ActivityTarget target, long since) {
        return getActivities(account, target, since, List.of(), MAX_REQUESTS);
    }

    @NonNull
    private CompletableFuture<ActivityPage> getActivities(@NonNull Account account,
                                                          @NonNull ActivityTarget target,
                                                          long since,
                                                          @NonNull List<Activity> previous,
                                                          int remainingRequests) {
        return requestPage(account, target, since).thenCompose(page -> {
            final var activities = new ArrayList<>(previous);
            page.stream().filter(target::matches).map(ActivityRepository::toActivity).forEach(activities::add);

            if (page.size() < PAGE_SIZE) {
                return CompletableFuture.completedFuture(new ActivityPage(List.copyOf(activities), null));
            }

            final var next = page.get(page.size() - 1).id();
            return activities.size() >= PAGE_SIZE || remainingRequests <= 1
                    ? CompletableFuture.completedFuture(new ActivityPage(List.copyOf(activities), next))
                    : getActivities(account, target, next, activities, remainingRequests - 1);
        });
    }

    @NonNull
    private CompletableFuture<List<OcsActivity>> requestPage(@NonNull Account account, @NonNull ActivityTarget target, long since) {
        return requestHelper.executeOcsRequest(account, api -> target.type() == ActivityTarget.Type.ROW
                        ? api.getActivitiesOfObject("tables_row", target.remoteId(), since, PAGE_SIZE)
                        : api.getActivities("tables", since, PAGE_SIZE))
                .thenApply(response -> {
                    if (response.code() == HttpURLConnection.HTTP_NOT_MODIFIED) {
                        // This is how the server responds if there are no further activities
                        return List.of();
                    }

                    if (!response.isSuccessful()) {
                        throw new CompletionException(serverErrorHandler
                                .responseToException(response, "Could not fetch activities", false)
                                .orElseThrow());
                    }

                    return Optional.ofNullable(response.body())
                            .map(body -> body.ocs().data())
                            .orElseThrow(() -> new CompletionException(new NullPointerException("Response body was null")));
                });
    }

    @NonNull
    private static Activity toActivity(@NonNull OcsActivity activity) {
        final var subject = Optional.ofNullable(activity.subject()).orElse("");
        final var text = Optional.ofNullable(activity.message())
                .filter(message -> !message.isBlank())
                .map(message -> subject + "\n" + message)
                .orElse(subject);
        return new Activity(activity.id(), text, toInstant(activity).orElse(null));
    }

    @NonNull
    private static Optional<Instant> toInstant(@NonNull OcsActivity activity) {
        try {
            return Optional.ofNullable(activity.datetime()).map(OffsetDateTime::parse).map(OffsetDateTime::toInstant);
        } catch (DateTimeException e) {
            return Optional.empty();
        }
    }
}
