package org.acme.parameters;

import org.acme.geometry.Point;

public class DiscreteParameter extends Parameter {
    private final int layers;

    public DiscreteParameter(long width, long height, int layers) {
        super(width, height, layers);
        this.layers = layers;
    }

    @Override
    public float read(Point coords) {
        int x = (int) coords.x();
        int y = (int) coords.y();
        int layer = depthToLayer(coords); // map depth/z to [0, layers - 1]
        return grid.getFloat(x, y, layer);
    }

    @Override
    public void update(Parameter parameter) {
        DiscreteParameter other = requireType(parameter, DiscreteParameter.class);
        requireSameShape(other);

        grid.addi(other.grid);
        this.uncertainty.update(other.uncertainty);
    }

    private int depthToLayer(Point coords) {
        // Implement conversion from depth to discrete layer index
        return 0;
    }
}
