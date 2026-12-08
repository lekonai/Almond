package org.acme.management;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import org.junit.jupiter.api.Test;

class LandManagementMethodTest {
    @Test
    void grazingStoresIntensity() {
        LandManagementMethod method = new Grazing(0.7);

        assertEquals(0.7, assertInstanceOf(Grazing.class, method).intensity());
    }

    @Test
    void tillageStoresTimesPerYear() {
        LandManagementMethod method = new Tillage(2);

        assertEquals(2, assertInstanceOf(Tillage.class, method).timesPerYear());
    }
}
