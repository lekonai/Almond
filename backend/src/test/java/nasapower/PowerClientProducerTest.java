package nasapower;

import static org.junit.jupiter.api.Assertions.assertNotNull;
import org.junit.jupiter.api.Test;
import io.quarkus.test.junit.QuarkusTest;
import jakarta.inject.Inject;

@QuarkusTest
class PowerClientProducerTest {

    @Inject
    PowerClient power;

    @Test
    void clientIsInjected() {
        assertNotNull(power);
    }
}
