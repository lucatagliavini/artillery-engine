package graphics.puppet;

import animation.Support;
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
import graphics.weapon.WeaponSprites;
import math.Vector2D;
import terrain.TerrainMask;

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

    /** Chi si rialza: pendenza massima del terreno che segue (px per px), e gradino (px) oltre cui e' un muro. */
    private static final double RISE_SLOPE = 0.8, RISE_WALL = 18;
    /** Distanza del mirino dalle spalle, in altezze della figura, e suo raggio (px). */
    private static final double AIM_DISTANCE = 1.65;
    private static final double AIM_RADIUS = 2.0;
    /** Quanto sopra e sotto i piedi si cerca il terreno (px), e colonne di cui si fa la media per non scattare. */
    private static final int GROUND_UP = 18, GROUND_DOWN = 20, GROUND_SPAN = 1;
    private static final int AIM_COLOR = 0xFFFFFFFF, AIM_OUTLINE = 0xFF202020;

    /** Durata della fiammata (s). */
    private static final double FLASH_TIME = 0.12;

    /**
     * Arma in mano a chi e' di turno.
     * @param shotAge tempo dall'ultimo sparo (s)
     */
    public record Held(WeaponSprites sprites, double shotAge) {}

    private record Item(Entity entity, CharacterComponent c, Vector2D position, Vector2D velocity, double radius, boolean active) {
        int priority() {
            return CharacterRenderSystem.priority(this.c, this.active);
        }
    }

    private final Renderer2D mRenderer;
    private final Camera2D mCamera;
    private final Supplier<Entity> mActive;
    private final CharacterSettings mSettings;
    private final PuppetCast mCast;
    private final TerrainMask mMask;
    private final DoubleSupplier mTime;
    /** Arma di chi e' di turno; null se a mani vuote. */
    private final Supplier<Held> mHeld;
    private final List<Item> mItems = new ArrayList<>();

    /**
     * @param mActive personaggio di turno, null se non c'e'
     * @param mTime tempo di gioco (s), per respiro e movimenti continui
     */
    public CharacterRenderSystem(Renderer2D mRenderer, Camera2D mCamera, Supplier<Entity> mActive,
                                 CharacterSettings mSettings, PuppetCast mCast, TerrainMask mMask, DoubleSupplier mTime) {
        this(mRenderer, mCamera, mActive, mSettings, mCast, mMask, mTime, () -> null);
    }

    /** @param mHeld arma di chi e' di turno, null se a mani vuote */
    public CharacterRenderSystem(Renderer2D mRenderer, Camera2D mCamera, Supplier<Entity> mActive, CharacterSettings mSettings,
                                 PuppetCast mCast, TerrainMask mMask, DoubleSupplier mTime, Supplier<Held> mHeld) {
        this.mRenderer = mRenderer;
        this.mCamera = mCamera;
        this.mActive = mActive;
        this.mSettings = mSettings;
        this.mCast = mCast;
        this.mMask = mMask;
        this.mTime = mTime;
        this.mHeld = mHeld;
    }

    @Override
    public Stage getStage() {
        return Stage.RENDER;
    }

    @Override
    public void update(World w, double fAlpha) {
        Entity mTurn = this.mActive.get();
        w.view(CharacterComponent.class, TransformComponent.class).forEach((e, c, t) -> this.mItems.add(new Item(e, c, t.vPosition,
                w.getComponent(e, VelocityComponent.class).vVelocity,
                w.getComponent(e, CircleColliderComponent.class).fRadius, e.equals(mTurn))));
        this.mItems.sort(Comparator.comparingInt(Item::priority));
        double fTime = this.mTime.getAsDouble();
        Gaze mGaze = Gaze.of(w, this.mSettings.height());
        for (Item i : this.mItems) {
            this.drawPuppet(i, mGaze, fTime);
            if (i.active()) this.drawAim(i);
        }
        this.mItems.clear();
    }

    /** Ordine di disegno: fermi, in movimento, di turno. */
    public static int priority(CharacterComponent c, boolean bActive) {
        if (bActive) return 2;
        return c.bWalking || c.state != State.GROUNDED ? 1 : 0;
    }

    private void drawPuppet(Item i, Gaze mGaze, double fTime) {
        CharacterComponent c = i.c();
        PuppetParts mParts = this.mCast.get(c.nTeam, c.mSheet);
        int nLevel = PuppetParts.levelFor(this.mSettings.height() * this.mCamera.getZoom() * this.mRenderer.getViewport().getScale());
        double k = this.mSettings.height() / PuppetParts.FIGURE_HEIGHT;
        double fFeet = i.position().getY() + i.radius();
        Support mSupport = PuppetPose.supportOf(c);
        Puppet.Ground mGround = c.state != State.GROUNDED || mSupport == Support.nessuno ? Puppet.Ground.FLAT
                : x -> groundOffset(this.mMask, i.position().getX() + x * k * c.nFacing, fFeet) / k;
        PuppetPose mPose = mGaze.apply(i.entity(), c, i.position(),
                PuppetPose.of(c, i.active(), i.velocity().getX(), i.velocity().getY(), fTime, this.mSettings.height(), mGround.slope()));
        c.mShown = mPose.frame().angles();
        this.mRenderer.pushTransform();
        this.mRenderer.translate(i.position().getX(), fFeet);
        this.mRenderer.scale(k * c.nFacing, k);
        List<Placed> l = mSupport == Support.punti && c.state == State.GROUNDED
                ? RiseLayout.layout(c, i.active(), fTime, mGround, riseGround(this.mMask, i.position().getX(), fFeet, this.mSettings.height(), c.nFacing))
                : Puppet.layout(mPose, c.mSheet.build(), mGround, c.state == State.GROUNDED && mSupport == Support.piedi);
        // In aria e mentre si rialza non mira: niente arma in mano.
        Held mWeapon = i.active() && c.state == State.GROUNDED && !c.bRising ? this.mHeld.get() : null;
        for (int n = 0; n < l.size(); n++) {
            // Sotto il braccio vicino: il pugno copre l'impugnatura.
            if (mWeapon != null && n == l.size() - Puppet.ARM_PIECES) this.drawWeapon(mWeapon, Puppet.hand(l), nLevel, k);
            Placed p = l.get(n);
            Sprite s = p.part() == Part.HEAD ? mParts.head(mPose.face(), nLevel) : mParts.get(p.part(), p.layer(), p.far(), nLevel);
            this.mRenderer.pushTransform();
            this.mRenderer.translate(p.x(), p.y());
            this.mRenderer.rotate(p.angle());
            this.mRenderer.scale(p.part() == Part.HEAD && mPose.mirrorHead() ? -s.scale() : s.scale(), s.scale());
            this.mRenderer.drawTexture(s.texture(), -s.pivotX(), -s.pivotY());
            this.mRenderer.popTransform();
        }
        this.mRenderer.popTransform();
    }

    /** @param k px del mondo per unita' dello scheletro */
    private void drawWeapon(Held mWeapon, Puppet.Hand mHand, int nLevel, double k) {
        WeaponSprites w = mWeapon.sprites();
        this.mRenderer.pushTransform();
        this.mRenderer.translate(mHand.x(), mHand.y());
        this.mRenderer.rotate(mHand.angle());
        // Misure dell'arma in px del mondo; mirando dietro le spalle si ribalta, altrimenti sarebbe a testa in giu'.
        this.mRenderer.scale(1 / k, Math.cos(mHand.angle()) < 0 ? -1 / k : 1 / k);
        this.drawSprite(w.arma(nLevel), 0, 0);
        List<Sprite> mFlash = w.sparo(nLevel);
        int nFrame = (int) Math.min(mWeapon.shotAge() / FLASH_TIME * mFlash.size(), mFlash.size());
        if (nFrame < mFlash.size()) this.drawSprite(mFlash.get(nFrame), w.barrel(), w.muzzleY());
        this.mRenderer.popTransform();
    }

    private void drawSprite(Sprite s, double x, double y) {
        this.mRenderer.pushTransform();
        this.mRenderer.translate(x, y);
        this.mRenderer.scale(s.scale(), s.scale());
        this.mRenderer.drawTexture(s.texture(), -s.pivotX(), -s.pivotY());
        this.mRenderer.popTransform();
    }

    /** Quota del terreno in x rispetto ai piedi (px, positiva verso il basso); NaN davanti a un muro o sul vuoto. */
    public static double groundOffset(TerrainMask m, double x, double fFeet) {
        double fSum = 0;
        int n = 0;
        for (int dx = -GROUND_SPAN; dx <= GROUND_SPAN; dx++) {
            int nX = (int) Math.floor(x) + dx, y = (int) Math.floor(fFeet) - GROUND_UP;
            if (m.isSolid(nX, y)) continue;
            while (y <= fFeet + GROUND_DOWN && !m.isSolid(nX, y)) y++;
            if (y > fFeet + GROUND_DOWN) continue;
            fSum += y - fFeet;
            n++;
        }
        return n == 0 ? Double.NaN : fSum / n;
    }

    /**
     * Terreno attorno a chi si rialza, fino a un'altezza di figura per lato, in unita' dello scheletro. Dai piedi si segue la
     * superficie una colonna alla volta, quindi in una grotta si trova il pavimento e non il soffitto. Il profilo non ha
     * gradini: sale e scende al massimo di RISE_SLOPE, cosi' un ginocchio che passa sul bordo di un cratere non fa scattare il
     * corpo. Davanti a un muro, o sul vuoto, resta alla quota dell'ultimo punto buono.
     */
    public static Puppet.Ground riseGround(TerrainMask m, double x, double fFeet, double fHeight, int nFacing) {
        int n = (int) Math.ceil(fHeight);
        double[] y = new double[2 * n + 1];
        double fStart = groundOffset(m, x, fFeet);
        y[n] = Double.isNaN(fStart) ? 0 : fStart;
        for (int nSide : new int[] {-1, 1}) {
            for (int i = 1; i <= n; i++) {
                double fLast = y[n + nSide * (i - 1)], f = surface(m, (int) Math.floor(x) + nSide * i, fFeet + fLast, fHeight) - fFeet;
                y[n + nSide * i] = Double.isNaN(f) ? fLast : Math.max(fLast - RISE_SLOPE, Math.min(fLast + RISE_SLOPE, f));
            }
        }
        double k = fHeight / PuppetParts.FIGURE_HEIGHT;
        return u -> {
            double p = Math.max(0, Math.min(2 * n, n + u * k * nFacing));
            int i = Math.min(2 * n - 1, (int) p);
            return (y[i] + (y[i + 1] - y[i]) * (p - i)) / k;
        };
    }

    /** Superficie piu' vicina a fFrom nella colonna nX, salendo se li' e' pieno e scendendo se e' vuoto; NaN oltre fReach o davanti a un muro. */
    private static double surface(TerrainMask m, int nX, double fFrom, double fReach) {
        int nFrom = (int) Math.floor(fFrom), y = nFrom;
        if (m.isSolid(nX, y)) {
            while (m.isSolid(nX, y - 1)) if (nFrom - --y > RISE_WALL) return Double.NaN;
            return y;
        }
        while (!m.isSolid(nX, y)) if (++y - nFrom > fReach) return Double.NaN;
        return y;
    }

    private void drawAim(Item i) {
        double fDistance = this.mSettings.height() * AIM_DISTANCE;
        double x = i.position().getX() + Math.cos(i.c().fAim) * fDistance;
        double y = i.position().getY() - CharacterControllerSystem.aimHeight(this.mSettings) + Math.sin(i.c().fAim) * fDistance;
        this.mRenderer.setFillColor(AIM_OUTLINE);
        this.mRenderer.fillCircle(x, y, AIM_RADIUS + 1);
        this.mRenderer.setFillColor(AIM_COLOR);
        this.mRenderer.fillCircle(x, y, AIM_RADIUS);
    }
}
