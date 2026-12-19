package game.weapon;

/** Comportamento di un tipo di arma: cosa succede allo sparo. I valori vengono da arma.properties. */
public sealed interface WeaponBehavior permits DirectBehavior, ThrownBehavior {

    /** Vero se tenendo premuto si carica e il colpo parte al rilascio. */
    boolean charged();

    /** @param fCharge carica da 0 a 1 (1 per le armi senza carica) */
    void fire(ShotContext s, double fCharge);

    /** Comportamento dell'arma; null se il suo tipo non e' ancora giocabile. */
    static WeaponBehavior of(WeaponDef d) {
        return switch (d.params()) {
            case WeaponParams.Direct p -> new DirectBehavior(p);
            case WeaponParams.Thrown p -> new ThrownBehavior(p);
            case WeaponParams.AirStrike p -> null;
        };
    }
}
