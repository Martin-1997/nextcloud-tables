package it.niedermann.nextcloud.tables.repository;

import android.content.Context;

import androidx.annotation.AnyThread;
import androidx.annotation.NonNull;
import androidx.annotation.VisibleForTesting;

import com.google.gson.Gson;
import com.google.gson.JsonElement;
import com.google.gson.JsonParseException;
import com.google.gson.JsonParser;

import java.io.IOException;
import java.net.HttpURLConnection;
import java.util.List;
import java.util.Optional;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CompletionException;

import it.niedermann.nextcloud.tables.database.entity.Account;
import it.niedermann.nextcloud.tables.database.model.EDataType;
import it.niedermann.nextcloud.tables.remote.RequestHelper;
import it.niedermann.nextcloud.tables.remote.tablesImport.ImportColumnConfigDto;
import it.niedermann.nextcloud.tables.remote.tablesImport.ImportPreviewDto;
import it.niedermann.nextcloud.tables.remote.tablesImport.ImportResponseDto;
import it.niedermann.nextcloud.tables.remote.tablesImport.TablesImportAPI;
import it.niedermann.nextcloud.tables.remote.tablesV2.TablesV2API;
import it.niedermann.nextcloud.tables.repository.importer.ColumnMapping;
import it.niedermann.nextcloud.tables.repository.importer.ImportColumn;
import it.niedermann.nextcloud.tables.repository.importer.ImportFile;
import it.niedermann.nextcloud.tables.repository.importer.ImportPreview;
import it.niedermann.nextcloud.tables.repository.importer.ImportResult;
import it.niedermann.nextcloud.tables.repository.share.RequestRejectedException;
import okhttp3.MediaType;
import okhttp3.MultipartBody;
import okhttp3.RequestBody;
import retrofit2.Response;

/// Imports files with the help of the server, which is therefore required to be reachable.
/// The imported rows are available on this device after the next synchronization.
public class ImportRepository {

    private static final String DEFAULT_EMOJI = "📄";

    private final Gson gson = new Gson();
    private final RequestHelper requestHelper;
    private final ServerErrorHandler serverErrorHandler;

    public ImportRepository(@NonNull Context context) {
        this(context, new RequestHelper(context));
    }

    @VisibleForTesting
    public ImportRepository(@NonNull Context context, @NonNull RequestHelper requestHelper) {
        this.requestHelper = requestHelper;
        this.serverErrorHandler = new ServerErrorHandler(context.getApplicationContext());
    }

    /// The server is only able to import into tables which already exist
    ///
    /// @return the remote ID of the new table
    @AnyThread
    @NonNull
    public CompletableFuture<Long> createTable(@NonNull Account account, @NonNull String title) {
        return requestHelper.executeTablesV2Request(account, api -> api.createTable(title, "", DEFAULT_EMOJI, TablesV2API.DEFAULT_TABLES_TEMPLATE))
                .thenApply(response -> getBody(response).ocs.data.remoteId());
    }

    @AnyThread
    @NonNull
    public CompletableFuture<Void> deleteTable(@NonNull Account account, long tableRemoteId) {
        return requestHelper.executeTablesV2Request(account, api -> api.deleteTable(tableRemoteId))
                .thenAccept(this::getBody);
    }

    @AnyThread
    @NonNull
    public CompletableFuture<ImportPreview> getPreview(@NonNull Account account, long tableRemoteId, @NonNull ImportFile file) {
        return requestHelper.executeImportRequest(account, api -> api.preview(tableRemoteId, getFilePart(file)))
                .thenApply(response -> toPreview(getBody(response)));
    }

    /// @param mappings one for each column of the file
    @AnyThread
    @NonNull
    public CompletableFuture<ImportResult> importFile(@NonNull Account account,
                                                      long tableRemoteId,
                                                      @NonNull ImportFile file,
                                                      @NonNull List<ColumnMapping> mappings) {
        final var createColumns = mappings.stream().anyMatch(ColumnMapping.Create.class::isInstance);
        final var config = gson.toJson(mappings.stream().map(ImportRepository::toConfig).toList());
        return requestHelper.executeImportRequest(account, api -> api.importFile(
                        tableRemoteId,
                        getFilePart(file),
                        MultipartBody.Part.createFormData(TablesImportAPI.PART_CREATE_MISSING_COLUMNS, createColumns ? "1" : "0"),
                        MultipartBody.Part.createFormData(TablesImportAPI.PART_COLUMNS_CONFIG, config)))
                .thenApply(response -> toResult(getBody(response)));
    }

    @NonNull
    private static MultipartBody.Part getFilePart(@NonNull ImportFile file) {
        return MultipartBody.Part.createFormData(TablesImportAPI.PART_FILE, file.name(), RequestBody.create(file.content(), MediaType.parse(file.mimeType())));
    }

    @NonNull
    private static ImportPreview toPreview(@NonNull ImportPreviewDto dto) {
        final var columns = Optional.ofNullable(dto.columns()).orElse(List.of()).stream()
                .map(column -> new ImportColumn(
                        Optional.ofNullable(column.title()).orElse(""),
                        EDataType.findByType(column.type(), column.subtype()),
                        column.id()))
                .toList();
        final var rows = Optional.ofNullable(dto.rows()).orElse(List.of()).stream()
                .map(row -> row.stream().map(ImportRepository::toText).toList())
                .toList();
        return new ImportPreview(columns, rows);
    }

    @NonNull
    private static String toText(@NonNull JsonElement value) {
        if (value.isJsonNull()) {
            return "";
        }
        return value.isJsonPrimitive() ? value.getAsString() : value.toString();
    }

    @NonNull
    private static ImportColumnConfigDto toConfig(@NonNull ColumnMapping mapping) {
        return switch (mapping) {
            case ColumnMapping.Ignore ignore -> ImportColumnConfigDto.ignore();
            case ColumnMapping.Existing existing ->
                    ImportColumnConfigDto.existing(existing.remoteId(), existing.title());
            case ColumnMapping.Create create ->
                    ImportColumnConfigDto.create(create.title(), create.dataType().getType(), create.dataType().getSubType().orElse(""));
        };
    }

    @NonNull
    private static ImportResult toResult(@NonNull ImportResponseDto dto) {
        final var result = dto.result();
        return result == null
                ? new ImportResult(true, 0, 0, 0, 0, 0)
                : new ImportResult(false, result.createdColumnsCount(), result.insertedRowsCount(), result.updatedRowsCount(), result.errorsParsingCount(), result.errorsCount());
    }

    @NonNull
    private <T> T getBody(@NonNull Response<T> response) {
        if (response.isSuccessful()) {
            final var body = response.body();
            if (body == null) {
                throw new CompletionException(new NullPointerException("Response body was null"));
            }
            return body;
        }

        if (response.code() == HttpURLConnection.HTTP_BAD_REQUEST) {
            final var message = getMessage(response);
            if (message.isPresent()) {
                throw new CompletionException(new RequestRejectedException(message.get()));
            }
        }

        throw new CompletionException(serverErrorHandler
                .responseToException(response, "Could not import file", false)
                .orElseThrow());
    }

    @NonNull
    private static Optional<String> getMessage(@NonNull Response<?> response) {
        try (final var errorBody = response.errorBody()) {
            if (errorBody == null) {
                return Optional.empty();
            }
            return Optional.of(JsonParser.parseString(errorBody.string()).getAsJsonObject().get("message").getAsString())
                    .filter(message -> !message.isBlank());
        } catch (IOException | JsonParseException | IllegalStateException | NullPointerException |
                 UnsupportedOperationException | ClassCastException e) {
            return Optional.empty();
        }
    }
}
