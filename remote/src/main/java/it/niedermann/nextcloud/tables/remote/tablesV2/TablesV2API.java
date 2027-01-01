package it.niedermann.nextcloud.tables.remote.tablesV2;


import static java.time.temporal.ChronoField.DAY_OF_MONTH;
import static java.time.temporal.ChronoField.HOUR_OF_DAY;
import static java.time.temporal.ChronoField.MINUTE_OF_HOUR;
import static java.time.temporal.ChronoField.MONTH_OF_YEAR;
import static java.time.temporal.ChronoField.YEAR;

import it.niedermann.nextcloud.tables.remote.tablesV2.model.ContextIdV2Dto;
import it.niedermann.nextcloud.tables.remote.tablesV2.model.ContextRequestV2Dto;
import it.niedermann.nextcloud.tables.remote.tablesV2.model.ContextV2Dto;
import it.niedermann.nextcloud.tables.remote.tablesV2.model.TransferContextRequestV2Dto;
import it.niedermann.nextcloud.tables.remote.tablesV2.model.CreateLinkShareRequestV2Dto;
import it.niedermann.nextcloud.tables.remote.tablesV2.model.InitV2Dto;
import android.util.Range;

import androidx.annotation.NonNull;

import com.google.gson.JsonElement;
import com.nextcloud.android.sso.model.ocs.OcsResponse;

import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeFormatterBuilder;
import java.time.format.SignStyle;
import java.util.List;

import it.niedermann.nextcloud.tables.remote.tablesV2.model.ColumnV2Dto;
import it.niedermann.nextcloud.tables.remote.tablesV2.model.CreateColumnResponseV2Dto;
import it.niedermann.nextcloud.tables.remote.tablesV2.model.CreateRowResponseV2Dto;
import it.niedermann.nextcloud.tables.remote.tablesV2.model.CreateRowV2Dto;
import it.niedermann.nextcloud.tables.remote.tablesV2.model.ENodeCollectionV2Dto;
import it.niedermann.nextcloud.tables.remote.tablesV2.model.ENodeTypeV2Dto;
import it.niedermann.nextcloud.tables.remote.tablesV2.model.NotificationConfigV2Dto;
import it.niedermann.nextcloud.tables.remote.tablesV2.model.PreviewSchemeRequestV2Dto;
import it.niedermann.nextcloud.tables.remote.tablesV2.model.SchemeV2Dto;
import it.niedermann.nextcloud.tables.remote.tablesV2.model.SetConfigRequestV2Dto;
import it.niedermann.nextcloud.tables.remote.tablesV2.model.TableV2Dto;
import it.niedermann.nextcloud.tables.remote.tablesV2.model.TransferTableRequestV2Dto;
import it.niedermann.nextcloud.tables.remote.tablesV2.model.columns.CreateDateTimeColumnV2Dto;
import it.niedermann.nextcloud.tables.remote.tablesV2.model.columns.CreateNumberColumnV2Dto;
import it.niedermann.nextcloud.tables.remote.tablesV2.model.columns.CreateSelectionCheckColumnV2Dto;
import it.niedermann.nextcloud.tables.remote.tablesV2.model.columns.CreateSelectionColumnV2Dto;
import it.niedermann.nextcloud.tables.remote.tablesV2.model.columns.CreateTextColumnV2Dto;
import it.niedermann.nextcloud.tables.remote.tablesV2.model.columns.CreateUserGroupColumnV2Dto;
import retrofit2.Call;
import retrofit2.http.Body;
import retrofit2.http.DELETE;
import retrofit2.http.GET;
import retrofit2.http.POST;
import retrofit2.http.PUT;
import retrofit2.http.Path;
import retrofit2.http.Query;

/**
 * @link <a href="https://petstore.swagger.io/?url=https://raw.githubusercontent.com/nextcloud/tables/refs/heads/main/openapi.json">Tables REST API</a>
 */
@SuppressWarnings("unused")
public interface TablesV2API {

    String DEFAULT_TABLES_TEMPLATE = "custom";

    // Meta data properties like `createdAt` or `lastEditAt`
    DateTimeFormatter FORMATTER_PROPERTIES_DATE_TIME = new DateTimeFormatterBuilder()
            .parseCaseInsensitive()
            .append(DateTimeFormatter.ISO_LOCAL_DATE)
            .appendLiteral(' ')
            .append(DateTimeFormatter.ISO_LOCAL_TIME)
            .toFormatter();

    // Content (e. g. data payload)
    DateTimeFormatter FORMATTER_DATA_DATE = new DateTimeFormatterBuilder()
            .appendValue(YEAR, 4, 4, SignStyle.EXCEEDS_PAD)
            .appendLiteral('-')
            .appendValue(MONTH_OF_YEAR, 2)
            .appendLiteral('-')
            .appendValue(DAY_OF_MONTH, 2)
            .toFormatter();
    DateTimeFormatter FORMATTER_DATA_TIME = new DateTimeFormatterBuilder()
            .appendValue(HOUR_OF_DAY, 2)
            .appendLiteral(':')
            .appendValue(MINUTE_OF_HOUR, 2)
            .toFormatter();
    DateTimeFormatter FORMATTER_DATA_DATE_TIME = new DateTimeFormatterBuilder()
            .parseCaseInsensitive()
            .append(FORMATTER_DATA_DATE)
            .appendLiteral(' ')
            .append(FORMATTER_DATA_TIME)
            .toFormatter();

    /// The value of a `number/progress` cell is assumed to be a within this range.
    /// TODO [Create issue](https://github.com/nextcloud/deck/issues/new?template=Feature_request.md) to clarify and document this behavior.
    Range<Integer> ASSUMED_COLUMN_NUMBER_PROGRESS_DEFAULT_MAX_VALUE = new Range<>(0, 100);

    /// The assumed stars count of a `number/stars` cell.
    /// TODO [Create issue](https://github.com/nextcloud/deck/issues/new?template=Feature_request.md) to clarify and document this behavior.
    int ASSUMED_COLUMN_NUMBER_STARS_MAX_VALUE = 5;
    /* ****************************************************************************************** *

     * api_general                                                                                *
     * ****************************************************************************************** */

    /**
     * @since 0.8.0
     */
    @GET("init?format=json")
    Call<OcsResponse<InitV2Dto>> init();

    /* ****************************************************************************************** *
     * api_tables                                                                                 *
     * ****************************************************************************************** */

    /**
     * @since 0.8.0
     */
    @GET("tables?format=json")
    Call<OcsResponse<List<TableV2Dto>>> getTables();

//    See https://github.com/nextcloud/tables/issues/1180#issuecomment-2376202656
//
//    /**
//     * @since 0.8.0
//     */
//    @GET("tables?format=json")
//    Call<OcsResponse<List<Table>>> getTables(@Query("limit") int limit,
//                                             @Query("offset") int offset);

    /**
     * @since 0.8.0
     */
    @POST("tables?format=json")
    Call<OcsResponse<TableV2Dto>> createTable(@Query("title") @NonNull String title,
                                              @Query("description") @NonNull String description,
                                              @Query("emoji") @NonNull String emoji,
                                              @Query("template") @NonNull String template);

    /**
     * @since 0.8.0
     */
    @GET("tables/{tableId}?format=json")
    Call<OcsResponse<TableV2Dto>> getTable(@Path("tableId") long tableId);

    /// @param archived `1` for `true`, `0` for `false`
    /// @since 0.8.0
    @PUT("tables/{tableId}?format=json")
    Call<OcsResponse<TableV2Dto>> updateTable(@Path("tableId") long tableId,
                                              @Query("title") @NonNull String title,
                                              @Query("emoji") @NonNull String emoji,
                                              @Query("archived") int archived,
                                              @Query("description") @NonNull String description);

    /// @param columnSettings JSON array of [it.niedermann.nextcloud.tables.remote.tablesV2.model.ColumnOrderV2Dto]
    /// @since 2.1.0
    @PUT("tables/{tableId}?format=json")
    Call<OcsResponse<TableV2Dto>> updateColumnOrder(@Path("tableId") long tableId,
                                                    @Query("columnSettings") @NonNull String columnSettings);

    /**
     * @since 0.8.0
     */
    @DELETE("tables/{tableId}?format=json")
    Call<OcsResponse<TableV2Dto>> deleteTable(@Path("tableId") long tableId);

    /// @since 0.8.0
    @PUT("tables/{tableId}/transfer?format=json")
    Call<OcsResponse<TableV2Dto>> transferTable(@Path("tableId") long tableId,
                                                @Body @NonNull TransferTableRequestV2Dto newOwner);

    /// @since 0.8.0
    @GET("tables/scheme/{tableId}?format=json")
    Call<OcsResponse<SchemeV2Dto>> getScheme(@Path("tableId") long tableId);

    /// @since 0.8.0
    @POST("tables/scheme?format=json")
    Call<OcsResponse<TableV2Dto>> createTableFromScheme(@Body @NonNull SchemeV2Dto scheme);

    /// @since 2.3.0
    @POST("tables/{tableId}/scheme/preview-changes?format=json")
    Call<OcsResponse<SchemeV2Dto>> previewSchemeChanges(@Path("tableId") long tableId,
                                                        @Body @NonNull PreviewSchemeRequestV2Dto scheme);

    /// @param changes contains the changes of the preview instead of the whole scheme
    /// @since 2.3.0
    @POST("tables/{tableId}/scheme/import?format=json")
    Call<OcsResponse<JsonElement>> importScheme(@Path("tableId") long tableId,
                                                @Body @NonNull SchemeV2Dto changes);

    /* ****************************************************************************************** *
     * api_columns                                                                                *
     * ****************************************************************************************** */

    /**
     * @since 0.8.0
     */
    @GET("columns/{nodeType}/{nodeId}?format=json")
    Call<OcsResponse<List<ColumnV2Dto>>> getColumns(@Path("nodeType") @NonNull ENodeTypeV2Dto nodeType,
                                                    @Path("nodeId") long nodeId);

    /**
     * @since 0.8.0
     */
    @GET("columns/{columnRemoteId}?format=json")
    Call<OcsResponse<ColumnV2Dto>> getColumn(@Path("columnRemoteId") long columnId);

    /**
     * @since 0.8.0
     */
    @POST("columns/number?format=json")
    Call<OcsResponse<CreateColumnResponseV2Dto>> createNumberColumn(@Body @NonNull CreateNumberColumnV2Dto column);

    /**
     * @since 0.8.0
     */
    @POST("columns/text?format=json")
    Call<OcsResponse<CreateColumnResponseV2Dto>> createTextColumn(@Body @NonNull CreateTextColumnV2Dto column);

    /**
     * @since 0.8.0
     */
    @POST("columns/selection?format=json")
    Call<OcsResponse<CreateColumnResponseV2Dto>> createSelectionColumn(@Body @NonNull CreateSelectionColumnV2Dto column);

    /**
     * @since 0.8.0
     */
    @POST("columns/selection?format=json")
    Call<OcsResponse<CreateColumnResponseV2Dto>> createSelectionCheckColumn(@Body @NonNull CreateSelectionCheckColumnV2Dto column);

    /**
     * @since 0.8.0
     */
    @POST("columns/datetime?format=json")
    Call<OcsResponse<CreateColumnResponseV2Dto>> createDateTimeColumn(@Body @NonNull CreateDateTimeColumnV2Dto column);

    /**
     * @since 0.8.0
     */
    @POST("columns/usergroup?format=json")
    Call<OcsResponse<CreateColumnResponseV2Dto>> createUserGroupColumn(@Body @NonNull CreateUserGroupColumnV2Dto column);

    /* ****************************************************************************************** *
     * api_favorite                                                                               *
     * ****************************************************************************************** */

    /// @param nodeTypeId from [ENodeTypeV2Dto#id]
    @POST("favorites/{nodeType}/{nodeId}")
    Call<OcsResponse<JsonElement>> setFavorite(@Path("nodeType") int nodeTypeId,
                                     @Path("nodeId") long nodeId);

    /// @param nodeTypeId from [ENodeTypeV2Dto#id]
    @DELETE("favorites/{nodeType}/{nodeId}")
    Call<OcsResponse<JsonElement>> unsetFavorite(@Path("nodeType") int nodeTypeId,
                                       @Path("nodeId") long nodeId);

    /* ****************************************************************************************** *
     * context                                                                                    *
     * ****************************************************************************************** */

    /* ****************************************************************************************** *
     * rowocs                                                                                     *
     * ****************************************************************************************** */

    /**
     * @since 0.8.0
     */
    @POST("{nodeCollection}/{nodeId}/rows?format=json")
    Call<OcsResponse<CreateRowResponseV2Dto>> createRow(
            @Path("nodeCollection") @NonNull ENodeCollectionV2Dto nodeCollection,
            @Path("nodeId") long tableId,
            @Body @NonNull CreateRowV2Dto data);

    /* ****************************************************************************************** *
     * api_shares                                                                                 *
     * ****************************************************************************************** */

    /// The URL of the response is not reliable, use the token instead.
    @POST("{nodeCollection}/{nodeId}/share?format=json")
    Call<OcsResponse<JsonElement>> createLinkShare(@Path("nodeCollection") @NonNull ENodeCollectionV2Dto nodeCollection,
                                                   @Path("nodeId") long nodeId,
                                                   @Body @NonNull CreateLinkShareRequestV2Dto share);

    /* ****************************************************************************************** *
     * config                                                                                     *
     * ****************************************************************************************** */

    /// @since 2.2.1
    @GET("config/{nodeType}/{nodeId}?format=json")
    Call<OcsResponse<NotificationConfigV2Dto>> getNotificationConfig(@Path("nodeType") @NonNull ENodeTypeV2Dto nodeType,
                                                                     @Path("nodeId") long nodeId);

    /// @param key for example `table:5:notify-row`
    /// @since 2.2.1
    @POST("config/{key}?format=json")
    Call<OcsResponse<JsonElement>> setConfig(@Path("key") @NonNull String key,
                                             @Body @NonNull SetConfigRequestV2Dto value);

    /// Applications are called contexts in the API
    ///
    /// @since 0.8.0
    @GET("contexts?format=json")
    Call<OcsResponse<List<ContextV2Dto>>> getContexts();

    /// @since 0.8.0
    @GET("contexts/{contextId}?format=json")
    Call<OcsResponse<ContextV2Dto>> getContext(@Path("contextId") long contextId);

    /// @since 0.8.0
    @POST("contexts?format=json")
    Call<OcsResponse<ContextIdV2Dto>> createContext(@Body @NonNull ContextRequestV2Dto context);

    /// Replaces all tables and views of the application
    ///
    /// @since 0.8.0
    @PUT("contexts/{contextId}?format=json")
    Call<OcsResponse<ContextIdV2Dto>> updateContext(@Path("contextId") long contextId,
                                                    @Body @NonNull ContextRequestV2Dto context);

    /// Keeps the tables and views
    ///
    /// @since 0.8.0
    @DELETE("contexts/{contextId}?format=json")
    Call<OcsResponse<ContextIdV2Dto>> deleteContext(@Path("contextId") long contextId);

    /// @since 0.8.0
    @PUT("contexts/{contextId}/transfer?format=json")
    Call<OcsResponse<ContextIdV2Dto>> transferContext(@Path("contextId") long contextId,
                                                      @Body @NonNull TransferContextRequestV2Dto newOwner);
}
