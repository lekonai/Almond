package org.acme.temp.datastores;

import java.util.List;
import org.acme.geometry.BoundingBox;
import org.acme.management.LandManagementMethod;

/**
 * Field
 * 
 * @param bounds
 * @param method
 * @param plants
 * @param animals
 */
public record Field(BoundingBox bounds, LandManagementMethod method, List<Plant> plants,
        List<Animal> animals) {
    public Field {
        plants = List.copyOf(plants);
        animals = List.copyOf(animals);
    }
}
