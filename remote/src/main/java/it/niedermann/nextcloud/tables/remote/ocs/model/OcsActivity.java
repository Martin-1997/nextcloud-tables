package it.niedermann.nextcloud.tables.remote.ocs.model;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.annotations.SerializedName;

import java.util.Optional;

/// @param subject     already translated by the server
/// @param subjectRich array with a template and its parameters, which are an empty array if there are none
/// @param datetime    ISO 8601
public record OcsActivity(
        @SerializedName("activity_id") long id,
        @Nullable String user,
        @Nullable String subject,
        @SerializedName("subject_rich") @Nullable JsonArray subjectRich,
        @Nullable String message,
        @Nullable String datetime
) {
    /// @param name for example `table`, `view` or `row`
    /// @return the ID of the object this activity is about
    @NonNull
    public Optional<String> getParameterId(@NonNull String name) {
        return Optional.ofNullable(subjectRich)
                .filter(rich -> rich.size() > 1)
                .map(rich -> rich.get(1))
                .filter(JsonElement::isJsonObject)
                .map(parameters -> parameters.getAsJsonObject().get(name))
                .filter(JsonElement::isJsonObject)
                .map(parameter -> parameter.getAsJsonObject().get("id"))
                .filter(JsonElement::isJsonPrimitive)
                .map(JsonElement::getAsString);
    }
}
