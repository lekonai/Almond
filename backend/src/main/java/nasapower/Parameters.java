package nasapower;

/**
 * These are some common POWER parameter codes for agriculture. Full list of valid codes here:
 * https://power.larc.nasa.gov/parameters/
 */
public final class Parameters {
    private Parameters() {}

    /** Temperature at 2 m, °C. */
    public static final String T2M = "T2M";
    /** Max temperature at 2 m, °C. */
    public static final String T2M_MAX = "T2M_MAX";
    /** Min temperature at 2 m, °C. */
    public static final String T2M_MIN = "T2M_MIN";
    /** Precipitation corrected, mm/day. */
    public static final String PRECTOTCORR = "PRECTOTCORR";
    /** Relative humidity at 2 m, %. */
    public static final String RH2M = "RH2M";
    /** Wind speed at 2 m, m/s. */
    public static final String WS2M = "WS2M";
    /** All-sky surface shortwave downward irradiance (sunlight reaching the ground). */
    public static final String ALLSKY_SFC_SW_DWN = "ALLSKY_SFC_SW_DWN";
    /** Surface soil wetness, 0 (dry) to 1 (saturated), top ~5 cm. */
    public static final String GWETTOP = "GWETTOP";
    /** Root-zone soil wetness, 0 to 1. */
    public static final String GWETROOT = "GWETROOT";
    /** Frost days (monthly/annual only). */
    public static final String FROST_DAYS = "FROST_DAYS";
}
