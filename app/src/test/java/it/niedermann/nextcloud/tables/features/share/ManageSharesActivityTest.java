package it.niedermann.nextcloud.tables.features.share;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import android.app.Application;
import android.content.ClipboardManager;
import android.view.View;
import android.widget.FrameLayout;
import android.widget.TextView;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.annotation.Config;
import org.robolectric.shadows.ShadowDialog;

import java.util.List;
import java.util.Set;

import it.niedermann.nextcloud.tables.R;
import it.niedermann.nextcloud.tables.database.entity.Account;
import it.niedermann.nextcloud.tables.repository.share.Share;
import it.niedermann.nextcloud.tables.repository.share.SharePermission;
import it.niedermann.nextcloud.tables.repository.share.ShareTarget;
import it.niedermann.nextcloud.tables.repository.share.ShareType;

@RunWith(RobolectricTestRunner.class)
@Config(application = Application.class, qualifiers = "en")
public class ManageSharesActivityTest {

    private static final Share LINK = new Share(1, ShareType.LINK, "", "", "abc", true, Set.of(SharePermission.READ));
    private static final Share USER = new Share(2, ShareType.USER, "bob", "Bob", null, false, Set.of(SharePermission.READ));

    @Test
    public void displaysSharesAndCopiesLinks() {
        final var account = new Account();
        account.setUrl("https://example.com");
        final var intent = ManageSharesActivity.createIntent(RuntimeEnvironment.getApplication(), account, new ShareTarget(5, ShareTarget.Type.TABLE, "Tasks"));

        try (final var controller = Robolectric.buildActivity(ManageSharesActivity.class, intent)) {
            final var activity = controller.get();
            activity.setTheme(R.style.AppTheme);
            controller.setup();
            assertEquals("Share Tasks", activity.getTitle().toString());

            final var adapter = new SharesAdapter(activity);
            adapter.setItems(List.of(LINK, USER));
            final var link = bind(activity, adapter, 0);
            assertEquals("Public link", link.<TextView>findViewById(R.id.title).getText().toString());
            assertEquals("Password protected · View", link.<TextView>findViewById(R.id.description).getText().toString());
            link.findViewById(R.id.copyLink).performClick();
            assertEquals("https://example.com/index.php/apps/tables/s/abc",
                    activity.getSystemService(ClipboardManager.class).getPrimaryClip().getItemAt(0).getText().toString());

            final var user = bind(activity, adapter, 1);
            assertEquals("Bob", user.<TextView>findViewById(R.id.title).getText().toString());
            assertEquals(View.GONE, user.findViewById(R.id.copyLink).getVisibility());

            user.performClick();
            assertTrue(ShadowDialog.getLatestDialog().isShowing());
            activity.findViewById(R.id.createLink).performClick();
            assertTrue(ShadowDialog.getLatestDialog().isShowing());
        }
    }

    private static View bind(ManageSharesActivity activity, SharesAdapter adapter, int position) {
        final var holder = adapter.onCreateViewHolder(new FrameLayout(activity), 0);
        adapter.onBindViewHolder(holder, position);
        return holder.itemView;
    }
}
