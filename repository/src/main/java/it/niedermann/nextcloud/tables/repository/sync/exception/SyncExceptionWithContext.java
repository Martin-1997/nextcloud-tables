package it.niedermann.nextcloud.tables.repository.sync.exception;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import java.io.Serializable;
import java.util.Arrays;
import java.util.Map;
import java.util.concurrent.CompletionException;

import it.niedermann.nextcloud.tables.database.entity.AbstractEntity;
import it.niedermann.nextcloud.tables.database.entity.AbstractRemoteEntity;
import it.niedermann.nextcloud.tables.database.entity.Account;

public abstract class SyncExceptionWithContext extends CompletionException implements Serializable {

    public SyncExceptionWithContext(@Nullable Throwable cause) {
        super(cause);
    }

    @Nullable
    @Override
    public String getMessage() {
        final var sb = new StringBuilder("\n")
                .append("\n")
                .append("┌── Context ────────────────────────────────────────────────────────────────────\n")
                .append("│\n");

        for (final var entry : getAttributes().entrySet()) {
            sb.append("│   ").append(entry.getKey()).append(": ").append(describe(entry.getValue())).append("\n");
        }

        return sb
                .append("│\n")
                .append("└───────────────────────────────────────────────────────────────────────────────\n")
                .append("\n")
                .toString();
    }

    /// Error reports are often pasted into public issues. Therefore they must neither contain names nor the content of tables.
    @NonNull
    private static String describe(@Nullable Serializable value) {
        if (value instanceof Account account) {
            return "id=" + account.getId() + ", tablesVersion=" + account.getTablesVersion() + ", nextcloudVersion=" + account.getNextcloudVersion();
        } else if (value instanceof AbstractRemoteEntity entity) {
            return "id=" + entity.getId() + ", remoteId=" + entity.getRemoteId() + ", status=" + entity.getStatus();
        } else if (value instanceof AbstractEntity entity) {
            return "id=" + entity.getId();
        } else if (value instanceof Number || value instanceof Enum<?>) {
            return value.toString();
        }
        return "(hidden)";
    }

    @NonNull
    public abstract Map<String, Serializable> getAttributes();

    /// @noinspection UnusedReturnValue
    /// because it is thrown
    @NonNull
    public abstract SyncExceptionWithContext provide(@Nullable Serializable value);

    /// @see #provide(Serializable)
    @NonNull
    public final SyncExceptionWithContext provide(@Nullable Serializable... values) {
        if (values != null) {
            Arrays.stream(values).forEach(this::provide);
        }

        return this;
    }

    @NonNull
    @Override
    public StackTraceElement[] getStackTrace() {
        return new StackTraceElement[]{};
    }

    @NonNull
    @Override
    public synchronized Throwable fillInStackTrace() {
        return this;
    }
}
