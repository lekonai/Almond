package org.acme.systems;

import org.acme.parameters.ParameterSet;
import org.acme.temp.parameters.*;

public abstract class AbstractSystem {
    // Function should take a set of input parameters and return what needs to change in the form of
    // ParameterSet
    public abstract ParameterSet step(ParameterSet parameters);
}
