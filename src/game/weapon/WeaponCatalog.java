package game.weapon;

import core.config.ConfigLoader;
import core.config.WeaponRules;
import core.log.Log;
import core.log.LogCategory;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Stream;

/**********************************************************************************************
 * Tutte le armi trovate in resources/weapons/: una cartella per arma con arma.properties (e le immagini).
 * Le cartelle esplosioni/ e velivoli/ contengono grafica condivisa, non armi. Un'arma con errori gravi (file
 * mancante, categoria o tipo sconosciuti) viene saltata con un ERROR: il gioco parte comunque.
 */
public final class WeaponCatalog {

    public static final String PROPERTIES = "arma.properties";
    public static final String IMAGE = "arma.png";
    /** Cartelle di grafica condivisa. */
    private static final Set<String> SHARED = Set.of("esplosioni", "velivoli");

    private final List<WeaponDef> mWeapons;


    private WeaponCatalog(List<WeaponDef> mWeapons) {
        this.mWeapons = List.copyOf(mWeapons);
    }

    public static WeaponCatalog load(Path mRoot) {
        List<WeaponDef> mFound = new ArrayList<>();
        if (!Files.isDirectory(mRoot)) {
            Log.error(LogCategory.WEAPON, "Cartella delle armi assente: '" + mRoot + "'");
            return new WeaponCatalog(mFound);
        }
        try (Stream<Path> mDirs = Files.list(mRoot)) {
            for (Path mDir : mDirs.filter(Files::isDirectory).sorted().toList()) {
                if (SHARED.contains(mDir.getFileName().toString())) continue;
                read(mDir).ifPresent(mFound::add);
            }
        } catch (IOException e) {
            Log.error(LogCategory.WEAPON, "Lettura fallita di '" + mRoot + "': " + e);
        }
        return new WeaponCatalog(mFound);
    }

    private static Optional<WeaponDef> read(Path mDir) {
        String mId = mDir.getFileName().toString();
        Path mFile = mDir.resolve(PROPERTIES);
        if (!Files.isRegularFile(mFile)) {
            Log.error(LogCategory.WEAPON, "Arma '" + mId + "' saltata: manca " + PROPERTIES);
            return Optional.empty();
        }
        ConfigLoader c = ConfigLoader.load(mFile);
        Optional<WeaponCategory> mCategory = parse(WeaponCategory.class, c.getString("category", ""));
        Optional<WeaponDef.Kind> mKind = Stream.of(WeaponDef.Kind.values()).filter(k -> k.key().equals(c.getString("behavior", "").trim())).findFirst();
        if (mCategory.isEmpty() || mKind.isEmpty()) {
            Log.error(LogCategory.WEAPON, "Arma '" + mId + "' saltata: categoria '" + c.getString("category", "") + "' o tipo '"
                    + c.getString("behavior", "") + "' sconosciuti");
            return Optional.empty();
        }
        if (!Files.isRegularFile(mDir.resolve(IMAGE))) {
            Log.warn(LogCategory.WEAPON, "Arma '" + mId + "' senza " + IMAGE + ": disegno provvisorio");
        }
        double[] mGrip = point(c, "grip", mId), mMuzzle = point(c, "muzzle", mId);
        // Solo il colpo diretto puo' non bucare: un proiettile senza raggio sparirebbe senza esplodere.
        double fMinRadius = mKind.get() == WeaponDef.Kind.DIRECT ? 0.0 : 1.0;
        WeaponDef w = new WeaponDef(mId, c.getString("name", mId), mCategory.get(), mKind.get(),
                c.getInt("ammo", -1, -1, 999), c.getDouble("size", 24.0, 4.0, 400.0), mGrip[0], mGrip[1], mMuzzle[0], mMuzzle[1],
                c.getId("explosion", "standard", true), c.getDouble("radius", 30.0, fMinRadius, 500.0), c.getDouble("push", 2000.0, 0.0, 20000.0),
                c.getBoolean("watched", false), c.getBoolean("captain.only", false), WeaponParams.from(mKind.get(), c, mDir.getParent()), mDir);
        c.effectiveValues().forEach((mKey, mValue) -> Log.info(LogCategory.CONFIG, "weapon " + mId + " " + mKey + " = " + mValue));
        Log.info(LogCategory.WEAPON, String.format(Locale.ROOT, "Arma '%s' (%s, %s, munizioni %s)", w.name(), w.category().label(),
                w.kind().key(), w.infinite() ? "infinite" : String.valueOf(w.ammo())));
        return Optional.of(w);
    }

    private static <E extends Enum<E>> Optional<E> parse(Class<E> mType, String mValue) {
        try {
            return Optional.of(Enum.valueOf(mType, mValue.trim().toUpperCase(Locale.ROOT)));
        } catch (IllegalArgumentException e) {
            return Optional.empty();
        }
    }

    /** Punto "x,y" in pixel dell'immagine; non valido → 0,0 con ERROR. */
    private static double[] point(ConfigLoader c, String mKey, String mId) {
        String mValue = c.getString(mKey, "0,0");
        String[] mParts = mValue.split(",");
        try {
            if (mParts.length == 2) return new double[] {Double.parseDouble(mParts[0].trim()), Double.parseDouble(mParts[1].trim())};
        } catch (NumberFormatException e) {
            // sotto
        }
        Log.error(LogCategory.WEAPON, "Arma '" + mId + "': " + mKey + "='" + mValue + "' non e' un punto x,y, uso 0,0");
        return new double[] {0, 0};
    }

    public Optional<WeaponDef> get(String mId) {
        return this.mWeapons.stream().filter(w -> w.id().equals(mId)).findFirst();
    }

    /** Tutte le armi caricate, in ordine di id. */
    public List<WeaponDef> all() {
        return Collections.unmodifiableList(this.mWeapons);
    }

    /** Arma personale del capitano; vuota se l'id e' vuoto, non esiste (ERROR) o non e' da capitano (ERROR). */
    public Optional<WeaponDef> captainWeapon(String mId) {
        if (mId.isEmpty()) return Optional.empty();
        Optional<WeaponDef> w = this.get(mId);
        if (w.isEmpty() || !w.get().captainOnly()) {
            Log.error(LogCategory.WEAPON, "captain.weapon: '" + mId + "' " + (w.isEmpty() ? "non esiste" : "non e' un'arma da capitano"));
            return Optional.empty();
        }
        return w;
    }

    /** Armi di default in ordine di categoria; un default che non esiste, di un'altra categoria o da capitano viene saltato con ERROR. */
    public List<WeaponDef> defaults(WeaponRules r) {
        List<WeaponDef> mOut = new ArrayList<>();
        String[] mIds = {r.defaultArma(), r.defaultEsplosivo(), r.defaultIncursione()};
        for (WeaponCategory mCategory : WeaponCategory.values()) {
            String mKey = "weapons.default." + mCategory.name().toLowerCase(Locale.ROOT), mId = mIds[mCategory.ordinal()];
            Optional<WeaponDef> w = this.get(mId);
            if (w.isEmpty()) {
                Log.error(LogCategory.WEAPON, mKey + ": nessuna arma '" + mId + "', la categoria resta vuota");
            } else if (w.get().category() != mCategory || w.get().captainOnly()) {
                Log.error(LogCategory.WEAPON, mKey + ": '" + mId + "' non e' un'arma di squadra della categoria "
                        + mCategory.label() + ", la categoria resta vuota");
            } else {
                mOut.add(w.get());
            }
        }
        return mOut;
    }
}
