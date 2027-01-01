package it.niedermann.nextcloud.tables.remote.tablesV1;


import static java.time.temporal.ChronoField.DAY_OF_MONTH;
import static java.time.temporal.ChronoField.HOUR_OF_DAY;
import static java.time.temporal.ChronoField.MINUTE_OF_HOUR;
import static java.time.temporal.ChronoField.MONTH_OF_YEAR;
import static java.time.temporal.ChronoField.YEAR;

import it.niedermann.nextcloud.tables.remote.tablesV1.model.ShareV1Dto;
import it.niedermann.nextcloud.tables.remote.tablesV1.model.UpdateShareRequestV1Dto;
import it.niedermann.nextcloud.tables.remote.tablesV1.model.CreateShareRequestV1Dto;
import it.niedermann.nextcloud.tables.remote.tablesV1.model.CreateViewRequestV1Dto;
import it.niedermann.nextcloud.tables.remote.tablesV1.model.UpdateViewRequestV1Dto;
import it.niedermann.nextcloud.tables.remote.tablesV2.model.ViewV2Dto;
import androidx.annotation.NonNull;

import com.google.gson.JsonObject;

import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeFormatterBuilder;
import java.time.format.SignStyle;
import java.util.List;

import com.google.gson.JsonElement;
import retrofit2.http.POST;
import it.niedermann.nextcloud.tables.remote.tablesV1.model.CreateRelationColumnRequestV1Dto;
import it.niedermann.nextcloud.tables.remote.tablesV1.model.ColumnRequestV1Dto;
import it.niedermann.nextcloud.tables.remote.tablesV1.model.FetchRowResponseV1Dto;
import it.niedermann.nextcloud.tables.remote.tablesV1.model.UpdateColumnResponseV1Dto;
import it.niedermann.nextcloud.tables.remote.tablesV1.model.UpdateRowRequestV1Dto;
import it.niedermann.nextcloud.tables.remote.tablesV1.model.UpdateRowResponseV1Dto;
import retrofit2.Call;
import retrofit2.http.Body;
import retrofit2.http.DELETE;
import retrofit2.http.GET;
import retrofit2.http.PUT;
import retrofit2.http.Path;
import retrofit2.http.Query;

/**
 * @link <a href="https://petstore.swagger.io/?url=https://raw.githubusercontent.com/nextcloud/tables/refs/heads/main/openapi.json">Tables REST API</a>
 */
@SuppressWarnings("unused")
public interface TablesV1API {

    int DEFAULT_API_LIMIT_ROWS = 500;

    /// Though not available as a SearchProvider, this is a valid `providerId` that can be used in `text/link` columns
    String TEXT_LINK_PROVIDER_ID_URL = "url";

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

    /**
     * @since 0.4.0
     */
    @GET("columns/{columnRemoteId}")
    Call<JsonObject> getColumn(@Path("columnRemoteId") long columnId);

    /// @since 2.2.1
    @POST("columns")
    Call<UpdateColumnResponseV1Dto> createRelationColumn(@Body @NonNull CreateRelationColumnRequestV1Dto column);

    /// @return `{"<column ID>": {"<row ID>": {"id": …, "label": …}}}`, empty objects are sent as empty arrays
    /// @since 2.2.1
    @GET("tables/{tableId}/relations")
    Call<JsonElement> getRelations(@Path("tableId") long tableId);

    /**
     * @since 0.4.0
     */
    @PUT("columns/{columnRemoteId}")
    Call<UpdateColumnResponseV1Dto> updateColumn(@Path("columnRemoteId") long columnId,
                                                 @Body() ColumnRequestV1Dto column);

    /**
     * @since 0.4.0
     */
    @DELETE("columns/{columnRemoteId}")
    Call<UpdateColumnResponseV1Dto> deleteColumn(@Path("columnRemoteId") long columnId);


    /**
     * @since 0.4.0
     */
    @GET("tables/{tableId}/rows")
    Call<List<FetchRowResponseV1Dto>> getRows(@Path("tableId") long tableId,
                                              @Query("limit") int limit,
                                              @Query("offset") int offset);

    /**
     * @since 0.4.0
     */
    @GET("rows/{rowId}")
    Call<FetchRowResponseV1Dto> getRow(@Path("rowId") long rowId);

    /**
     * @since 0.4.0
     */
    @PUT("rows/{rowId}")
    Call<UpdateRowResponseV1Dto> updateRow(@Path("rowId") long rowId,
                                           @Body @NonNull UpdateRowRequestV1Dto payload);

    /**
     * @since 0.4.0
     */
    @DELETE("rows/{rowId}")
    Call<FetchRowResponseV1Dto> deleteRow(@Path("rowId") long rowId);

    @POST("tables/{tableId}/views")
    Call<ViewV2Dto> createView(@Path("tableId") long tableId,
                               @Body @NonNull CreateViewRequestV1Dto view);

    @PUT("views/{viewId}")
    Call<ViewV2Dto> updateView(@Path("viewId") long viewId,
                               @Body @NonNull UpdateViewRequestV1Dto view);

    @DELETE("views/{viewId}")
    Call<JsonElement> deleteView(@Path("viewId") long viewId);

    /// @return like [#getRelations(long)]
    /// @since 2.2.1
    @GET("views/{viewId}/relations")
    Call<JsonElement> getViewRelations(@Path("viewId") long viewId);

    /// @return rows matching the filter of the view, only with the cells of its columns
    @GET("views/{viewId}/rows")
    Call<List<FetchRowResponseV1Dto>> getViewRows(@Path("viewId") long viewId,
                                                  @Query("limit") int limit,
                                                  @Query("offset") int offset);

    @DELETE("views/{viewId}/rows/{rowId}")
    Call<FetchRowResponseV1Dto> deleteViewRow(@Path("viewId") long viewId,
                                              @Path("rowId") long rowId);

    /// Requires the permission to manage the table
    @GET("tables/{tableId}/shares")
    Call<List<ShareV1Dto>> getTableShares(@Path("tableId") long tableId);

    /// Requires the permission to manage the view
    @GET("views/{viewId}/shares")
    Call<List<ShareV1Dto>> getViewShares(@Path("viewId") long viewId);

    /// Changes a single permission
    @PUT("shares/{shareId}")
    Call<ShareV1Dto> updateShare(@Path("shareId") long shareId,
                                 @Body @NonNull UpdateShareRequestV1Dto share);

    @DELETE("shares/{shareId}")
    Call<ShareV1Dto> deleteShare(@Path("shareId") long shareId);

    @POST("shares")
    Call<ShareV1Dto> createShare(@Body @NonNull CreateShareRequestV1Dto share);
}
