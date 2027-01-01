package it.niedermann.nextcloud.tables.features.table.view.card;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;

import android.app.Application;
import android.net.Uri;
import android.view.ContextThemeWrapper;
import android.view.View;
import android.widget.FrameLayout;
import android.widget.TextView;

import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.annotation.Config;

import java.util.List;

import it.niedermann.nextcloud.tables.R;
import it.niedermann.nextcloud.tables.database.entity.Account;
import it.niedermann.nextcloud.tables.database.entity.Column;
import it.niedermann.nextcloud.tables.database.entity.LinkValue;
import it.niedermann.nextcloud.tables.database.entity.Row;
import it.niedermann.nextcloud.tables.database.entity.SavedView;
import it.niedermann.nextcloud.tables.database.entity.Table;
import it.niedermann.nextcloud.tables.database.model.EDataType;
import it.niedermann.nextcloud.tables.database.model.EViewLayout;
import it.niedermann.nextcloud.tables.database.model.FullColumn;
import it.niedermann.nextcloud.tables.database.model.FullData;
import it.niedermann.nextcloud.tables.database.model.FullRow;
import it.niedermann.nextcloud.tables.database.model.FullTable;
import it.niedermann.nextcloud.tables.database.model.LinkValueWithProviderId;

@RunWith(RobolectricTestRunner.class)
@Config(application = Application.class, qualifiers = "en")
public class CardsTest {

    private final Account account = new Account();
    private final SavedView view = new SavedView();
    private final FullTable fullTable = new FullTable();

    @Before
    public void setup() {
        account.setUrl("https://example.com");
        fullTable.setTable(new Table());
        fullTable.setColumns(List.of(column(1, "Image", EDataType.TEXT_LINK), column(2, "Name", EDataType.TEXT_LINE), column(3, "Notes", EDataType.TEXT_LINE), column(4, "Empty", EDataType.TEXT_LINE)));

        final var link = new FullData(EDataType.TEXT_LINK);
        link.getData().setColumnId(1);
        final var linkValue = new LinkValue();
        linkValue.setValue(Uri.parse("https://example.com/f/42"));
        linkValue.setTitle("photo.jpg");
        final var linkValueWithProviderId = new LinkValueWithProviderId();
        linkValueWithProviderId.setLinkValue(linkValue);
        link.setLinkValueWithProviderRemoteId(linkValueWithProviderId);

        final var row = new FullRow();
        row.setRow(new Row());
        row.setFullData(List.of(link, text(2, "Ada"), text(3, "Likes math")));
        fullTable.setRows(List.of(row));
    }

    @Test
    public void tiles() {
        view.setLayout(EViewLayout.TILES.remoteId);
        final var card = createCard();
        assertEquals("The second column is the default", "Ada", card.title());
        assertNull("No image has been chosen", card.imageFileId());
        assertEquals(List.of(), card.details());
    }

    @Test
    public void gallery() {
        view.setLayout(EViewLayout.GALLERY.remoteId);
        view.setCardBackgroundSource(1L);
        view.setCardTitleSource(3L);
        final var card = createCard();
        assertEquals("Likes math", card.title());
        assertEquals(Long.valueOf(42), card.imageFileId());
        assertEquals("Empty cells are omitted", List.of(new Card.Detail("Name", "Ada")), card.details());
    }

    @Test
    public void displaysCards() {
        view.setLayout(EViewLayout.GALLERY.remoteId);
        final var context = new ContextThemeWrapper(RuntimeEnvironment.getApplication(), R.style.AppTheme);
        final var adapter = new CardsAdapter(new CardsAdapter.Listener() {
            @Override
            public void onCardClicked(FullRow row) {
            }

            @Override
            public void onCardLongClicked(View anchor, FullRow row) {
            }
        });
        adapter.setItems(account, List.of(new Card(fullTable.getRows().get(0), "", null, List.of(new Card.Detail("Name", "Ada")))));
        final var holder = adapter.onCreateViewHolder(new FrameLayout(context), 0);
        adapter.onBindViewHolder(holder, 0);
        assertEquals("Untitled", holder.itemView.<TextView>findViewById(R.id.title).getText().toString());
        assertEquals("Name: Ada", holder.itemView.<TextView>findViewById(R.id.details).getText().toString());
        assertEquals(View.GONE, holder.itemView.findViewById(R.id.image).getVisibility());
    }

    private Card createCard() {
        return new CardFactory(RuntimeEnvironment.getApplication()).createCards(account, fullTable, view).get(0);
    }

    private static FullData text(long columnId, String value) {
        final var fullData = new FullData(EDataType.TEXT_LINE);
        fullData.getData().setColumnId(columnId);
        fullData.getData().getValue().setStringValue(value);
        return fullData;
    }

    private static FullColumn column(long id, String title, EDataType dataType) {
        final var column = new Column();
        column.setId(id);
        column.setRemoteId(id);
        column.setTitle(title);
        column.setDataType(dataType);
        return new FullColumn(column);
    }
}
