package org.acme.systems;

import static org.junit.jupiter.api.Assertions.assertNotSame;
import org.acme.temp.datastores.Settings;
import org.acme.temp.parameters.ParameterSet;
import org.acme.temp.systems.AbstractSystem;
import org.acme.temp.systems.HydraulicSystem;
import org.acme.temp.systems.InputSystem;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class SystemsTest {
    @BeforeEach
    void setGridSize() {
        Settings.instance.x_size = 3;
        Settings.instance.y_size = 4;
    }

    @Test
    void inputSystemUsesFreshBufferEachStep() {
        assertFreshBuffer(new InputSystem());
    }

    @Test
    void hydraulicSystemUsesFreshBufferEachStep() {
        assertFreshBuffer(new HydraulicSystem());
    }

    private void assertFreshBuffer(AbstractSystem system) {
        ParameterSet input = new ParameterSet();

        ParameterSet first = system.step(input);
        ParameterSet second = system.step(input);

        assertNotSame(input, first);
        assertNotSame(first, second);
    }
}
