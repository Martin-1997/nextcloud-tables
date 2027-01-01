package it.niedermann.nextcloud.tables.remote.tablesV2.model;

import androidx.annotation.NonNull;

import com.google.gson.Gson;
import com.google.gson.JsonObject;
import com.google.gson.TypeAdapter;
import com.google.gson.annotations.JsonAdapter;
import com.google.gson.stream.JsonReader;
import com.google.gson.stream.JsonWriter;

import java.io.IOException;

/// The structure of a table. It is passed on as is, because the app does not have to know all of its properties.
///
/// By default, [Gson] omits `null` values, which the server would consider as changes.
@JsonAdapter(SchemeV2Dto.Adapter.class)
public record SchemeV2Dto(@NonNull JsonObject json) {

    static class Adapter extends TypeAdapter<SchemeV2Dto> {

        private final TypeAdapter<JsonObject> jsonAdapter = new Gson().getAdapter(JsonObject.class);

        @Override
        public void write(@NonNull JsonWriter out, @NonNull SchemeV2Dto dto) throws IOException {
            final var serializeNulls = out.getSerializeNulls();
            out.setSerializeNulls(true);
            jsonAdapter.write(out, dto.json());
            out.setSerializeNulls(serializeNulls);
        }

        @Override
        @NonNull
        public SchemeV2Dto read(@NonNull JsonReader in) throws IOException {
            return new SchemeV2Dto(jsonAdapter.read(in));
        }
    }
}
