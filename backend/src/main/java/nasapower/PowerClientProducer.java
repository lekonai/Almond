package nasapower;

import java.nio.file.Path;
import org.eclipse.microprofile.config.inject.ConfigProperty;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.enterprise.inject.Produces;

@ApplicationScoped
public class PowerClientProducer {

    @Produces
    @ApplicationScoped
    PowerClient powerClient(@ConfigProperty(name = "nasa.power.cache-dir") String cacheDir) {
        return PowerClient.builder().cacheDirectory(Path.of(cacheDir)).build();
    }

    {
    }
}
