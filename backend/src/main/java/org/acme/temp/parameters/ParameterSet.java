package org.acme.temp.parameters;

import java.util.HashMap;
import java.util.Map;
import org.acme.temp.datastores.Settings;


/**
 * ParameterSet
 */
public class ParameterSet {
    public static final String TOPOLOGY = "Topology";
    public static final String SURFACE_WATER = "SurfaceWater";
    public static final String WATER_LEVEL = "WaterLevel";

    private final Map<String, Parameter> parameters = new HashMap<>();

    public ParameterSet() {
        parameters.put(TOPOLOGY,
                new FlatParameter(Settings.instance.x_size, Settings.instance.y_size));
        parameters.put(SURFACE_WATER,
                new FlatParameter(Settings.instance.x_size, Settings.instance.y_size));
        parameters.put(WATER_LEVEL,
                new GaussianParameter(Settings.instance.x_size, Settings.instance.y_size));
        // NOTE EXTEND...
        // NOTE We should have a standardised way of naming the parameters to avoid confusion
    }


    /** Returns the named parameter, or throws if there is no such parameter. */
    public Parameter get(String name) {
        Parameter parameter = parameters.get(name);
        if (parameter == null) {
            throw new IllegalArgumentException("Unknown parameter: " + name);
        }
        return parameter;
    }

    public void update(String name, Parameter change) {
        get(name).update(change);
    }

    /** Applies every change in the given set to this one. */
    public void update(ParameterSet changes) {
        changes.parameters.forEach(this::update);
    }
}
