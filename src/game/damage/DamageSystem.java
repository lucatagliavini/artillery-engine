package game.damage;

import core.config.DamageRules;
import core.config.DamageRules.WeaponDamage;
import core.config.DamageRules.Zone;
import core.log.Log;
import core.log.LogCategory;
import ecs.Entity;
import ecs.GameSystem;
import ecs.Stage;
import ecs.World;
import ecs.components.CharacterComponent;
import ecs.components.HealthComponent;
import ecs.components.TransformComponent;
import ecs.components.WaterBodyComponent;
import ecs.systems.ExplosionSystem;
import ecs.systems.ExplosionSystem.Explosion;
import ecs.systems.PhysicsEvents;
import ecs.systems.PhysicsEvents.Struck;
import game.Bodies;
import game.weapon.FigureHit;
import math.Vector2D;

import java.util.List;
import java.util.Locale;
import java.util.function.Supplier;

/**********************************************************************************************
 * Toglie vita ai personaggi (design M5, sez. 5.2): chi e' centrato prende il danno dell'arma per la zona colpita, chi e' vicino a
 * un'esplosione un danno che cala con la distanza da tutta la figura. Chi finisce sott'acqua muore subito.
 * Legge la fisica senza cambiarla. Va registrato dopo ExplosionSystem e prima di CharacterStateSystem: le figure sono ancora com'erano al momento del colpo.
 */
public final class DamageSystem implements GameSystem {

    private final PhysicsEvents mEvents;
    private final ExplosionSystem mExplosions;
    private final Supplier<DamageRules> mRules;
    private final double fFigureHeight;
    /** Vita tolta agli avversari da ogni squadra. */
    private final int[] nDealt;


    /**
     * @param mRules valori in vigore, chiesti a ogni step: si possono rileggere a gioco aperto
     * @param fFigureHeight altezza di un personaggio in piedi (px)
     */
    public DamageSystem(PhysicsEvents mEvents, ExplosionSystem mExplosions, Supplier<DamageRules> mRules, double fFigureHeight, int nTeams) {
        this.mEvents = mEvents;
        this.mExplosions = mExplosions;
        this.mRules = mRules;
        this.fFigureHeight = fFigureHeight;
        this.nDealt = new int[nTeams];
    }

    /** Vita tolta finora da una squadra alle altre. */
    public int dealt(int nTeam) {
        return this.nDealt[nTeam];
    }

    @Override
    public Stage getStage() {
        return Stage.POST_UPDATE;
    }

    @Override
    public void update(World w, double fDeltaTime) {
        DamageRules r = this.mRules.get();
        // Copia: ferire aggiunge eventi alla lista.
        for (PhysicsEvents.Event e : List.copyOf(this.mEvents.all())) {
            if (e instanceof Struck s && s.blow() != null) this.hitTarget(w, r, s.blow());
        }
        for (Explosion x : this.mExplosions.executed()) {
            if (x.blow() != null) this.explode(w, r, x, x.blow());
        }
        w.view(CharacterComponent.class, HealthComponent.class).forEach((e, c, h) -> {
            if (c.bDead || !drowned(w, e)) return;
            h.nHp = 0;
            die(c, "annega");
        });
    }

    /** Sott'acqua e sotto il livello a riposo: chi e' solo bagnato da un'onda non conta (vedi WaterSystem). */
    static boolean drowned(World w, Entity e) {
        WaterBodyComponent b = w.getComponent(e, WaterBodyComponent.class);
        return b != null && b.fTimeUnderwater > 0;
    }

    private static void die(CharacterComponent c, String mHow) {
        c.bDead = true;
        Log.info(LogCategory.CHAR, c.mSheet.name() + " " + mHow);
    }

    private void explode(World w, DamageRules r, Explosion x, Blow b) {
        this.hitTarget(w, r, b);
        WeaponDamage d = r.of(b.weapon());
        double fRadius = Double.isNaN(d.radius()) ? x.radius() : d.radius();
        w.each(CharacterComponent.class, (e, c) -> {
            if (e.equals(b.target())) return;
            double fShare = 1 - FigureHit.gap(w, e, x.x(), x.y(), this.fFigureHeight) / fRadius;
            if (fShare > 0) this.hurt(w, e, d.base() * b.scale() * fShare, null, b.team());
        });
    }

    private void hitTarget(World w, DamageRules r, Blow b) {
        if (b.target() == null || !w.isAlive(b.target())) return;
        Zone z = r.zoneAt(b.height());
        WeaponDamage d = r.of(b.weapon());
        this.hurt(w, b.target(), d.base() * b.scale() * d.factor(z), z, b.team());
    }

    /**
     * Toglie vita a un personaggio.
     * @param z zona colpita; null = nessuna
     * @param nTeam squadra che ha sparato; -1 = nessuna
     */
    public void hurt(World w, Entity e, double fDamage, Zone z, int nTeam) {
        HealthComponent h = w.getComponent(e, HealthComponent.class);
        if (h == null || fDamage <= 0) return;
        int nTaken = Math.min(h.nHp, (int) Math.max(1, Math.round(fDamage)));
        if (nTaken == 0) return;
        h.nHp -= nTaken;
        CharacterComponent c = w.getComponent(e, CharacterComponent.class);
        if (nTeam >= 0 && nTeam != c.nTeam) this.nDealt[nTeam] += nTaken;
        Vector2D v = w.getComponent(e, TransformComponent.class).vPosition;
        this.mEvents.hurt(e, v.getX(), v.getY() + Bodies.CHARACTER_RADIUS - this.fFigureHeight, nTaken, z, nTeam);
        Log.info(LogCategory.CHAR, String.format(Locale.ROOT, "%s perde %d (%s), resta a %d", c.mSheet.name(), nTaken,
                z == null ? "vicinanza" : z.name(), h.nHp));
        if (h.nHp == 0) die(c, "muore");
    }
}
