package ecs.components;

import ecs.Component;
import ecs.Entity;
import game.weapon.WeaponDef;

/** Aereo di un'incursione: attraversa la mappa in linea retta e sgancia una bomba su ogni punto. */
public class AircraftComponent implements Component {

    public final WeaponDef mWeapon;
    /** Chi ha chiamato l'incursione. */
    public final Entity mOwner;
    /** Velocita' orizzontale (px/s), negativa verso sinistra. */
    public final double fSpeed;
    /** Mezza lunghezza (px): entra ed esce tutto intero. */
    public final double fHalf;
    /** x di sgancio, in ordine di volo. */
    public final double[] drops;
    /** Prossima bomba da sganciare. */
    public int nNext = 0;

    public AircraftComponent(WeaponDef mWeapon, Entity mOwner, double fSpeed, double fHalf, double[] drops) {
        this.mWeapon = mWeapon;
        this.mOwner = mOwner;
        this.fSpeed = fSpeed;
        this.fHalf = fHalf;
        this.drops = drops;
    }
}
