package it.niedermann.nextcloud.tables.features.importfile;

import android.app.Application;
import android.net.Uri;
import android.provider.OpenableColumns;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.annotation.VisibleForTesting;
import androidx.lifecycle.AndroidViewModel;
import androidx.lifecycle.LiveData;
import androidx.lifecycle.MutableLiveData;

import java.io.ByteArrayOutputStream;
import java.io.FileNotFoundException;
import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CompletionException;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.function.Consumer;
import java.util.logging.Level;
import java.util.logging.Logger;

import it.niedermann.nextcloud.tables.database.entity.Account;
import it.niedermann.nextcloud.tables.repository.AccountRepository;
import it.niedermann.nextcloud.tables.repository.ImportRepository;
import it.niedermann.nextcloud.tables.repository.importer.ColumnMapping;
import it.niedermann.nextcloud.tables.repository.importer.ImportFile;
import it.niedermann.nextcloud.tables.repository.importer.ImportPreview;
import it.niedermann.nextcloud.tables.repository.importer.ImportResult;

/// Keeps the chosen file while the user assigns its columns
public class ImportViewModel extends AndroidViewModel {

    private static final Logger logger = Logger.getLogger(ImportViewModel.class.getSimpleName());

    private final ImportRepository importRepository;
    private final Consumer<Account> synchronize;
    private final ExecutorService fileExecutor = Executors.newSingleThreadExecutor();
    private final MutableLiveData<State> state = new MutableLiveData<>();
    private final MutableLiveData<Boolean> loading = new MutableLiveData<>(false);

    /// A table which has been created for this import and is still empty
    @Nullable
    private volatile CreatedTable emptyTable;
    private volatile boolean cleared = false;

    public ImportViewModel(@NonNull Application application) {
        this(application, new ImportRepository(application), account -> new AccountRepository(application)
                .scheduleSynchronization(account)
                .exceptionally(exception -> {
                    logger.log(Level.WARNING, "Could not synchronize after import", exception);
                    return null;
                }));
    }

    @VisibleForTesting
    ImportViewModel(@NonNull Application application, @NonNull ImportRepository importRepository, @NonNull Consumer<Account> synchronize) {
        super(application);
        this.importRepository = importRepository;
        this.synchronize = synchronize;
    }

    /// @return no value until a file has been chosen
    @NonNull
    public LiveData<State> getState() {
        return state;
    }

    @NonNull
    public LiveData<Boolean> isLoading() {
        return loading;
    }

    /// @param tableRemoteId `null` to create a new table
    @NonNull
    public CompletableFuture<Void> openFile(@NonNull Account account, @Nullable Long tableRemoteId, boolean canCreateColumns, @NonNull Uri uri) {
        return track(CompletableFuture.supplyAsync(() -> readFile(uri), fileExecutor)
                .thenCompose(file -> openFile(account, tableRemoteId, canCreateColumns, file)));
    }

    @NonNull
    @VisibleForTesting
    CompletableFuture<Void> openFile(@NonNull Account account, @Nullable Long tableRemoteId, boolean canCreateColumns, @NonNull ImportFile file) {
        return getTable(account, tableRemoteId, file)
                .thenCompose(remoteId -> importRepository.getPreview(account, remoteId, file)
                        .thenAccept(preview -> state.postValue(new State(remoteId, file, preview, preview.columns().stream()
                                .map(column -> ColumnMapping.suggest(column, canCreateColumns))
                                .toList()))));
    }

    @NonNull
    private CompletableFuture<Long> getTable(@NonNull Account account, @Nullable Long tableRemoteId, @NonNull ImportFile file) {
        if (tableRemoteId != null) {
            return CompletableFuture.completedFuture(tableRemoteId);
        }

        // The user might have chosen another file before
        final var previousTable = emptyTable;
        if (previousTable != null) {
            return CompletableFuture.completedFuture(previousTable.remoteId());
        }

        return importRepository.createTable(account, file.getTitle()).thenApply(remoteId -> {
            emptyTable = new CreatedTable(account, remoteId);
            if (cleared) {
                deleteEmptyTable();
            }
            return remoteId;
        });
    }

    public void setMapping(int column, @NonNull ColumnMapping mapping) {
        final var current = state.getValue();
        if (current != null) {
            final var mappings = new ArrayList<>(current.mappings());
            mappings.set(column, mapping);
            state.setValue(new State(current.tableRemoteId(), current.file(), current.preview(), List.copyOf(mappings)));
        }
    }

    @NonNull
    public CompletableFuture<ImportResult> startImport(@NonNull Account account) {
        final var current = state.getValue();
        if (current == null) {
            return CompletableFuture.failedFuture(new IllegalStateException("No file has been chosen"));
        }

        // The table might contain rows even if the response gets lost, so it must not be deleted anymore
        emptyTable = null;
        return track(importRepository.importFile(account, current.tableRemoteId(), current.file(), current.mappings())
                .whenComplete((result, exception) -> synchronize.accept(account)));
    }

    @Override
    protected void onCleared() {
        cleared = true;
        deleteEmptyTable();
        fileExecutor.shutdown();
        super.onCleared();
    }

    private void deleteEmptyTable() {
        final var table = emptyTable;
        if (table != null) {
            emptyTable = null;
            importRepository.deleteTable(table.account(), table.remoteId()).exceptionally(exception -> {
                logger.log(Level.WARNING, "Could not delete unused table", exception);
                return null;
            });
        }
    }

    @NonNull
    private <T> CompletableFuture<T> track(@NonNull CompletableFuture<T> future) {
        loading.postValue(true);
        return future.whenComplete((result, exception) -> loading.postValue(false));
    }

    @NonNull
    private ImportFile readFile(@NonNull Uri uri) {
        final var contentResolver = getApplication().getContentResolver();
        try (final var inputStream = contentResolver.openInputStream(uri)) {
            if (inputStream == null) {
                throw new FileNotFoundException();
            }

            final var content = new ByteArrayOutputStream();
            final var buffer = new byte[8_192];
            int length;
            while ((length = inputStream.read(buffer)) >= 0) {
                content.write(buffer, 0, length);
                if (content.size() > ImportFile.MAX_SIZE) {
                    throw new CompletionException(new FileTooLargeException());
                }
            }

            final var mimeType = Optional.ofNullable(contentResolver.getType(uri)).orElse("application/octet-stream");
            return new ImportFile(getFileName(uri), mimeType, content.toByteArray());
        } catch (IOException | SecurityException e) {
            throw new CompletionException(e);
        }
    }

    @NonNull
    private String getFileName(@NonNull Uri uri) {
        try (final var cursor = getApplication().getContentResolver().query(uri, new String[]{OpenableColumns.DISPLAY_NAME}, null, null, null)) {
            if (cursor != null && cursor.moveToFirst()) {
                final var name = cursor.getString(0);
                if (name != null && !name.isBlank()) {
                    return name;
                }
            }
        }
        return Optional.ofNullable(uri.getLastPathSegment()).filter(name -> !name.isBlank()).orElse("import");
    }

    /// @param mappings one for each column of the preview
    public record State(
            long tableRemoteId,
            @NonNull ImportFile file,
            @NonNull ImportPreview preview,
            @NonNull List<ColumnMapping> mappings
    ) {
    }

    private record CreatedTable(@NonNull Account account, long remoteId) {
    }

    public static class FileTooLargeException extends RuntimeException {
    }
}
