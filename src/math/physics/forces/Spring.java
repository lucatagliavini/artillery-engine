package math.physics.forces;

import math.MathUtils;
import math.Vector2D;
import math.physics.body.BodyType;
import math.physics.body.RigidBody;

public class Spring implements ForceGenerator {

    // Costanti della molla:
    private static final double MIN_STIFFNESS   = 0.0;
    private static final double MIN_DAMPING     = 0.0;
    private static final double MIN_REST_LENGTH = 0.0;

    /** Il corpo all'altro estremo della molla. */
    private final RigidBody mOtherBody;

    /** Costante elastica (rigidità). */
    private double fStiffness;

    /** Smorzamento della molla (evita oscillazioni infinite). */
    private double fDamping;

    /** Lunghezza naturale della molla a riposo. */
    private double fRestLength;

    // Vettori pre-allocati:
    private final Vector2D vDelta     = new Vector2D();
    private final Vector2D vForceTemp = new Vector2D();

    public Spring(RigidBody mOtherBody, double fStiffness,
                  double fDamping,      double fRestLength) {
        this.mOtherBody  = mOtherBody;
        this.fStiffness  = Math.max(fStiffness,  MIN_STIFFNESS);
        this.fDamping    = Math.max(fDamping,    MIN_DAMPING);
        this.fRestLength = Math.max(fRestLength, MIN_REST_LENGTH);
    }

    @Override
    public void applyForce(RigidBody mBody, double fDeltaTime) {
        if (mBody.getType() != BodyType.DYNAMIC) return;

        // Vettore dal corpo corrente all'altro estremo:
        vDelta.set(
                mOtherBody.getPosition().getX() - mBody.getPosition().getX(),
                mOtherBody.getPosition().getY() - mBody.getPosition().getY()
        );

        double fDistance = Math.sqrt(vDelta.getX() * vDelta.getX()
                + vDelta.getY() * vDelta.getY());

        // Evitiamo divisione per zero:
        if (fDistance <= MathUtils.ZERO) return;

        // Direzione normalizzata:
        double fInvDist = 1.0 / fDistance;
        double fDirX    = vDelta.getX() * fInvDist;
        double fDirY    = vDelta.getY() * fInvDist;

        // Legge di Hooke: F = k * (distanza - lunghezzaNaturale)
        double fSpringForce = fStiffness * (fDistance - fRestLength);

        // Smorzamento: Fd = -d * dot(velocitàRelativa, direzione)
        double fRelVelX = mOtherBody.getVelocity().getX() - mBody.getVelocity().getX();
        double fRelVelY = mOtherBody.getVelocity().getY() - mBody.getVelocity().getY();
        double fDampingForce = fDamping * (fRelVelX * fDirX + fRelVelY * fDirY);

        // Forza totale:
        double fTotalForce = fSpringForce + fDampingForce;
        vForceTemp.set(fDirX * fTotalForce, fDirY * fTotalForce);
        mBody.applyForce(vForceTemp);
    }

    public void setStiffness(double fStiffness)   { this.fStiffness   = fStiffness;   }
    public void setDamping(double fDamping)        { this.fDamping     = fDamping;     }
    public void setRestLength(double fRestLength)  { this.fRestLength  = fRestLength;  }
    public double getStiffness()                   { return fStiffness;                }
    public double getDamping()                     { return fDamping;                  }
    public double getRestLength()                  { return fRestLength;               }
}
