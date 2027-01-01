package it.niedermann.nextcloud.tables.util;

import static org.junit.Assert.assertEquals;

import android.app.Application;
import android.net.Uri;

import androidx.annotation.NonNull;

import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.annotation.Config;

import java.util.List;
import java.util.Optional;

import it.niedermann.nextcloud.tables.database.entity.Column;
import it.niedermann.nextcloud.tables.database.entity.LinkValue;
import it.niedermann.nextcloud.tables.database.entity.RelationOption;
import it.niedermann.nextcloud.tables.database.entity.SelectionOption;
import it.niedermann.nextcloud.tables.database.entity.UserGroup;
import it.niedermann.nextcloud.tables.database.model.EDataType;
import it.niedermann.nextcloud.tables.database.model.EUserGroupType;
import it.niedermann.nextcloud.tables.database.model.FullColumn;
import it.niedermann.nextcloud.tables.database.model.FullData;
import it.niedermann.nextcloud.tables.database.model.LinkValueWithProviderId;

@RunWith(RobolectricTestRunner.class)
@Config(application = Application.class, qualifiers = "en")
public class CellValueFormatterTest {

    private CellValueFormatter formatter;

    @Before
    public void setup() {
        formatter = new CellValueFormatter(RuntimeEnvironment.getApplication());
    }

    @Test
    public void emptyValuesOfAllTypes() {
        for (final var dataType : EDataType.values()) {
            assertEquals(dataType.name(), Optional.empty(), formatter.format(column(dataType), new FullData(dataType)));
            assertEquals(dataType.name(), Optional.empty(), formatter.format(column(dataType), null));
        }
    }

    @Test
    public void simpleValues() {
        final var text = new FullData(EDataType.TEXT_LINE);
        text.getData().getValue().setStringValue("foo");
        assertEquals(Optional.of("foo"), formatter.format(column(EDataType.TEXT_LINE), text));

        final var check = new FullData(EDataType.SELECTION_CHECK);
        check.getData().getValue().setBooleanValue(false);
        assertEquals(Optional.of("No"), formatter.format(column(EDataType.SELECTION_CHECK), check));

        final var number = new FullData(EDataType.NUMBER);
        number.getData().getValue().setDoubleValue(42d);
        assertEquals(Optional.of("42"), formatter.format(column(EDataType.NUMBER), number));
        assertEquals(Optional.of("42 %"), formatter.format(column(EDataType.NUMBER_PROGRESS), number));
    }

    @Test
    public void relatedValues() {
        final var selection = new FullData(EDataType.SELECTION_MULTI);
        selection.setSelectionOptions(List.of(new SelectionOption(1L, "One"), new SelectionOption(2L, "Two")));
        assertEquals(Optional.of("One, Two"), formatter.format(column(EDataType.SELECTION_MULTI), selection));

        final var userGroup = new FullData(EDataType.USERGROUP);
        userGroup.setUserGroups(List.of(
                new UserGroup("alice", "Alice", EUserGroupType.USER),
                new UserGroup("bob", null, EUserGroupType.USER)));
        assertEquals(Optional.of("Alice, bob"), formatter.format(column(EDataType.USERGROUP), userGroup));

        final var linkValue = new LinkValue();
        linkValue.setTitle("Nextcloud");
        linkValue.setValue(Uri.parse("https://nextcloud.com"));
        final var link = new FullData(EDataType.TEXT_LINK);
        link.setLinkValueWithProviderRemoteId(new LinkValueWithProviderId(linkValue, null));
        assertEquals(Optional.of("Nextcloud (https://nextcloud.com)"), formatter.format(column(EDataType.TEXT_LINK), link));
    }

    @Test
    public void relations() {
        final var column = column(EDataType.RELATION);
        column.setRelationOptions(List.of(new RelationOption(1, 7, "Ada"), new RelationOption(1, 8, null)));
        final var fullData = new FullData(EDataType.RELATION);

        fullData.getData().getValue().setRelationRowRemoteId(7L);
        assertEquals(Optional.of("Ada"), formatter.format(column, fullData));

        fullData.getData().getValue().setRelationRowRemoteId(8L);
        assertEquals(Optional.of("Unknown row (8)"), formatter.format(column, fullData));
    }

    private FullColumn column(@NonNull EDataType dataType) {
        final var column = new Column();
        column.setDataType(dataType);
        return new FullColumn(column);
    }
}
