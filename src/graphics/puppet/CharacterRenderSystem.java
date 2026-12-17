package graphics.puppet;

import core.config.CharacterSettings;
import ecs.Entity;
import ecs.GameSystem;
import ecs.Stage;
import ecs.World;
import ecs.components.CharacterComponent;
import ecs.components.CharacterComponent.State;
import ecs.components.CircleColliderComponent;
import ecs.components.TransformComponent;
import ecs.components.VelocityComponent;
import game.character.CharacterControllerSystem;
import graphics.puppet.Puppet.Placed;
import graphics.puppet.PuppetParts.Part;
import graphics.puppet.PuppetParts.Sprite;
import graphics.renderer2d.Camera2D;
import graphics.renderer2d.Renderer2D;
import math.Vector2D;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.function.DoubleSupplier;
import java.util.function.Supplier;

/**********************************************************************************************
 * Disegna i personaggi come marionette, coi piedi sul fondo del cerchio fisico, e il mirino di chi e' di turno.
 * Va registrato prima di RenderSystem: proiettili e detriti stanno davanti.
 */
public final class CharacterRenderSystem implements GameSystem {

    /** Distanza del mirino dalle spalle e suo raggio (px). */
    private static final double AIM_DISTANCE = 60.0;
    private static final double AIM_RADIUS = 2.0;
    private static final int AIM_COLOR = 0xFFFFFFFF, AIM_OUTLINE = 0xFF202020;

    private record Item(CharacterComponent c, Vector2D position, Vector2D velocity, double radius, boolean active) {
        int priority() {
            return CharacterRenderSystem.priority(this.c, this.active);
        }
    }

    private final Renderer2D mRenderer;
    private final Camera2D mCamera;
    private final Supplier<Entity> mActive;
    private final CharacterSettings mSettings;
    private final PuppetCast mCast;
    private final DoubleSupplier mTime;
    private final List<Item> mItems = new ArrayList<>();

    /**
     * @param mActive personaggio di turno, null se non c'e'
     * @param mTime tempo di gioco (s), per respiro e movimenti continui
     */
    public CharacterRenderSystem(Renderer2D mRenderer, Camera2D mCamera, Supplier<Entity> mActive,
                                 CharacterSettings mSettings, PuppetCast mCast, DoubleSupplier mTime) {
        this.mRenderer = mRenderer;
        this.mCamera = mCamera;
        this.mActive = mActive;
        this.mSettings = mSettings;
        this.mCast = mCast;
        this.mTime = mTime;
    }

    @Override
    public Stage getStage() {
        return Stage.RENDER;
    }

    @Override
    public void update(World w, double fAlpha) {
        Entity mTurn = this.mActive.get();
        w.view(CharacterComponent.class, TransformComponent.class).forEach((e, c, t) -> this.mItems.add(new Item(c, t.vPosition,
                w.getComponent(e, VelocityComponent.class).vVelocity,
                w.getComponent(e, CircleColliderComponent.class).fRadius, e.equals(mTurn))));
        this.mItems.sort(Comparator.comparingInt(Item::priority));
        double fTime = this.mTime.getAsDouble();
        for (Item i : this.mItems) {
            this.drawPuppet(i, fTime);
            if (i.active()) this.drawAim(i);
        }
        this.mItems.clear();
    }

    /** Ordine di disegno: fermi, in movimento, di turno. */
    public static int priority(CharacterComponent c, boolean bActive) {
        if (bActive) return 2;
        return c.bWalking || c.state != State.GROUNDED ? 1 : 0;
    }

    private void drawPuppet(Item i, double fTime) {
        CharacterComponent c = i.c();
        PuppetParts mParts = this.mCast.get(c.nTeam, c.mSheet);
        PuppetPose mPose = PuppetPose.of(c, i.active(), i.velocity().getX(), i.velocity().getY(), fTime);
        int nLevel = mParts.levelFor(this.mSettings.height() * this.mCamera.getZoom() * this.mRenderer.getViewport().getScale());
        double k = this.mSettings.height() / PuppetParts.FIGURE_HEIGHT;
        this.mRenderer.pushTransform();
        this.mRenderer.translate(i.position().getX(), i.position().getY() + i.radius());
        this.mRenderer.scale(k * c.nFacing, k);
        for (Placed p : Puppet.layout(mPose, c.mSheet.build())) {
            Sprite s = p.part() == Part.HEAD ? mParts.head(mPose.face(), nLevel) : mParts.get(p.part(), p.layer(), p.far(), nLevel);
            this.mRenderer.pushTransform();
            this.mRenderer.translate(p.x(), p.y());
            this.mRenderer.rotate(p.angle());
            this.mRenderer.scale(s.scale(), s.scale());
            this.mRenderer.drawTexture(s.texture(), -s.pivotX(), -s.pivotY());
            this.mRenderer.popTransform();
        }
        this.mRenderer.popTransform();
    }

    private void drawAim(Item i) {
        double x = i.position().getX() + Math.cos(i.c().fAim) * AIM_DISTANCE;
        double y = i.position().getY() - CharacterControllerSystem.AIM_HEIGHT + Math.sin(i.c().fAim) * AIM_DISTANCE;
        this.mRenderer.setFillColor(AIM_OUTLINE);
        this.mRenderer.fillCircle(x, y, AIM_RADIUS + 1);
        this.mRenderer.setFillColor(AIM_COLOR);
        this.mRenderer.fillCircle(x, y, AIM_RADIUS);
    }
}
