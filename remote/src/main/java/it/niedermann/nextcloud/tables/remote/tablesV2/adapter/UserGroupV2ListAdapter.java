package it.niedermann.nextcloud.tables.remote.tablesV2.adapter;

import com.google.gson.JsonElement;
import com.google.gson.JsonPrimitive;
import com.google.gson.JsonSerializationContext;
import com.google.gson.JsonSerializer;

import java.lang.reflect.Type;
import java.util.List;

import it.niedermann.nextcloud.tables.remote.tablesV2.model.UserGroupV2Dto;

/// The server expects the default value as a double-encoded JSON string and rejects plain lists with HTTP 400
public class UserGroupV2ListAdapter implements JsonSerializer<List<UserGroupV2Dto>> {

    @Override
    public JsonElement serialize(List<UserGroupV2Dto> src, Type typeOfSrc, JsonSerializationContext context) {
        return new JsonPrimitive(context.serialize(src, typeOfSrc).toString());
    }
}
