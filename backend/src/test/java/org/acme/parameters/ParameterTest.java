package org.acme.parameters;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import org.acme.geometry.Point;
import org.acme.temp.parameters.DiscreteParameter;
import org.acme.temp.parameters.FlatParameter;
import org.acme.temp.parameters.GaussianParameter;
import org.junit.jupiter.api.Test;

class ParameterTest {
    private final Point cell = new Point(1, 2);

    @Test
    void flatUpdateAddsChange() {
        FlatParameter state = new FlatParameter(3, 4);
        FlatParameter change = new FlatParameter(3, 4);
        state.getGrid().putScalar(new int[] {1, 2}, 5.0);
        change.getGrid().putScalar(new int[] {1, 2}, -2.0);

        state.update(change);

        assertEquals(3f, state.read(cell));
    }

    @Test
    void updateRejectsWrongTypeShapeAndNull() {
        FlatParameter state = new FlatParameter(3, 4);

        assertThrows(IllegalArgumentException.class,
                () -> state.update(new GaussianParameter(3, 4)));
        assertThrows(IllegalArgumentException.class, () -> state.update(new FlatParameter(2, 2)));
        assertThrows(IllegalArgumentException.class, () -> state.update(null));
    }

    @Test
    void discreteReadsTenCentimetreLayers() {
        DiscreteParameter soil = new DiscreteParameter(3, 4, 3);
        soil.getGrid().putScalar(new int[] {1, 2, 0}, 2.0);
        soil.getGrid().putScalar(new int[] {1, 2, 1}, 7.0);

        assertEquals(2f, soil.read(cell));
        assertEquals(2f, soil.read(cell, 9.9f));
        assertEquals(7f, soil.read(cell, 10f));
    }

    @Test
    void discreteRejectsDepthOutsideLayers() {
        DiscreteParameter soil = new DiscreteParameter(3, 4, 3);

        assertThrows(IndexOutOfBoundsException.class, () -> soil.read(cell, -1f));
        assertThrows(IndexOutOfBoundsException.class, () -> soil.read(cell, 30f));
    }

    @Test
    void emptyGaussianReadsZero() {
        assertEquals(0f, new GaussianParameter(3, 4).read(cell));
    }

    @Test
    void gaussianSumsTermsAtGivenTime() {
        GaussianParameter water = new GaussianParameter(3, 4);
        water.addTerm(cell, new GaussianParameter.ModelTerm(10, 0, 2));
        water.addTerm(cell, new GaussianParameter.ModelTerm(3, 1, 0));

        assertEquals(15f, water.read(cell), 0.001f);
        assertEquals(12f + 3f * (float) Math.E, water.read(cell, 1f), 0.001f);
    }

    @Test
    void gaussianUpdateAppendsTerms() {
        GaussianParameter state = new GaussianParameter(3, 4);
        GaussianParameter change = new GaussianParameter(3, 4);
        change.addTerm(cell, new GaussianParameter.ModelTerm(1, 0, 1));

        state.update(change);

        assertEquals(2f, state.read(cell), 0.001f);
    }

    @Test
    void gaussianRejectsPointOutsideGrid() {
        GaussianParameter water = new GaussianParameter(3, 4);

        assertThrows(IndexOutOfBoundsException.class, () -> water.read(new Point(3, 0)));
    }
}
