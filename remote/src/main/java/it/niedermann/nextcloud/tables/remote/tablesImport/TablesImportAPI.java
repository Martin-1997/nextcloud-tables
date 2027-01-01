package it.niedermann.nextcloud.tables.remote.tablesImport;

import androidx.annotation.NonNull;

import okhttp3.MultipartBody;
import retrofit2.Call;
import retrofit2.http.Headers;
import retrofit2.http.Multipart;
import retrofit2.http.POST;
import retrofit2.http.Part;
import retrofit2.http.Path;

/// Routes which are also used by the web app. In contrast to the public API they allow to send the file directly
/// and to assign its columns. They respond with plain JSON instead of an OCS envelope.
///
/// @since 2.2.0
public interface TablesImportAPI {

    String PART_FILE = "uploadfile";
    String PART_CREATE_MISSING_COLUMNS = "createMissingColumns";
    String PART_COLUMNS_CONFIG = "columnsConfig";

    @Multipart
    @Headers("OCS-APIRequest: true")
    @POST("importupload-preview/table/{tableId}")
    Call<ImportPreviewDto> preview(@Path("tableId") long tableId,
                                   @Part @NonNull MultipartBody.Part file);

    /// @param columnsConfig JSON array of [ImportColumnConfigDto], one for each column of the file
    @Multipart
    @Headers("OCS-APIRequest: true")
    @POST("v2/importupload/table/{tableId}")
    Call<ImportResponseDto> importFile(@Path("tableId") long tableId,
                                       @Part @NonNull MultipartBody.Part file,
                                       @Part @NonNull MultipartBody.Part createMissingColumns,
                                       @Part @NonNull MultipartBody.Part columnsConfig);
}
