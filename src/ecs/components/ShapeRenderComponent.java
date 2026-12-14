package ecs.components;

import ecs.Component;
import math.shape.Shape;

public class ShapeRenderComponent implements Component {

    public final Shape mShape;
    public int iColor;
    public boolean bFill;

    public ShapeRenderComponent(Shape mShape, int iColor, boolean bFill) {
        this.mShape = mShape;
        this.iColor = iColor;
        this.bFill = bFill;
    }
}
