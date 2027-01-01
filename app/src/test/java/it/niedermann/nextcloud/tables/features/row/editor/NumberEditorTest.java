package it.niedermann.nextcloud.tables.features.row.editor;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import android.app.Application;
import android.widget.EditText;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.FragmentActivity;

import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;

import it.niedermann.nextcloud.tables.R;
import it.niedermann.nextcloud.tables.database.entity.Column;
import it.niedermann.nextcloud.tables.database.entity.attributes.NumberAttributes;
import it.niedermann.nextcloud.tables.database.model.EDataType;
import it.niedermann.nextcloud.tables.database.model.FullData;
import it.niedermann.nextcloud.tables.features.row.editor.type.number.NumberEditor;

@RunWith(RobolectricTestRunner.class)
@Config(application = Application.class, qualifiers = "en")
public class NumberEditorTest {

    private static final NumberAttributes NO_LIMITS = new NumberAttributes();

    private FragmentActivity activity;
    private EditText input;

    @Before
    public void setup() {
        final var controller = Robolectric.buildActivity(FragmentActivity.class);
        controller.get().setTheme(R.style.AppTheme);
        activity = controller.setup().get();
    }

    @Test
    public void unchangedNumbersStayExactlyTheSame() {
        for (final var attributes : new NumberAttributes[]{NO_LIMITS, decimals(0), decimals(2)}) {
            for (final var value : new Double[]{2.5, -3.0, 0.0, 1.23456, 12345678.0, null}) {
                assertEquals(value, value(createEditor(attributes, value)));
            }
        }
    }

    @Test
    public void displaysStoredNumber() {
        createEditor(NO_LIMITS, -2.5);
        assertEquals("-2.5", input.getText().toString());
        createEditor(decimals(2), 2.5);
        assertEquals("2.50", input.getText().toString());
        createEditor(NO_LIMITS, 12345678.0);
        assertEquals("12345678", input.getText().toString());
    }

    @Test
    public void columnWithoutLimitsAcceptsAllNumbers() {
        final var editor = createEditor(NO_LIMITS, null);
        for (final var number : new double[]{0, -5, 2.5, 1000}) {
            input.setText(number == (long) number ? String.valueOf((long) number) : String.valueOf(number));
            assertFalse(editor.validate().isPresent());
            assertEquals(Double.valueOf(number), value(editor));
        }

        input.setText("");
        assertNull(value(editor));
    }

    @Test
    public void limits() {
        final var editor = createEditor(new NumberAttributes(-10d, 10d, 0, null, null), null);
        input.setText("11");
        assertTrue(editor.validate().isPresent());
        assertEquals(Double.valueOf(10), value(editor));
        input.setText("-11");
        assertTrue(editor.validate().isPresent());
        assertEquals(Double.valueOf(-10), value(editor));
        input.setText("-10");
        assertFalse(editor.validate().isPresent());
    }

    @NonNull
    private NumberEditor createEditor(@NonNull NumberAttributes attributes, @Nullable Double value) {
        final var column = new Column();
        column.setTitle("Number");
        column.setDataType(EDataType.NUMBER);
        column.setNumberAttributes(attributes);
        final var fullData = new FullData(EDataType.NUMBER);
        fullData.getData().getValue().setDoubleValue(value);
        final var editor = new NumberEditor(activity, column, null);
        editor.setFullData(fullData);
        input = editor.findViewById(R.id.editText);
        return editor;
    }

    @Nullable
    private static Double value(@NonNull NumberEditor editor) {
        return editor.getFullData().getData().getValue().getDoubleValue();
    }

    @NonNull
    private static NumberAttributes decimals(int decimals) {
        return new NumberAttributes(null, null, decimals, null, null);
    }
}
