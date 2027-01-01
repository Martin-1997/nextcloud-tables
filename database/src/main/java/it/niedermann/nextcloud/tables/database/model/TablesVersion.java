package it.niedermann.nextcloud.tables.database.model;

import androidx.annotation.NonNull;

public class TablesVersion extends Version {

    public static final TablesVersion V_0_5_0 = new TablesVersion("0.5.0", 0, 5, 0);
    public static final TablesVersion V_0_8_0 = new TablesVersion("0.8.0", 0, 8, 0);
    public static final TablesVersion V_2_1_0 = new TablesVersion("2.1.0", 2, 1, 0);
    public static final TablesVersion V_2_2_0 = new TablesVersion("2.2.0", 2, 2, 0);
    public static final TablesVersion V_2_2_1 = new TablesVersion("2.2.1", 2, 2, 1);
    public static final TablesVersion V_2_3_0 = new TablesVersion("2.3.0", 2, 3, 0);
    public static final TablesVersion V_2_4_0 = new TablesVersion("2.4.0", 2, 4, 0);

    public TablesVersion(@NonNull String version, int major, int minor, int patch) {
        super(version, major, minor, patch);
    }

    public static TablesVersion parse(@NonNull String version) {
        return of(Version.parse(version));
    }

    public static TablesVersion of(@NonNull Version version) {
        return new TablesVersion(version.getVersion(), version.getMajor(), version.getMinor(), version.getPatch());
    }

    /// Importing files with an assignment of their columns
    public boolean supportsImport() {
        return isGreaterThanOrEqual(V_2_2_0);
    }

    /// Choosing which changes cause notifications
    public boolean supportsNotifications() {
        return isGreaterThanOrEqual(V_2_2_1);
    }

    /// Applying a scheme to an existing table
    public boolean supportsSchemeChanges() {
        return isGreaterThanOrEqual(V_2_3_0);
    }

    public boolean supportsViewLayouts() {
        return isGreaterThanOrEqual(V_2_4_0);
    }

    /// Tables have a default order of columns and a default sorting
    public boolean supportsColumnOrder() {
        return isGreaterThanOrEqual(V_2_1_0);
    }

    /// Columns can link rows of other tables or views.
    /// Not part of the column types the server advertises in its capabilities.
    public boolean supportsRelations() {
        return isGreaterThanOrEqual(V_2_2_1);
    }

    public boolean isSupported() {
        return isGreaterThanOrEqual(V_0_8_0);
    }
}
