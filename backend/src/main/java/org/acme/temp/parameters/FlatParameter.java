package org.acme.temp.parameters;

import org.acme.geometry.Point;

/**
 * FlatParameter
 */
public class FlatParameter extends Parameter {
    public FlatParameter(long width, long height) {
        super(width, height);
    }

    @Override
    public float read(Point coords) {
        int x = coords.x();
        int y = coords.y();
        return grid.getFloat(x, y);
    }

    @Override
    public void update(Parameter parameter) {
        FlatParameter other = requireType(parameter, FlatParameter.class);
        requireSameShape(other);
        grid.addi(other.grid);
        this.uncertainty.update(other.uncertainty);
    }
}
