package version4.SEC;

import version4.sasCIF.SampleRecord;

import java.util.Arrays;
import java.util.Collections;
import java.util.List;

/**
 * Defaults for the SEC run entries of the SEC panel (injection, column, flow rate) and the columns
 * offered there. The injection volume is deliberately one nobody uses (31 uL): a record still carrying
 * it was probably never checked.
 */
public final class SecRunDefaults {

    public static final double INJECTION_VOLUME_UL = 31;
    public static final double INJECTED_MG_PER_ML = 7;
    public static final String COLUMN = "KW-403";
    public static final double FLOW_RATE_UL_PER_MIN = 180;

    /** a column offered in the SEC panel; the volume is the nominal (geometric) column volume */
    public static final class ColumnType {
        public final String name, format;
        public final double volumeMl;

        ColumnType(String name, String format, double volumeMl) {
            this.name = name;
            this.format = format;
            this.volumeMl = volumeMl;
        }

        /** a record entry for this column */
        public SampleRecord.Column toRecord() {
            SampleRecord.Column c = new SampleRecord.Column();
            c.name = name;
            c.format = format;
            c.volumeMl = volumeMl;
            return c;
        }

        @Override
        public String toString() { return name; }
    }

    public static final List<ColumnType> COLUMNS = Collections.unmodifiableList(Arrays.asList(
            new ColumnType("KW-402.5", "Shodex KW-402.5-4F, 4.9 mL", 4.99),
            new ColumnType("KW-403", "Shodex KW-403-4F, 4.9 mL", 4.99),
            new ColumnType("KW-404", "Shodex KW-404-4F, 4.9 mL", 4.99),
            new ColumnType("S-200", "Superdex 200 Increase 24 mL", 24.0),
            new ColumnType("S-75", "Superdex 75 Increase 24 mL", 24.0)
    ));

    private SecRunDefaults() {}

    /** the listed column of that name (case, spaces, hyphens ignored), or null */
    public static ColumnType column(String name) {
        if (name == null) return null;
        String key = key(name);
        for (ColumnType c : COLUMNS) if (key(c.name).equals(key)) return c;
        return null;
    }

    private static String key(String name) { return name.replaceAll("[\\s\\-_]", "").toUpperCase(java.util.Locale.ROOT); }

    /** true if the injection volume is still Scatter's default */
    public static boolean isDefaultInjectionVolume(Double ul) {
        return ul != null && Math.abs(ul - INJECTION_VOLUME_UL) < 1e-9;
    }
}
