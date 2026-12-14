package math.shape;

import math.Vector2D;

public abstract class Shape {

    // La tipologia di SHAPE:
    protected ShapeType mType;


    /** Costruttore della SHAPE. */
    public Shape(ShapeType mType) {
        this.mType = mType;
    }

    /** Tipo di shape. */
    public ShapeType getType() {
        return this.mType;
    }

    /** Centro della shape in world space. */
    public abstract Vector2D getCenter();

    /** Aggiorniamo il centro della shape. */
    public abstract void setCenter(Vector2D vCenter);

    /** Restituisce la AABB che contiene la shape, utile per broadphase. */
    public abstract AABB getBoundingBox();
}
