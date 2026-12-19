package ecs.components;

import ecs.Component;
import ecs.Entity;
import game.weapon.WeaponDef;

/** Proiettile in volo: esplode al primo impatto con i valori della sua arma. */
public class ProjectileComponent implements Component {

    public final WeaponDef mWeapon;
    /** Chi lo ha lanciato. */
    public final Entity mOwner;
    /** Si e' staccato da chi lo ha lanciato: da qui in poi puo' colpire anche lui. */
    public boolean bLeftOwner = false;
    /** Posizione alla fine dello step precedente. */
    public double fLastX, fLastY;

    public ProjectileComponent(WeaponDef mWeapon, Entity mOwner, double x, double y) {
        this.mWeapon = mWeapon;
        this.mOwner = mOwner;
        this.fLastX = x;
        this.fLastY = y;
    }
}
