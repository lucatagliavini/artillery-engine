package game.weapon;

import core.config.CharacterSettings;
import core.config.CharacterSheet;
import core.config.WeaponRules;
import core.log.Log;
import core.log.LogCategory;
import ecs.Entity;
import ecs.GameSystem;
import ecs.Stage;
import ecs.World;
import ecs.components.AircraftComponent;
import ecs.components.CharacterComponent;
import ecs.components.CharacterComponent.State;
import ecs.components.ProjectileComponent;
import ecs.components.TransformComponent;
import ecs.systems.ExplosionSystem;
import ecs.systems.PhysicsEvents;
import game.character.CharacterControllerSystem;
import game.team.Squads;
import game.team.TurnFlow;
import game.team.TurnFlow.Phase;
import math.Vector2D;
import terrain.TerrainMask;
import terrain.TerrainQuery;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.function.DoubleSupplier;
import java.util.function.Supplier;
import java.util.function.ToDoubleFunction;

/**********************************************************************************************
 * Scelta, carica e sparo del personaggio di turno. L'arma si cambia solo prima di sparare; si spara solo da fermi a terra
 * e solo con una pressione nuova, mai con un tasto gia' tenuto. Va registrato dopo CharacterControllerSystem (usa la sua mira).
 */
public final class WeaponSystem implements GameSystem {

    /** Distanza della mano dalla spalla, lungo la mira, rispetto all'altezza della figura. */
    private static final double HAND_REACH = 0.25;
    /** Aria tra la bocca e un muro vicino (px): l'arma non spara da dentro la roccia. */
    private static final double MUZZLE_GAP = 5.0;
    /** Aria sotto un soffitto basso (px): un lancio orizzontale non lo tocca, nemmeno con l'oscillazione della mira. */
    private static final double ROOF_GAP = 10.0;

    private final Squads mSquads;
    private final List<TeamArsenal> mArsenals;
    private final TurnFlow mTurn;
    private WeaponRules mRules;
    private final CharacterSettings mCharacter;
    private final TerrainMask mMask;
    private final ExplosionSystem mExplosions;
    private final PhysicsEvents mEvents;
    private final Supplier<WeaponCommand> mCommand;
    private final DoubleSupplier mTargetX;
    private final DoubleSupplier mWind;
    private final ToDoubleFunction<WeaponDef> mBarrel;

    /** Arma usata in questo turno: resta quella fino al cambio. */
    private WeaponDef mUsed = null;
    private int nShots = 0;
    /** Chi sta caricando; null = nessuna carica in corso. */
    private Entity mCharging = null;
    private double fCharge = 0.0;
    /** Punto dell'incursione di questo turno; NaN = nessuno. */
    private double fStrikeX = Double.NaN;
    /** Chi ha sparato per ultimo e tempo dal suo sparo (s). */
    private Entity mShooter = null;
    private double fShotAge = Double.POSITIVE_INFINITY;


    /**
     * @param mArsenals inventario di ogni squadra, nell'ordine di Squads
     * @param mTargetX x del mondo sotto il mouse
     * @param mBarrel distanza tra la mano e la bocca di un'arma (px)
     */
    public WeaponSystem(Squads mSquads, List<TeamArsenal> mArsenals, TurnFlow mTurn, WeaponRules mRules, CharacterSettings mCharacter,
                        TerrainMask mMask, ExplosionSystem mExplosions, PhysicsEvents mEvents,
                        Supplier<WeaponCommand> mCommand, DoubleSupplier mTargetX, DoubleSupplier mWind,
                        ToDoubleFunction<WeaponDef> mBarrel) {
        this.mSquads = mSquads;
        this.mArsenals = mArsenals;
        this.mTurn = mTurn;
        this.mRules = mRules;
        this.mCharacter = mCharacter;
        this.mMask = mMask;
        this.mExplosions = mExplosions;
        this.mEvents = mEvents;
        this.mCommand = mCommand;
        this.mTargetX = mTargetX;
        this.mWind = mWind;
        this.mBarrel = mBarrel;
    }

    @Override
    public Stage getStage() {
        return Stage.UPDATE;
    }

    /** Arma in mano a chi e' di turno; null se non c'e' nessuno o non resta niente da sparare. */
    public WeaponDef selected() {
        if (this.mSquads.active() == null) return null;
        if (this.mUsed != null && this.mTurn.phase() != Phase.AIMING) return this.mUsed;
        return this.arsenal().selected(this.mSquads.activeIsCaptain(), this.mRules.infiniteAmmo());
    }

    /** Carica in corso, da 0 a 1. */
    public double charge() {
        return this.fCharge;
    }

    /** Tempo dallo sparo di chi e' di turno (s), infinito se non ha sparato: serve alla fiammata. */
    public double shotAge() {
        Entity e = this.mSquads.active();
        return e != null && e.equals(this.mShooter) ? this.fShotAge : Double.POSITIVE_INFINITY;
    }

    /** Colpi rimasti dell'arma in mano; -1 = infiniti. */
    public int ammo() {
        WeaponDef d = this.selected();
        if (d == null) return 0;
        return this.mRules.infiniteAmmo() ? -1 : this.arsenal().ammo(d);
    }

    /** Regole in vigore, trucchi compresi. */
    public WeaponRules rules() {
        return this.mRules;
    }

    public void toggleInfiniteAmmo() {
        this.mRules = this.mRules.withCheats(!this.mRules.infiniteAmmo(), this.mRules.infiniteTime());
        Log.info(LogCategory.WEAPON, "Trucco munizioni infinite: " + (this.mRules.infiniteAmmo() ? "acceso" : "spento"));
    }

    public void toggleInfiniteTime() {
        this.mRules = this.mRules.withCheats(this.mRules.infiniteAmmo(), !this.mRules.infiniteTime());
        Log.info(LogCategory.WEAPON, "Trucco tempo infinito: " + (this.mRules.infiniteTime() ? "acceso" : "spento"));
    }

    /** Trucco: alla squadra di turno tutte le armi del catalogo, con colpi infiniti. */
    public void giveAll(WeaponCatalog c) {
        if (this.mSquads.active() == null) return;
        this.arsenal().giveAll(c);
        Log.info(LogCategory.WEAPON, "Trucco: tutte le armi alla squadra di turno");
    }

    /** x dell'incursione chiamata in questo turno; NaN se nessuna. */
    public double strikeX() {
        return this.fStrikeX;
    }

    /** Vero mentre si sceglie il punto di un'incursione. */
    public boolean choosingStrike() {
        WeaponDef d = this.mTurn.phase() == Phase.AIMING ? this.selected() : null;
        return d != null && d.kind() == WeaponDef.Kind.AIR_STRIKE;
    }

    /** Vero da quando parte un'incursione fino alla prima bomba. */
    public static boolean strikeInbound(World w) {
        boolean[] b = {false};
        w.each(AircraftComponent.class, (e, a) -> b[0] |= a.nNext == 0);
        return b[0];
    }

    /** Posizione del colpo lanciato in volo, da seguire con la camera; null se non ce n'e'. Le bombe di un'incursione non contano. */
    public static Vector2D thrownShot(World w) {
        Vector2D[] v = {null};
        w.view(ProjectileComponent.class, TransformComponent.class).forEach((e, p, t) -> {
            if (p.mWeapon.kind() == WeaponDef.Kind.THROWN) v[0] = t.vPosition;
        });
        return v[0];
    }

    /** Posizioni delle bombe di un'incursione ancora in volo. */
    public static List<Vector2D> strikeBombs(World w) {
        List<Vector2D> l = new ArrayList<>();
        w.view(ProjectileComponent.class, TransformComponent.class).forEach((e, p, t) -> {
            if (p.mWeapon.kind() == WeaponDef.Kind.AIR_STRIKE) l.add(t.vPosition);
        });
        return l;
    }

    /** Proiettili e aerei ancora in volo: finche' ce ne sono il turno non passa. */
    public static long projectilesAlive(World w) {
        long[] n = {0};
        w.each(ProjectileComponent.class, (e, p) -> n[0]++);
        w.each(AircraftComponent.class, (e, a) -> n[0]++);
        return n[0];
    }

    @Override
    public void update(World w, double fDeltaTime) {
        WeaponCommand c = this.mCommand.get();
        Entity e = this.mSquads.active();
        this.fShotAge += fDeltaTime;
        if (this.mTurn.phase() == Phase.AIMING) {
            this.mUsed = null;
            this.nShots = 0;
            this.fStrikeX = Double.NaN;
        }
        // La carica e' di chi l'ha cominciata: si perde se il turno cambia.
        if (!Objects.equals(e, this.mCharging)) this.stopCharge();
        if (e == null || !this.mTurn.canAct()) {
            // Tempo scaduto mentre caricava.
            this.stopCharge();
            return;
        }
        if (this.mTurn.phase() == Phase.AIMING && this.mCharging == null) this.choose(c);
        WeaponDef d = this.selected();
        if (d == null) return;
        WeaponBehavior b = WeaponBehavior.of(d);
        CharacterComponent ch = w.getComponent(e, CharacterComponent.class);
        // Neanche mentre carica il salto: staccherebbe da terra dopo lo sparo.
        if (ch.state != State.GROUNDED || ch.bRising || ch.fWindup > 0) {
            this.stopCharge();
            return;
        }
        if (b.charged()) this.charge(w, e, ch, d, b, c, fDeltaTime);
        else if (d.params() instanceof WeaponParams.AirStrike p) this.strike(w, e, ch, d, b, p, c);
        else if (c.firePressed()) this.fire(w, e, ch, d, b, 1.0);
    }

    /** Incursione: parte al click del mouse sul punto, non con lo spazio. */
    private void strike(World w, Entity e, CharacterComponent ch, WeaponDef d, WeaponBehavior b, WeaponParams.AirStrike p, WeaponCommand c) {
        double x = this.mTargetX.getAsDouble();
        if (!c.clickPressed() || !Double.isFinite(x)) return;
        this.fStrikeX = AirStrikeBehavior.clampTarget(x, p.bombs(), p.bombSpacing(), this.mMask.width());
        this.fire(w, e, ch, d, b, 1.0);
    }

    /** Carica finche' si tiene premuto; al rilascio, o a carica piena, il colpo parte. */
    private void charge(World w, Entity e, CharacterComponent ch, WeaponDef d, WeaponBehavior b, WeaponCommand c, double fDt) {
        if (this.mCharging == null) {
            if (!c.firePressed()) return;
            this.mCharging = e;
        }
        if (c.fireHeld() && d.params() instanceof WeaponParams.Thrown p) this.fCharge = Math.min(1.0, this.fCharge + fDt / p.chargeTime());
        if (c.fireHeld() && this.fCharge < 1.0) return;
        double f = this.fCharge;
        this.stopCharge();
        this.fire(w, e, ch, d, b, f);
    }

    private void stopCharge() {
        this.mCharging = null;
        this.fCharge = 0.0;
    }

    private TeamArsenal arsenal() {
        return this.mArsenals.get(this.mSquads.activeTeam());
    }

    private void choose(WeaponCommand c) {
        boolean bCaptain = this.mSquads.activeIsCaptain(), bInfinite = this.mRules.infiniteAmmo();
        WeaponDef mOld = this.selected();
        if (c.category() != null) this.arsenal().selectCategory(c.category(), bCaptain, bInfinite);
        if (c.cycle() != 0) this.arsenal().cycle(c.cycle(), bCaptain, bInfinite);
        WeaponDef mNew = this.selected();
        if (mNew != null && !Objects.equals(mOld, mNew)) {
            Log.info(LogCategory.WEAPON, "Arma scelta: " + mNew.name() + " (" + mNew.category().label() + ")");
        }
    }

    private void fire(World w, Entity e, CharacterComponent ch, WeaponDef d, WeaponBehavior b, double fCharge) {
        TeamArsenal a = this.arsenal();
        if (!a.consume(d, this.mRules.infiniteAmmo())) return;
        Vector2D vMuzzle = this.muzzle(w, e, w.getComponent(e, TransformComponent.class).vPosition, ch.fAim, this.mBarrel.applyAsDouble(d));
        Log.info(LogCategory.WEAPON, String.format(Locale.ROOT, "Sparo: %s carica %.2f", d.name(), fCharge));
        b.fire(new ShotContext(w, this.mMask, this.mExplosions, this.mEvents, e, vMuzzle.getX(), vMuzzle.getY(), ch.fAim, d,
                this.mWind.getAsDouble(), this.mTargetX.getAsDouble(), this.mCharacter.height(),
                CharacterSheet.scaled(1.0, ch.mSheet.arm(), this.mCharacter.statStep())), fCharge);
        this.mUsed = d;
        this.nShots++;
        this.mShooter = e;
        this.fShotAge = 0.0;
        boolean bMore = d.params() instanceof WeaponParams.Direct p && this.nShots < p.shots()
                && (a.ammo(d) != 0 || this.mRules.infiniteAmmo());
        this.mTurn.onFired(bMore, d.params() instanceof WeaponParams.Direct p ? p.shotWindow() : 0);
    }

    /**
     * Bocca dell'arma: dalla spalla lungo la mira, piu' vicina se davanti c'e' un muro o un personaggio. Sotto un soffitto
     * basso la figura entra nella roccia: si parte dal punto libero piu' alto sopra il corpo.
     */
    private Vector2D muzzle(World w, Entity e, Vector2D vPos, double fAim, double fBarrel) {
        double fShoulder = CharacterControllerSystem.aimHeight(this.mCharacter);
        double fRoof = TerrainQuery.raycast(this.mMask, vPos.getX(), vPos.getY(), 0, -1, fShoulder + ROOF_GAP) - ROOF_GAP;
        double x = vPos.getX(), y = vPos.getY() - Math.max(0, Math.min(fShoulder, fRoof));
        double dx = Math.cos(fAim), dy = Math.sin(fAim), fReach = HAND_REACH * this.mCharacter.height() + Math.max(0, fBarrel);
        double fFree = TerrainQuery.raycast(this.mMask, x, y, dx, dy, fReach + MUZZLE_GAP) - MUZZLE_GAP;
        FigureHit.Target t = FigureHit.first(w, e, x, y, dx, dy, fReach, 0, this.mCharacter.height());
        double d = Math.max(0, Math.min(t == null ? fReach : t.distance(), fFree));
        return new Vector2D(x + dx * d, y + dy * d);
    }
}
