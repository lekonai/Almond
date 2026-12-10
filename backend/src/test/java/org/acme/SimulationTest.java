package org.acme;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import java.util.List;
import org.acme.temp.datastores.Settings;
import org.acme.temp.parameters.ParameterSet;
import org.acme.temp.systems.AbstractSystem;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class SimulationTest {
    @BeforeEach
    void setGridSize() {
        Settings.instance.x_size = 3;
        Settings.instance.y_size = 4;
    }

    @Test
    void stepCompletes() {
        Simulation simulation = new Simulation();

        assertDoesNotThrow(simulation::step);
    }

    @Test
    void laterSystemSeesEarlierChanges() {
        float[] seen = new float[1];
        AbstractSystem rain = new AbstractSystem() {
            @Override
            public ParameterSet step(ParameterSet state) {
                ParameterSet changes = new ParameterSet();
                changes.get("SurfaceWater").getGrid().putScalar(new int[] {0, 0}, 4.0);
                return changes;
            }
        };
        AbstractSystem observer = new AbstractSystem() {
            @Override
            public ParameterSet step(ParameterSet state) {
                seen[0] = state.get("SurfaceWater").getGrid().getFloat(0, 0);
                return new ParameterSet();
            }
        };
        new Simulation(List.of(rain, observer)).step();

        assertEquals(4f, seen[0]);
    }
}
