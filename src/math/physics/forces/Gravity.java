package math.physics.forces;

import math.Vector2D;
import math.physics.body.BodyType;
import math.physics.body.RigidBody;

public class Gravity implements ForceGenerator {

    private static final double DEFAULT_GRAVITY = 9.81;

    private final Vector2D vGravity;
    // Vettore pre-allocato per evitare allocazioni in applyForce():
    private final Vector2D vForceTemp = new Vector2D();

    public Gravity() {
        this.vGravity = new Vector2D(0.0, DEFAULT_GRAVITY);
    }

    public Gravity(double fGravityX, double fGravityY) {
        this.vGravity = new Vector2D(fGravityX, fGravityY);
    }

    @Override
    public void applyForce(RigidBody mBody, double fDeltaTime) {
        if (mBody.getType() != BodyType.DYNAMIC) return;
        vForceTemp.set(
                vGravity.getX() * mBody.getMass(),
                vGravity.getY() * mBody.getMass()
        );
        mBody.applyForce(vForceTemp);
    }

    public void setGravity(double fGravityX, double fGravityY) {
        this.vGravity.set(fGravityX, fGravityY);
    }

    public Vector2D getGravity() {
        return this.vGravity;
    }
}
