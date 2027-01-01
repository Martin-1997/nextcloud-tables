package it.niedermann.nextcloud.tables.util;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import android.app.Application;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.annotation.Config;

@RunWith(RobolectricTestRunner.class)
@Config(application = Application.class)
public class SafeMarkdownViewerTest {

    @Test
    public void onlyLoadsImagesOfTheOwnServer() {
        final var viewer = new SafeMarkdownViewer(RuntimeEnvironment.getApplication());
        assertFalse("The server is not known yet", viewer.shouldRenderImage("https://example.com/image.png"));

        viewer.setAllowedServer("https://example.com/nextcloud");
        assertTrue(viewer.shouldRenderImage("https://example.com/nextcloud/image.png"));
        assertTrue(viewer.shouldRenderImage("https://EXAMPLE.com:443/image.png"));

        assertFalse(viewer.shouldRenderImage("https://tracker.example/image.png"));
        assertFalse(viewer.shouldRenderImage("https://example.com.tracker.example/image.png"));
        assertFalse(viewer.shouldRenderImage("https://example.com@tracker.example/image.png"));
        assertFalse(viewer.shouldRenderImage("http://example.com/image.png"));
        assertFalse(viewer.shouldRenderImage("https://example.com:8443/image.png"));
        assertFalse(viewer.shouldRenderImage("//tracker.example/image.png"));
        assertFalse(viewer.shouldRenderImage("image.png"));
        assertFalse(viewer.shouldRenderImage("not a url"));
    }
}
