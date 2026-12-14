package math.physics.forces;

import math.physics.body.RigidBody;

public interface ForceGenerator {

    /**
     * Applica la forza al RigidBody dato.
     * Chiamato dal PhysicsWorld ad ogni frame prima dell'integrazione.
     * @param mBody il corpo a cui applicare la forza
     * @param fDeltaTime il timestep corrente in secondi
     */
    void applyForce(RigidBody mBody, double fDeltaTime);
}