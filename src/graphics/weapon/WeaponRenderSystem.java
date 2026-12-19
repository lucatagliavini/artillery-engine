package graphics.weapon;

import ecs.GameSystem;
import ecs.Stage;
import ecs.World;
import ecs.components.AircraftComponent;
import ecs.components.ProjectileComponent;
import ecs.components.TransformComponent;
import ecs.components.VelocityComponent;
import game.weapon.WeaponParams;
import graphics.puppet.PuppetParts;
import graphics.puppet.PuppetParts.Sprite;
import graphics.renderer2d.Camera2D;
import graphics.renderer2d.Renderer2D;
import math.Vector2D;

/**********************************************************************************************
 * Disegna proiettili e aerei, rivolti dove vanno. L'arma in mano la disegna CharacterRenderSystem insieme al braccio.
 * Va registrato dopo CharacterRenderSystem e prima di RenderSystem: i detriti stanno davanti.
 */
public final class WeaponRenderSystem implements GameSystem {

    private final Renderer2D mRenderer;
    private final Camera2D mCamera;
    private final WeaponArt mArt;
    private final double fFigureHeight;


    public WeaponRenderSystem(Renderer2D mRenderer, Camera2D mCamera, WeaponArt mArt, double fFigureHeight) {
        this.mRenderer = mRenderer;
        this.mCamera = mCamera;
        this.mArt = mArt;
        this.fFigureHeight = fFigureHeight;
    }

    @Override
    public Stage getStage() {
        return Stage.RENDER;
    }

    @Override
    public void update(World w, double fAlpha) {
        int nLevel = PuppetParts.levelFor(this.fFigureHeight * this.mCamera.getZoom() * this.mRenderer.getViewport().getScale());
        w.view(AircraftComponent.class, TransformComponent.class).forEach((e, a, t) -> {
            if (a.mWeapon.params() instanceof WeaponParams.AirStrike p) this.draw(this.mArt.plane(p.plane(), nLevel), t.vPosition, a.fSpeed, 0);
        });
        w.view(ProjectileComponent.class, TransformComponent.class).forEach((e, p, t) -> {
            Vector2D v = w.getComponent(e, VelocityComponent.class).vVelocity;
            this.draw(this.mArt.of(p.mWeapon).proiettile(nLevel), t.vPosition, v.getX(), v.getY());
        });
    }

    /** Verso sinistra l'immagine si specchia prima di girarla, cosi' non finisce a testa in giu'. */
    private void draw(Sprite s, Vector2D vPos, double vx, double vy) {
        this.mRenderer.pushTransform();
        this.mRenderer.translate(vPos.getX(), vPos.getY());
        this.mRenderer.scale(vx < 0 ? -1 : 1, 1);
        this.mRenderer.rotate(Math.atan2(vy, Math.abs(vx)));
        this.mRenderer.scale(s.scale(), s.scale());
        this.mRenderer.drawTexture(s.texture(), -s.pivotX(), -s.pivotY());
        this.mRenderer.popTransform();
    }
}
