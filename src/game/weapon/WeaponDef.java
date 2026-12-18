package game.weapon;

import core.config.ConfigLoader;

import java.nio.file.Path;

/**
 * Un'arma come descritta da resources/weapons/&lt;id&gt;/arma.properties.
 * @param id nome della cartella
 * @param name nome mostrato in gioco
 * @param kind comportamento (uno dei tipi scritti in Java)
 * @param ammo munizioni iniziali; -1 = infinite
 * @param size lunghezza disegnata dell'arma (px nel mondo)
 * @param gripX punto d'impugnatura in pixel di arma.png
 * @param muzzleX bocca dell'arma in pixel di arma.png: da qui partono fiammata e colpo
 * @param explosion id dell'esplosione in weapons/esplosioni/
 * @param radius raggio del cratere (px)
 * @param push spinta dell'esplosione (o del colpo diretto)
 * @param watched mentre e' in volo tutti lo guardano
 * @param captainOnly arma da capitano: non va nell'inventario della squadra
 * @param extra chiavi specifiche del tipo (es. shots, speed.max)
 * @param folder cartella dell'arma
 */
public record WeaponDef(String id, String name, WeaponCategory category, Kind kind, int ammo, double size,
                        double gripX, double gripY, double muzzleX, double muzzleY, String explosion, double radius, double push,
                        boolean watched, boolean captainOnly, ConfigLoader extra, Path folder) {

    /** Comportamenti disponibili, con il nome usato nella chiave behavior. */
    public enum Kind {
        DIRECT("diretto"),
        THROWN("lanciato"),
        AIR_STRIKE("dal_cielo");

        private final String mKey;

        Kind(String mKey) {
            this.mKey = mKey;
        }

        public String key() {
            return this.mKey;
        }
    }

    /** True se le munizioni sono infinite. */
    public boolean infinite() {
        return this.ammo < 0;
    }
}
