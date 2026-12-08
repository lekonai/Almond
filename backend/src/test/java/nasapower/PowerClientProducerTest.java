package nasapower;

import io.quarkus.test.junit.QuarkusTest;
import jakarta.inject.Inject;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertNotNull;

@QuarkusTest
class PowerClientProducerTest {

    @Inject
    PowerClient power;

    @Test
    void clientIsInjected() {
        assertNotNull(power);
    }
}
