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

public class RenderSystem implements GameSystem {

    private final Renderer2D mRenderer;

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
                (mEntity, mTransform, mShapeRender) -> drawEntity(mTransform, mShapeRender));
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
