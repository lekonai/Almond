package org.acme.temp.datastores;


/**
 * Animal
 * 
 * @param id
 * @param foodNeeded
 * @param yield
 * @param fecesExcretionRate
 */
public record Animal(int id, double foodNeeded, double yield, double fecesExcretionRate) {
}
