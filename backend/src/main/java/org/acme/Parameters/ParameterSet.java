package org.acme.parameters;

import java.util.Hashtable;
import java.util.Map;
import org.acme.datastores.Settings;


public class ParameterSet {
    Map<String, Parameter> parameters = new Hashtable<>();

    public ParameterSet() {
        parameters.put("Topology",
                new FlatParameter(Settings.instance.x_size, Settings.instance.y_size));
        parameters.put("SurfaceWater",
                new FlatParameter(Settings.instance.x_size, Settings.instance.y_size));
        parameters.put("WaterLevel",
                new GaussianParameter(Settings.instance.x_size, Settings.instance.y_size));
        // NOTE EXTEND...
        // NOTE We should have a standardised way of naming the parameters to avoid confusion
    }


    public Parameter get(String name) {
        // NOTE CHECK IF THE PARAMETER EXISTS FIRST
        return parameters.get(name);
    }

    public void update(String name, Parameter change) {
        Parameter current = parameters.get(name);
        if (current == null) {
            throw new IllegalArgumentException("Unknown parameter: " + name);
        }
        current.update(change);
    }

    public void update(ParameterSet changes) {
        changes.parameters.forEach(this::update);
    }
}
