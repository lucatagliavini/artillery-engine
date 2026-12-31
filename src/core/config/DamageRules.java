package core.config;

import core.log.Log;
import core.log.LogCategory;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Stream;

/**
 * Danni delle armi (design M5, sez. 5): valori generali in config/damage.properties, che ogni arma.properties puo' sostituire.
 * Si rileggono a gioco aperto: un valore non valido lascia quello di prima.
 * @param general moltiplicatori per le armi che non ne hanno di propri
 * @param headSize parte alta della figura che conta come testa (0-0.5)
 * @param legsSize parte bassa della figura che conta come gambe (0-0.5)
 * @param weapons valori gia' completi, per id dell'arma
 */
public record DamageRules(WeaponDamage general, double headSize, double legsSize, Map<String, WeaponDamage> weapons) {

    public enum Zone {HEAD, BODY, LEGS}

    /**
     * Danno di un'arma.
     * @param base danno di un colpo al corpo, o al centro dell'esplosione
     * @param head moltiplicatore per la testa, con body e legs
     * @param radius raggio del danno (px); NaN = quello dell'esplosione
     */
    public record WeaponDamage(double base, double head, double body, double legs, double radius) {

        public double factor(Zone z) {
            return switch (z) {
                case HEAD -> this.head;
                case BODY -> this.body;
                case LEGS -> this.legs;
            };
        }
    }

    public static final String FILE = "damage.properties";
    private static final String WEAPON_FILE = "arma.properties";
    private static final DamageRules DEFAULTS = new DamageRules(new WeaponDamage(25, 1.5, 1.0, 0.75, Double.NaN), 0.25, 0.44, Map.of());


    public DamageRules {
        weapons = Map.copyOf(weapons);
    }

    /** @param mOld valori in uso, tenuti dove il file sbaglia; null al primo caricamento */
    public static DamageRules load(Path mConfigDir, Path mWeaponsDir, DamageRules mOld) {
        DamageRules o = mOld == null ? DEFAULTS : mOld;
        ConfigLoader c = ConfigLoader.load(mConfigDir.resolve(FILE));
        WeaponDamage g = new WeaponDamage(DEFAULTS.general.base(), factor(c, "zone.head", o.general.head()), factor(c, "zone.body", o.general.body()),
                factor(c, "zone.legs", o.general.legs()), Double.NaN);
        double fHead = c.getDouble("zone.head.size", o.headSize, 0.0, 0.5), fLegs = c.getDouble("zone.legs.size", o.legsSize, 0.0, 0.5);
        logValues("damage", c);
        Map<String, WeaponDamage> mWeapons = new HashMap<>();
        for (Path mFile : weaponFiles(mWeaponsDir)) {
            String mId = mFile.getParent().getFileName().toString();
            mWeapons.put(mId, weapon(mId, ConfigLoader.load(mFile), g, o.weapons.getOrDefault(mId, g)));
        }
        return new DamageRules(g, fHead, fLegs, mWeapons);
    }

    private static WeaponDamage weapon(String mId, ConfigLoader c, WeaponDamage g, WeaponDamage mOld) {
        WeaponDamage d = new WeaponDamage(c.getDouble("damage", mOld.base(), 0.0, 1000.0),
                c.has("damage.head") ? factor(c, "damage.head", mOld.head()) : g.head(),
                c.has("damage.body") ? factor(c, "damage.body", mOld.body()) : g.body(),
                c.has("damage.legs") ? factor(c, "damage.legs", mOld.legs()) : g.legs(),
                c.has("damage.radius") ? c.getDouble("damage.radius", mOld.radius(), 1.0, 1000.0) : g.radius());
        logValues("weapon " + mId, c);
        return d;
    }

    private static double factor(ConfigLoader c, String mKey, double fDefault) {
        return c.getDouble(mKey, fDefault, 0.0, 10.0);
    }

    private static void logValues(String mPrefix, ConfigLoader c) {
        c.effectiveValues().forEach((mKey, mValue) -> Log.info(LogCategory.CONFIG, mPrefix + " " + mKey + " = " + mValue));
    }

    private static List<Path> weaponFiles(Path mRoot) {
        if (!Files.isDirectory(mRoot)) return List.of();
        try (Stream<Path> l = Files.list(mRoot)) {
            return l.map(d -> d.resolve(WEAPON_FILE)).filter(Files::isRegularFile).sorted().toList();
        } catch (IOException e) {
            Log.error(LogCategory.CONFIG, "Lettura fallita di '" + mRoot + "': " + e);
            return List.of();
        }
    }

    /** Danni di un'arma; per una sconosciuta i valori generali. */
    public WeaponDamage of(String mWeaponId) {
        return this.weapons.getOrDefault(mWeaponId, this.general);
    }

    /** Zona di un punto colpito. @param fHeight da 0 (piedi) a 1 (cima della testa); NaN = nessuna, vale il corpo */
    public Zone zoneAt(double fHeight) {
        if (fHeight >= 1 - this.headSize) return Zone.HEAD;
        return fHeight < this.legsSize ? Zone.LEGS : Zone.BODY;
    }
}
