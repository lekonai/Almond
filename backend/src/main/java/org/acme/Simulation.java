package org.acme;

import java.util.List;
import org.acme.temp.parameters.ParameterSet;
import org.acme.temp.systems.AbstractSystem;
import org.acme.temp.systems.HydraulicSystem;
import org.acme.temp.systems.InputSystem;

/** Holds the simulation state and runs each system over it in order. */
public class Simulation {
    private final ParameterSet parameters = new ParameterSet();
    private final List<AbstractSystem> systems;

    public Simulation() {
        this(List.of(new InputSystem(), new HydraulicSystem()));
    }

    public Simulation(List<AbstractSystem> systems) {
        this.systems = List.copyOf(systems);
    }

    // NOTE do we have step take a specific time frame or let the main class handle
    // that by applying
    // step many times?
    // If we have step take a time, then system.step() also needs to be updated to
    // take a time
    public void step() {
        for (AbstractSystem system : systems) {
            parameters.update(system.step(parameters));
        }
    }
}
