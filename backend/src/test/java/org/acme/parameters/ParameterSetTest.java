package org.acme.parameters;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import org.acme.temp.datastores.Settings;
import org.acme.temp.parameters.FlatParameter;
import org.acme.temp.parameters.GaussianParameter;
import org.acme.temp.parameters.Parameter;
import org.acme.temp.parameters.ParameterSet;
import org.acme.temp.parameters.Uncertainty;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class ParameterSetTest {
    @BeforeEach
    void setGridSize() {
        Settings.instance.x_size = 3;
        Settings.instance.y_size = 4;
    }

    @Test
    void createsDefaultParametersWithCorrectTypes() {
        ParameterSet set = new ParameterSet();

        assertInstanceOf(FlatParameter.class, set.get("Topology"));
        assertInstanceOf(FlatParameter.class, set.get("SurfaceWater"));
        assertInstanceOf(GaussianParameter.class, set.get("WaterLevel"));
    }

    @Test
    void unknownNameThrows() {
        assertThrows(IllegalArgumentException.class, () -> new ParameterSet().get("Missing"));
    }

    @Test
    void parameterGridMatchesSettings() {
        Parameter parameter = new ParameterSet().get("Topology");

        assertEquals(3, parameter.getGrid().rows());
        assertEquals(4, parameter.getGrid().columns());
    }

    @Test
    void parameterStartsWithDefaultUncertaintyAndCanReplaceIt() {
        Parameter parameter = new FlatParameter(3, 4);
        assertEquals(1f, parameter.uncertainty.getMean());
        assertEquals(0f, parameter.uncertainty.getVariance());

        Uncertainty replacement = new Uncertainty(2f, 3f);
        parameter.setUncertainty(replacement);

        assertSame(replacement, parameter.uncertainty);
    }

    @Test
    void updateAppliesChangesFromAnotherSet() {
        ParameterSet state = new ParameterSet();
        ParameterSet changes = new ParameterSet();
        changes.get("SurfaceWater").getGrid().putScalar(new int[] {0, 0}, 4.0);

        state.update(changes);

        assertEquals(4f, state.get("SurfaceWater").getGrid().getFloat(0, 0));
    }

    @Test
    void updateRejectsUnknownName() {
        assertThrows(IllegalArgumentException.class,
                () -> new ParameterSet().update("Missing", new FlatParameter(3, 4)));
    }
}
