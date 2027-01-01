package it.niedermann.nextcloud.tables.util;

import android.content.Context;
import android.util.AttributeSet;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.annotation.VisibleForTesting;

import java.net.URI;
import java.net.URISyntaxException;

import it.niedermann.android.markdown.MarkdownViewerImpl;

/// Only loads images of the server of the user. Everybody who can edit a shared table would otherwise be able to learn the
/// IP addresses of the people who open it.
public class SafeMarkdownViewer extends MarkdownViewerImpl {

    @Nullable
    private String serverUrl;

    public SafeMarkdownViewer(@NonNull Context context) {
        super(context);
    }

    public SafeMarkdownViewer(@NonNull Context context, @Nullable AttributeSet attrs) {
        super(context, attrs);
    }

    public SafeMarkdownViewer(@NonNull Context context, @Nullable AttributeSet attrs, int defStyleAttr) {
        super(context, attrs, defStyleAttr);
    }

    /// Without it no images are loaded at all
    public void setAllowedServer(@Nullable String serverUrl) {
        this.serverUrl = serverUrl;
    }

    @Override
    public boolean shouldRenderImage(@NonNull String url) {
        return serverUrl != null && isSameServer(serverUrl, url);
    }

    @VisibleForTesting
    static boolean isSameServer(@NonNull String serverUrl, @NonNull String url) {
        try {
            final var server = new URI(serverUrl);
            final var image = new URI(url);
            return server.getHost() != null
                    && server.getHost().equalsIgnoreCase(image.getHost())
                    && server.getScheme().equalsIgnoreCase(image.getScheme())
                    && getPort(server) == getPort(image);
        } catch (URISyntaxException e) {
            return false;
        }
    }

    private static int getPort(@NonNull URI uri) {
        if (uri.getPort() != -1) {
            return uri.getPort();
        }
        return "https".equalsIgnoreCase(uri.getScheme()) ? 443 : 80;
    }
}
