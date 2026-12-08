package org.acme.parameters;

import java.util.Arrays;
import org.acme.datastores.Settings;
import org.acme.geometry.Point;
import org.nd4j.linalg.api.ndarray.INDArray;
import org.nd4j.linalg.factory.Nd4j;

public abstract class Parameter {

    // Note that the grid is of type INDArray, which comes from java's ND4J (equivalent to NumPy)
    // Keeping grid size consistent by using size stored in settings
    protected Settings settings = Settings.instance;
    protected INDArray grid;
    protected Uncertainty uncertainty = new Uncertainty(1, 0); // NOTE default set to mean 1 and 0
                                                               // variance. Is this ok???

    protected Parameter(long... shape) {
        this.grid = Nd4j.create(shape);
    }

    public abstract float read(Point coords);

    public abstract void update(Parameter parameter); // update must update the grid AND uncertainty

    public INDArray getGrid() {
        return grid;
    }

    public Uncertainty getUncertainty() {
        return uncertainty;
    }

    public void setUncertainty(Uncertainty uncertainty) {
        this.uncertainty = uncertainty;
    }

    protected void requireSameShape(Parameter other) {
        if (!Arrays.equals(this.grid.shape(), other.grid.shape())) {
            throw new IllegalArgumentException(
                    "Grid shape mismatch: expected " + Arrays.toString(this.grid.shape()) + ", got "
                            + Arrays.toString(other.grid.shape()));
        }
    }

    protected <T extends Parameter> T requireType(Parameter parameter, Class<T> expectedType) {
        if (!expectedType.isInstance(parameter)) {
            throw new IllegalArgumentException("Expected " + expectedType.getSimpleName() + ", got "
                    + (parameter == null ? "null" : parameter.getClass().getSimpleName()));
        }
        return expectedType.cast(parameter);
    }
}
