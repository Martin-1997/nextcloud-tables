package it.niedermann.nextcloud.tables.util;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.annotation.Px;

import com.bumptech.glide.load.model.GlideUrl;
import it.niedermann.nextcloud.sso.glide.SingleSignOnUrl;

import java.net.URI;
import java.util.Objects;
import java.util.Optional;
import java.util.regex.Pattern;

import it.niedermann.nextcloud.tables.database.entity.Account;

/// Previews of files which are stored on the server of the user
public class FilePreviewUtil {

    private static final Pattern PATH = Pattern.compile("(?:/index\\.php)?/f/(\\d+)(?:/.*)?");
    private static final Pattern QUERY = Pattern.compile("(?:^|&)(?:fileid|openfile)=(\\d+)(?=&|$)", Pattern.CASE_INSENSITIVE);

    private FilePreviewUtil() {
        throw new UnsupportedOperationException("This class must not get instantiated");
    }

    /// Anybody who can edit a row can add any link. Therefore only the ID is used to never send a request to other servers.
    ///
    /// @return [Optional#empty()] if the link does not point to a file on the server of the account
    @NonNull
    public static Optional<Long> findFileId(@NonNull Account account, @Nullable String link) {
        if (link == null || link.isBlank()) {
            return Optional.empty();
        }

        try {
            final var server = URI.create(account.getUrl());
            final var uri = server.resolve(link.trim());
            final var serverPath = Objects.requireNonNullElse(server.getPath(), "").replaceAll("/+$", "");
            final var path = Objects.requireNonNullElse(uri.getPath(), "");

            if (server.getHost() == null
                    || !server.getHost().equalsIgnoreCase(uri.getHost())
                    || !String.valueOf(server.getScheme()).equalsIgnoreCase(uri.getScheme())
                    || server.getPort() != uri.getPort()
                    || uri.getUserInfo() != null
                    || !path.startsWith(serverPath + "/")) {
                return Optional.empty();
            }

            final var pathMatcher = PATH.matcher(path.substring(serverPath.length()));
            if (pathMatcher.matches()) {
                return Optional.of(Long.parseLong(pathMatcher.group(1)));
            }
            final var queryMatcher = QUERY.matcher(Objects.requireNonNullElse(uri.getRawQuery(), ""));
            return queryMatcher.find() ? Optional.of(Long.parseLong(queryMatcher.group(1))) : Optional.empty();
        } catch (IllegalArgumentException e) {
            // Neither a valid link nor a valid ID
            return Optional.empty();
        }
    }

    @NonNull
    public static GlideUrl getPreviewUrl(@NonNull Account account, long fileId, @Px int size) {
        return new SingleSignOnUrl(account.getAccountName(), account.getUrl() + "/index.php/core/preview?fileId=" + fileId + "&x=" + size + "&y=" + size + "&a=1");
    }
}
