package org.acme.temp.parameters;

import org.acme.geometry.Point;

/**
 * DiscreteParameter
 */
public class DiscreteParameter extends Parameter {
    private static final float LAYER_DEPTH_CM = 10f;
    private final int layers;

    public DiscreteParameter(long width, long height, int layers) {
        super(width, height, layers);
        this.layers = layers;
    }

    @Override
    public float read(Point coords) {
        return read(coords, 0f);
    }

    public float read(Point coords, float depth) {
        int layer = (int) Math.floor(depth / LAYER_DEPTH_CM);
        if (layer < 0 || layer >= layers) {
            throw new IndexOutOfBoundsException("Depth out of range: " + depth);
        }
        return grid.getFloat(coords.x(), coords.y(), layer);
    }

    @Override
    public void update(Parameter parameter) {
        DiscreteParameter other = requireType(parameter, DiscreteParameter.class);
        requireSameShape(other);

        grid.addi(other.grid);
        this.uncertainty.update(other.uncertainty);
    }
}
