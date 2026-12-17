package ecs.components;

import ecs.Component;
import math.shape.Shape;

public class ShapeRenderComponent implements Component {

    public final Shape mShape;
    public int iColor;
    public boolean bFill;
    /** Bordo attorno al riempimento (ARGB); 0 = nessuno. */
    public int iOutline = 0;
    /** Ordine di disegno, vedi RenderLayer. */
    public int iLayer;

    public ShapeRenderComponent(Shape mShape, int iColor, boolean bFill) {
        this(mShape, iColor, bFill, 0);
    }

    public ShapeRenderComponent(Shape mShape, int iColor, boolean bFill, int iLayer) {
        this.mShape = mShape;
        this.iColor = iColor;
        this.bFill = bFill;
        this.iLayer = iLayer;
    }
}
