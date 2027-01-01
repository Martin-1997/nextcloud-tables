package it.niedermann.nextcloud.tables.remote.ocs.model;

import androidx.annotation.Nullable;

import com.nextcloud.android.sso.model.ocs.OcsCapabilitiesResponse;

import java.io.Serializable;
import java.util.List;

/**
 * Utilizing {@link OcsCapabilitiesResponse} classes combined with own tables specific information
 */
public record CapabilitiesResponse(
        OcsCapabilitiesResponse.OcsVersion version,
        OcsCapabilities capabilities
) implements Serializable {
    public record OcsCapabilities(
            OcsCapabilitiesResponse.OcsCapabilities.OcsTheming theming,
            Tables tables,
            /// `null` if the Activity app is not available
            @Nullable Activity activity
    ) implements Serializable {
        public record Activity(
                @Nullable List<String> apiv2
        ) implements Serializable {
        }

        public record Tables(
                boolean enabled,
                String version
        ) implements Serializable {
        }
    }
}
