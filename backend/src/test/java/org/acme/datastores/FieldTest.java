package org.acme.datastores;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import java.util.ArrayList;
import java.util.List;
import org.acme.geometry.BoundingBox;
import org.acme.geometry.Point;
import org.acme.management.Grazing;
import org.acme.temp.datastores.Animal;
import org.acme.temp.datastores.Field;
import org.acme.temp.datastores.Plant;
import org.acme.temp.datastores.SeasonalData;
import org.junit.jupiter.api.Test;

class FieldTest {
    private final BoundingBox bounds = new BoundingBox(new Point(0, 0), new Point(10, 5));
    private final Plant plant = new Plant(1, 0.5, 0.2, new SeasonalData(3, 9), 2.0);
    private final Animal animal = new Animal(1, 10.0, 4.0, 1.5);

    @Test
    void keepsItsValues() {
        Field field = new Field(bounds, new Grazing(0.5), List.of(plant), List.of(animal));

        assertEquals(bounds, field.bounds());
        assertEquals(new Grazing(0.5), field.method());
        assertEquals(List.of(plant), field.plants());
        assertEquals(List.of(animal), field.animals());
    }

    @Test
    void copiesListsSoLaterChangesDoNotAffectIt() {
        List<Plant> plants = new ArrayList<>(List.of(plant));
        List<Animal> animals = new ArrayList<>(List.of(animal));
        Field field = new Field(bounds, new Grazing(0.5), plants, animals);

        plants.clear();
        animals.clear();

        assertEquals(1, field.plants().size());
        assertEquals(1, field.animals().size());
    }

    @Test
    void listsCannotBeModified() {
        Field field = new Field(bounds, new Grazing(0.5), List.of(), List.of());

        assertThrows(UnsupportedOperationException.class, () -> field.plants().add(plant));
        assertThrows(UnsupportedOperationException.class, () -> field.animals().add(animal));
    }

    @Test
    void rejectsNullLists() {
        assertThrows(NullPointerException.class,
                () -> new Field(bounds, new Grazing(0.5), null, List.of()));
        assertThrows(NullPointerException.class,
                () -> new Field(bounds, new Grazing(0.5), List.of(), null));
    }
}
