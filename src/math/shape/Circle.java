package math.shape;

import math.MathUtils;
import math.Vector2D;
import math.common.Rotatable;
import math.common.Scalable;

public class Circle extends Shape implements Rotatable, Scalable {

    // Un circle e' denominato solo con queste variabili:
    protected Vector2D vCenter;
    protected double fRadius;

    // Variabili derivate:
    protected double fDiameter;
    protected AABB mAABB;


    /** Costruttore del cerchio. */
    public Circle(Vector2D vCenter, double fRadius) {
        super(ShapeType.CIRCLE);
        this.vCenter = new Vector2D(vCenter);
        this.fRadius = fRadius;
        this.fDiameter = this.fRadius * 2.0;
        this.mAABB = new AABB(this.vCenter, this.fDiameter, this.fDiameter);
    }

    @Override
    public void setCenter(Vector2D vCenter) {
        this.vCenter.set(vCenter);
        this.mAABB.setCenter(this.vCenter);
    }

    @Override
    public Vector2D getCenter() {
        return this.vCenter;
    }

    /** Preleviamo il raggio del cerchio. */
    public double getRadius() {
        return this.fRadius;
    }

    /** Settiamo il raggio del cerchio. */
    public void setRadius(double radius) {
        this.fRadius = radius;
        this.fDiameter = this.fRadius * 2.0;
        this.mAABB.setSize(this.fDiameter, this.fDiameter);
    }

    @Override
    public void scale(double fFactor) {
        setRadius(this.fRadius * fFactor);
    }

    @Override
    public void rotate(double fAngle) {
        // Un cerchio è simmetrico: la rotazione non modifica la geometria.
        // Il metodo esiste per contratto ma è intenzionalmente vuoto.
    }

    @Override
    public void rotateAround(Vector2D vPivot, double fAngle) {
        // Ruotare un cerchio attorno a un punto esterno
        // sposta il suo centro lungo un arco:
        double fCos = MathUtils.cos(fAngle);
        double fSin = MathUtils.sin(fAngle);
        Vector2D vNewCenter = Vector2D.rotate(vCenter, vPivot, fCos, fSin);
        setCenter(vNewCenter);
    }

    /** READ-ONLY: Non modificare il vettore restituito. */
    @Override
    public AABB getBoundingBox() {
        return this.mAABB;
    }
}
