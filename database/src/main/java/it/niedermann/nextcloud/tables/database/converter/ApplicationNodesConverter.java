package it.niedermann.nextcloud.tables.database.converter;

import androidx.annotation.NonNull;
import androidx.room.TypeConverter;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;

import java.util.ArrayList;
import java.util.List;

import it.niedermann.nextcloud.tables.database.model.ApplicationNode;

public class ApplicationNodesConverter {

    private static final String KEY_REMOTE_ID = "remoteId";
    private static final String KEY_VIEW = "view";
    private static final String KEY_PERMISSIONS = "permissions";

    @TypeConverter
    @NonNull
    public static List<ApplicationNode> applicationNodesFromString(@NonNull String value) {
        final var result = new ArrayList<ApplicationNode>();
        for (final var element : JsonParser.parseString(value).getAsJsonArray()) {
            final var node = element.getAsJsonObject();
            result.add(new ApplicationNode(node.get(KEY_REMOTE_ID).getAsLong(), node.get(KEY_VIEW).getAsBoolean(), node.get(KEY_PERMISSIONS).getAsInt()));
        }
        return result;
    }

    @TypeConverter
    @NonNull
    public static String applicationNodesToString(@NonNull List<ApplicationNode> value) {
        final var result = new JsonArray();
        for (final var applicationNode : value) {
            final var node = new JsonObject();
            node.addProperty(KEY_REMOTE_ID, applicationNode.remoteId());
            node.addProperty(KEY_VIEW, applicationNode.isView());
            node.addProperty(KEY_PERMISSIONS, applicationNode.permissions());
            result.add(node);
        }
        return result.toString();
    }
}
