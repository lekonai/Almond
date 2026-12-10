package org.acme.systems;

import org.acme.parameters.ParameterSet;

public class HydraulicSystem extends AbstractSystem {
    @Override
    public ParameterSet step(ParameterSet parameters) {
        // Physics-specific logic
        // The buffer for all calculations
        ParameterSet buffer = new ParameterSet();

        return buffer;
    }
}
