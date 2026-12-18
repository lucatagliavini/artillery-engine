package game.weapon;

import core.config.ConfigLoader;

/** Parametri specifici del tipo di arma, letti e controllati all'avvio insieme al resto di arma.properties. */
public sealed interface WeaponParams {

    /**
     * Colpo diretto (hitscan).
     * @param shots colpi per turno
     * @param shotWindow tempo per i colpi successivi al primo (s)
     * @param range portata del colpo (px)
     */
    record Direct(int shots, double shotWindow, double range) implements WeaponParams {}

    /**
     * Arma lanciata con carica.
     * @param speedMax velocita' a carica piena (px/s)
     * @param chargeTime tempo per caricare del tutto (s)
     * @param wind risente del vento
     */
    record Thrown(double speedMax, double chargeTime, boolean wind) implements WeaponParams {}

    /**
     * Incursione dal cielo.
     * @param bombs bombe sganciate
     * @param bombSpacing distanza tra le bombe (px)
     * @param plane id del velivolo in weapons/velivoli/
     */
    record AirStrike(int bombs, double bombSpacing, String plane) implements WeaponParams {}

    static WeaponParams from(WeaponDef.Kind mKind, ConfigLoader c) {
        return switch (mKind) {
            case DIRECT -> new Direct(c.getInt("shots", 1, 1, 10), c.getDouble("shotWindow", 5.0, 0.5, 30.0),
                    c.getDouble("range", 2000.0, 50.0, 10000.0));
            case THROWN -> new Thrown(c.getDouble("speed.max", 900.0, 50.0, 5000.0), c.getDouble("charge.time", 1.2, 0.1, 10.0),
                    c.getBoolean("wind", true));
            case AIR_STRIKE -> new AirStrike(c.getInt("bombs", 5, 1, 50), c.getDouble("bombSpacing", 40.0, 0.0, 500.0),
                    c.getString("plane", "aereo").trim());
        };
    }
}
