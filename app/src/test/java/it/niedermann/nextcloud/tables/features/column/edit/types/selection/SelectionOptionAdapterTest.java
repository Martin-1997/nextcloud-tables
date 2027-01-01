package it.niedermann.nextcloud.tables.features.column.edit.types.selection;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import android.app.Application;
import android.view.ContextThemeWrapper;
import android.widget.CompoundButton;
import android.widget.EditText;
import android.widget.FrameLayout;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.annotation.Config;

import java.util.List;

import it.niedermann.nextcloud.tables.R;
import it.niedermann.nextcloud.tables.database.entity.SelectionOption;

@RunWith(RobolectricTestRunner.class)
@Config(application = Application.class)
public class SelectionOptionAdapterTest {

    @Test
    public void reusedViewHoldersOnlyChangeTheCurrentOption() {
        final var context = new ContextThemeWrapper(RuntimeEnvironment.getApplication(), com.google.android.material.R.style.Theme_Material3_Light);
        final var model = new SelectionOptionsModel(true);
        model.set(List.of(new SelectionOption(0L, "a"), new SelectionOption(1L, "b")), List.of(new SelectionOption(0L, "a")));
        final var adapter = new SelectionOptionAdapter(R.layout.item_manage_option_multi, model, () -> {
        });

        final var holder = adapter.onCreateViewHolder(new FrameLayout(context), 0);
        adapter.onBindViewHolder(holder, 0);
        adapter.onBindViewHolder(holder, 1);

        assertEquals("a", model.get(0).getLabel());
        assertTrue(model.isDefault(model.get(0)));

        holder.itemView.<EditText>findViewById(R.id.label).setText("changed");
        holder.itemView.<CompoundButton>findViewById(R.id.checkbox).setChecked(true);

        assertEquals("a", model.get(0).getLabel());
        assertEquals("changed", model.get(1).getLabel());
        assertTrue(model.isDefault(model.get(1)));
    }
}
