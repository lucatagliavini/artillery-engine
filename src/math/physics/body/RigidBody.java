package math.physics.body;

import math.Vector2D;
import math.common.Rotatable;
import math.shape.Shape;

public class RigidBody {

    // --------------------------------------------------------
    // COSTANTI
    // --------------------------------------------------------
    private static final double MIN_MASS    = 1e-6;
    private static final double MIN_INERTIA = 1e-6;

    // --------------------------------------------------------
    // IDENTITÀ
    // --------------------------------------------------------
    protected final Shape    mShape;
    protected final BodyType mType;

    // --------------------------------------------------------
    // TRASLAZIONE
    // --------------------------------------------------------
    protected final Vector2D vPosition;
    protected final Vector2D vVelocity;
    protected final Vector2D vForceAccum;
    protected final double   fMass;
    protected final double   fInvMass;

    // --------------------------------------------------------
    // ROTAZIONE
    // --------------------------------------------------------
    protected double fAngle;
    protected double fAngularVelocity;
    protected double fTorqueAccum;
    protected final double fInertia;
    protected final double fInvInertia;

    // --------------------------------------------------------
    // MATERIALE FISICO
    // --------------------------------------------------------
    protected double fRestitution;  // coefficiente di rimbalzo [0, 1]
    protected double fFriction;     // coefficiente di attrito  [0, 1]
    protected double fLinearDamping;  // smorzamento lineare  [0, 1]
    protected double fAngularDamping; // smorzamento angolare [0, 1]

    // --------------------------------------------------------
    // COSTRUTTORE
    // --------------------------------------------------------
    public RigidBody(Shape mShape, BodyType mType,
                     double fMass,    double fInertia,
                     double fRestitution, double fFriction,
                     double fLinearDamping, double fAngularDamping) {
        this.mShape          = mShape;
        this.mType           = mType;
        this.fRestitution    = fRestitution;
        this.fFriction       = fFriction;
        this.fLinearDamping  = fLinearDamping;
        this.fAngularDamping = fAngularDamping;

        this.vPosition   = new Vector2D(mShape.getCenter());
        this.vVelocity   = new Vector2D();
        this.vForceAccum = new Vector2D();

        this.fAngle           = 0.0;
        this.fAngularVelocity = 0.0;
        this.fTorqueAccum     = 0.0;

        // Static e Kinematic hanno massa e inerzia infinite → invMass = 0:
        if (mType == BodyType.STATIC || mType == BodyType.KINEMATIC) {
            this.fMass       = 0.0;
            this.fInvMass    = 0.0;
            this.fInertia    = 0.0;
            this.fInvInertia = 0.0;
        } else {
            this.fMass       = Math.max(fMass, MIN_MASS);
            this.fInvMass    = 1.0 / this.fMass;
            this.fInertia    = Math.max(fInertia, MIN_INERTIA);
            this.fInvInertia = 1.0 / this.fInertia;
        }
    }

    // --------------------------------------------------------
    // APPLICAZIONE FORZE
    // --------------------------------------------------------

    /** Applica una forza al centro di massa (nessun torque). */
    public void applyForce(Vector2D vForce) {
        if (mType != BodyType.DYNAMIC) return;
        vForceAccum.set(
                vForceAccum.getX() + vForce.getX(),
                vForceAccum.getY() + vForce.getY()
        );
    }

    /** Applica una forza in un punto specifico (genera anche torque). */
    public void applyForceAtPoint(Vector2D vForce, Vector2D vPoint) {
        if (mType != BodyType.DYNAMIC) return;
        applyForce(vForce);
        double rx = vPoint.getX() - vPosition.getX();
        double ry = vPoint.getY() - vPosition.getY();
        fTorqueAccum += rx * vForce.getY() - ry * vForce.getX();
    }

    /** Applica un impulso lineare istantaneo. */
    public void applyImpulse(double fImpulseX, double fImpulseY) {
        if (mType != BodyType.DYNAMIC) return;
        vVelocity.set(
                vVelocity.getX() + fImpulseX * fInvMass,
                vVelocity.getY() + fImpulseY * fInvMass
        );
    }

    /** Applica un impulso in un punto specifico. */
    public void applyImpulseAtPoint(double fImpulseX, double fImpulseY, Vector2D vPoint) {
        if (mType != BodyType.DYNAMIC) return;
        applyImpulse(fImpulseX, fImpulseY);
        double rx = vPoint.getX() - vPosition.getX();
        double ry = vPoint.getY() - vPosition.getY();
        fAngularVelocity += fInvInertia * (rx * fImpulseY - ry * fImpulseX);
    }

    // --------------------------------------------------------
    // INTEGRAZIONE VERLET
    // --------------------------------------------------------

    public void integrate(double fDeltaTime) {
        if (mType != BodyType.DYNAMIC) return;

        // Traslazione:
        double fAccX = vForceAccum.getX() * fInvMass;
        double fAccY = vForceAccum.getY() * fInvMass;

        vVelocity.set(
                vVelocity.getX() + fAccX * fDeltaTime,
                vVelocity.getY() + fAccY * fDeltaTime
        );

        // Smorzamento lineare — simula attrito dell'aria:
        vVelocity.set(
                vVelocity.getX() * (1.0 - fLinearDamping * fDeltaTime),
                vVelocity.getY() * (1.0 - fLinearDamping * fDeltaTime)
        );

        vPosition.set(
                vPosition.getX() + vVelocity.getX() * fDeltaTime,
                vPosition.getY() + vVelocity.getY() * fDeltaTime
        );

        // Rotazione:
        double fAngularAcc = fTorqueAccum * fInvInertia;
        fAngularVelocity  += fAngularAcc * fDeltaTime;

        // Smorzamento angolare:
        fAngularVelocity *= (1.0 - fAngularDamping * fDeltaTime);
        fAngle           += fAngularVelocity * fDeltaTime;

        // Sincronizziamo la Shape — usiamo Rotatable invece di instanceof Polygon:
        mShape.setCenter(vPosition);
        if (mShape instanceof Rotatable) {
            ((Rotatable) mShape).rotate(fAngle);
        }

        // Reset accumulatori:
        vForceAccum.set(0.0, 0.0);
        fTorqueAccum = 0.0;
    }

    // --------------------------------------------------------
    // GETTER
    // --------------------------------------------------------
    public Shape    getShape()              { return mShape;            }
    public BodyType getType()               { return mType;             }
    public Vector2D getPosition()           { return vPosition;         }
    public Vector2D getVelocity()           { return vVelocity;         }
    public double   getAngle()              { return fAngle;            }
    public double   getAngularVelocity()    { return fAngularVelocity;  }
    public double   getMass()               { return fMass;             }
    public double   getInvMass()            { return fInvMass;          }
    public double   getInertia()            { return fInertia;          }
    public double   getInvInertia()         { return fInvInertia;       }
    public double   getRestitution()        { return fRestitution;      }
    public double   getFriction()           { return fFriction;         }
    public double   getLinearDamping()      { return fLinearDamping;    }
    public double   getAngularDamping()     { return fAngularDamping;   }

    // SETTER per proprietà modificabili a runtime:
    public void setVelocity(Vector2D vVelocity)  { this.vVelocity.set(vVelocity);  }
    public void setRestitution(double fValue)     { this.fRestitution = fValue;     }
    public void setFriction(double fValue)        { this.fFriction = fValue;        }
    public void setLinearDamping(double fValue)   { this.fLinearDamping = fValue;   }
    public void setAngularDamping(double fValue)  { this.fAngularDamping = fValue;  }
}
