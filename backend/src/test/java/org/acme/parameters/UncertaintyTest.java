package org.acme.parameters;

import static org.junit.jupiter.api.Assertions.assertEquals;
import org.acme.temp.parameters.Uncertainty;
import org.junit.jupiter.api.Test;

class UncertaintyTest {
    @Test
    void storesMeanAndVariance() {
        Uncertainty uncertainty = new Uncertainty(2.5f, 0.4f);

        assertEquals(2.5f, uncertainty.getMean());
        assertEquals(0.4f, uncertainty.getVariance());
    }
}
