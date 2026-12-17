package ecs.systems;

import ecs.GameSystem;
import ecs.Stage;
import ecs.World;
import ecs.components.ShapeRenderComponent;
import ecs.components.TransformComponent;
import graphics.renderer2d.Renderer2D;
import math.shape.AABB;
import math.shape.Circle;
import math.shape.Polygon;
import math.shape.Shape;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

/** Disegna le forme delle entity in ordine di layer. */
public class RenderSystem implements GameSystem {

    /** Entity da disegnare nel frame corrente. */
    public record Item(TransformComponent mTransform, ShapeRenderComponent mShapeRender) {
    }

    private static final Comparator<Item> BY_LAYER = Comparator.comparingInt(i -> i.mShapeRender().iLayer);

    private static final double OUTLINE_WIDTH = 0.8;

    private final Renderer2D mRenderer;
    private final List<Item> mItems = new ArrayList<>();

    public RenderSystem(Renderer2D mRenderer) {
        this.mRenderer = mRenderer;
    }

    @Override
    public Stage getStage() {
        return Stage.RENDER;
    }

    @Override
    public void update(World mWorld, double fAlpha) {
        mWorld.view(TransformComponent.class, ShapeRenderComponent.class).forEach(
                (mEntity, mTransform, mShapeRender) -> this.mItems.add(new Item(mTransform, mShapeRender)));
        sortByLayer(this.mItems);
        for (Item i : this.mItems) drawEntity(i.mTransform(), i.mShapeRender());
        this.mItems.clear();
    }

    /** Layer crescente; a parita' di layer resta l'ordine di inserimento. */
    public static void sortByLayer(List<Item> mItems) {
        mItems.sort(BY_LAYER);
    }

    private void drawEntity(TransformComponent mTransform, ShapeRenderComponent mShapeRender) {
        mRenderer.pushTransform();
        mRenderer.translate(mTransform.vPosition.getX(), mTransform.vPosition.getY());
        mRenderer.rotate(mTransform.fRotation);
        mRenderer.scale(mTransform.fScale, mTransform.fScale);

        if (mShapeRender.bFill) {
            mRenderer.setFillColor(mShapeRender.iColor);
        } else {
            mRenderer.setStrokeColor(mShapeRender.iColor);
        }

        drawShape(mShapeRender.mShape, mShapeRender.bFill);
        if (mShapeRender.bFill && mShapeRender.iOutline != 0) {
            mRenderer.setStrokeColor(mShapeRender.iOutline);
            mRenderer.setStrokeWidth(OUTLINE_WIDTH);
            drawShape(mShapeRender.mShape, false);
        }

        mRenderer.popTransform();
    }

    private void drawShape(Shape mShape, boolean bFill) {
        switch (mShape.getType()) {
            case CIRCLE -> {
                Circle mCircle = (Circle) mShape;
                if (bFill) {
                    mRenderer.fillCircle(
                            mCircle.getCenter().getX(), mCircle.getCenter().getY(), mCircle.getRadius());
                } else {
                    mRenderer.strokeCircle(
                            mCircle.getCenter().getX(), mCircle.getCenter().getY(), mCircle.getRadius());
                }
            }
            case AABB -> {
                AABB mAabb = (AABB) mShape;
                double fHalfW = mAabb.getWidth() / 2.0;
                double fHalfH = mAabb.getHeight() / 2.0;
                double fX = mAabb.getCenter().getX() - fHalfW;
                double fY = mAabb.getCenter().getY() - fHalfH;
                if (bFill) {
                    mRenderer.fillRect(fX, fY, mAabb.getWidth(), mAabb.getHeight());
                } else {
                    mRenderer.strokeRect(fX, fY, mAabb.getWidth(), mAabb.getHeight());
                }
            }
            case POLYGON -> {
                Polygon mPolygon = (Polygon) mShape;
                int nCount = mPolygon.getVertexCount();
                double[] fXs = new double[nCount];
                double[] fYs = new double[nCount];
                for (int i = 0; i < nCount; i++) {
                    fXs[i] = mPolygon.getVertex(i).getX();
                    fYs[i] = mPolygon.getVertex(i).getY();
                }
                if (bFill) {
                    mRenderer.fillPolygon(fXs, fYs);
                } else {
                    mRenderer.strokePolygon(fXs, fYs);
                }
            }
        }
    }
}
