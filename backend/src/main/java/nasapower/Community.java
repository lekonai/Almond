package nasapower;

/**
 * POWER "user community". It changes which parameters are offered and some
 * default units. AG (agroclimatology) is the right one for a farming sim.
 */
public enum Community {
    /** Agroclimatology. */
    AG,
    /** Renewable energy. */
    RE,
    /** Sustainable buildings. */
    SB;

    String queryValue() {
        return name().toLowerCase();
    }
}
