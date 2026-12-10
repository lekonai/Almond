package org.acme.temp.parameters;

import java.util.ArrayList;
import java.util.List;
import org.acme.geometry.Point;

/**
 * GaussianParameter
 */
public class GaussianParameter extends Parameter {

    public record ModelTerm(float a, float b, float c) {
        public float evaluate(float t) {
            return (float) (a * Math.exp(b * t) + c);
        }
    }

    private final int width;
    private final int height;
    private final List<List<ModelTerm>> cellModels;

    public GaussianParameter(int width, int height) {
        super(width, height); // or avoid allocating an unused INDArray if not needed
        this.width = width;
        this.height = height;
        int totalCells = width * height;
        this.cellModels = new ArrayList<>(totalCells);
        for (int i = 0; i < totalCells; i++) {
            this.cellModels.add(new ArrayList<>());
        }
    }

    @Override
    public float read(Point coords) {
        return read(coords, 0f);
    }

    public float read(Point coords, float t) {
        List<ModelTerm> terms = termsAt(coords);
        float sum = 0f;
        for (ModelTerm term : terms) {
            sum += term.evaluate(t);
        }
        return sum;
    }

    @Override
    public void update(Parameter parameter) {
        GaussianParameter other = requireType(parameter, GaussianParameter.class);
        if (this.width != other.width || this.height != other.height) {
            throw new IllegalArgumentException("GaussianParameter dimensions do not match");
        }

        for (int i = 0; i < this.cellModels.size(); i++) {
            this.cellModels.get(i).addAll(other.cellModels.get(i));
        }
        this.uncertainty.update(other.uncertainty);
    }

    public void addTerm(Point coords, ModelTerm term) {
        termsAt(coords).add(term);
    }

    private List<ModelTerm> termsAt(Point coords) {
        if (coords == null || coords.x() < 0 || coords.x() >= width || coords.y() < 0
                || coords.y() >= height) {
            throw new IndexOutOfBoundsException("Point out of bounds: " + coords);
        }
        return cellModels.get(coords.x() * height + coords.y());
    }
}
