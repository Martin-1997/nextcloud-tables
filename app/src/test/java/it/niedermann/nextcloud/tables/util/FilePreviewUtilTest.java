package it.niedermann.nextcloud.tables.util;

import static org.junit.Assert.assertEquals;

import android.app.Application;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;

import java.util.List;
import java.util.Optional;

import it.niedermann.nextcloud.tables.database.entity.Account;

@RunWith(RobolectricTestRunner.class)
@Config(application = Application.class)
public class FilePreviewUtilTest {

    @Test
    public void filesOfTheOwnServer() {
        final var account = account("https://example.com/cloud");
        for (final var link : List.of(
                "https://example.com/cloud/f/42",
                "https://EXAMPLE.com/cloud/index.php/f/42",
                "https://example.com/cloud/f/42/preview",
                "/cloud/f/42",
                "https://example.com/cloud/apps/files/?dir=/&fileid=42",
                "https://example.com/cloud/index.php/apps/files/files/1?dir=/&openfile=42&x=y")) {
            assertEquals(link, Optional.of(42L), FilePreviewUtil.findFileId(account, link));
        }
    }

    @Test
    public void otherLinksAreIgnored() {
        final var account = account("https://example.com/cloud");
        for (final var link : List.of(
                "https://evil.example/cloud/f/42",
                "https://example.com.evil.example/cloud/f/42",
                "https://example.com@evil.example/cloud/f/42",
                "https://user@example.com/cloud/f/42",
                "http://example.com/cloud/f/42",
                "https://example.com:8443/cloud/f/42",
                "//evil.example/cloud/f/42",
                "https://example.com/other/f/42",
                "https://example.com/cloud/f/abc",
                "https://example.com/cloud/f/99999999999999999999999",
                "https://example.com/cloud/?file=42",
                "not a link",
                "")) {
            assertEquals(link, Optional.empty(), FilePreviewUtil.findFileId(account, link));
        }
        assertEquals(Optional.empty(), FilePreviewUtil.findFileId(account, null));
        assertEquals(Optional.empty(), FilePreviewUtil.findFileId(new Account(), "https://example.com/f/42"));
    }

    private static Account account(String url) {
        final var account = new Account();
        account.setUrl(url);
        return account;
    }
}
