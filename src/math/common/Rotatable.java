package math.common;

import math.Vector2D;

/** Indica che una Shape supporta la rotazione attorno al proprio centro. */
public interface Rotatable {
    void rotate(double fAngle);
    void rotateAround(Vector2D vPivot, double fAngle);
}