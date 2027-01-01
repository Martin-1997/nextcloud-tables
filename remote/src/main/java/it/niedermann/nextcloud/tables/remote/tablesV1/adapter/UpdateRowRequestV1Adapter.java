package it.niedermann.nextcloud.tables.remote.tablesV1.adapter;

import androidx.annotation.NonNull;

import com.google.gson.Gson;
import com.google.gson.JsonElement;
import com.google.gson.TypeAdapter;
import com.google.gson.stream.JsonReader;
import com.google.gson.stream.JsonWriter;

import java.io.IOException;

import it.niedermann.nextcloud.tables.remote.tablesV1.model.UpdateRowRequestV1Dto;

/// By default, [Gson] omits `null` values. They are essential here, because this is how a cell gets cleared.
public class UpdateRowRequestV1Adapter extends TypeAdapter<UpdateRowRequestV1Dto> {

    private final TypeAdapter<JsonElement> valueAdapter = new Gson().getAdapter(JsonElement.class);

    @Override
    public void write(@NonNull JsonWriter out, @NonNull UpdateRowRequestV1Dto dto) throws IOException {
        final var serializeNulls = out.getSerializeNulls();
        out.setSerializeNulls(true);
        out.beginObject();
        if (dto.viewId() != null) {
            out.name("viewId").value(dto.viewId());
        }
        out.name("data").beginObject();

        for (final var entry : dto.data().entrySet()) {
            out.name(String.valueOf(entry.getKey()));
            valueAdapter.write(out, entry.getValue());
        }

        out.endObject().endObject();
        out.setSerializeNulls(serializeNulls);
    }

    @Override
    public UpdateRowRequestV1Dto read(JsonReader in) {
        throw new UnsupportedOperationException(UpdateRowRequestV1Dto.class.getSimpleName() + " is only used for requests");
    }
}
