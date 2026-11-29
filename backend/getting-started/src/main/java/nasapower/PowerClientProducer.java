package nasapower;

import jakarta.enterprise.context.ApplicationScoped;
import jakarta.enterprise.inject.Produces;
import org.eclipse.microprofile.config.inject.ConfigProperty;

import java.nio.file.Path;

@ApplicationScoped
public class PowerClientProducer {

    @Produces
    @ApplicationScoped
    PowerClient powerClient(@ConfigProperty(name = "nasa.power.cache-dir") String cacheDir) {
        return PowerClient.builder()
                .cacheDirectory(Path.of(cacheDir))
                .build();
    }
 {    
}
}
