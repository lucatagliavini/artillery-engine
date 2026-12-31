package core;

import animation.AnimationLibrary;
import core.config.ConfigLoader;
import core.config.CameraSettings;
import core.config.CharacterSettings;
import core.config.CharacterSheet;
import core.config.DamageRules;
import core.config.ExplosionSettings;
import core.config.GameSettings;
import core.config.MapSettings;
import core.config.PhysicsSettings;
import core.config.TeamSettings;
import core.config.WaterSettings;
import core.config.WeaponRules;
import core.log.Log;
import core.log.LogCategory;
import core.log.LogLevel;
import effects.climate.ClimateDef;
import game.character.RiseRules;
import game.match.MatchRules;
import game.weapon.WeaponCatalog;

import java.nio.file.Path;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;

/**********************************************************************************************
 * Unico punto d'accesso alla configurazione globale.
 * load() legge game.properties (con default e validazione), configura il Log e
 * memorizza le impostazioni; get() le restituisce.
 */
public final class Settings {

    public static final Path DEFAULT_CONFIG_DIR = Path.of("resources", "config");
    public static final String GAME_CONFIG_FILE = "game.properties";
    public static final String MAP_CONFIG_FILE = "map.properties";
    public static final String KITS_CONFIG_FILE = "kits.properties";
    /** Cartella delle armi: una sottocartella per arma. */
    public static final Path WEAPONS_DIR = Path.of("resources", "weapons");
    /** Cartella dei climi: una sottocartella per clima. */
    public static final Path CLIMATES_DIR = Path.of("resources", "climates");
    /** Cartella delle animazioni dei personaggi: un file ciascuna. */
    public static final Path ANIMATIONS_DIR = Path.of("resources", "animations");
    private static final String CHARACTERS_DIR = "characters";
    /** Colori di default delle due squadre. */
    private static final int[] TEAM_COLORS = {0xFF3F73C4, 0xFF7F9C6C};

    private static GameSettings mCurrent = null;
    private static MapSettings mMap = null;
    private static CameraSettings mCamera = null;
    private static WaterSettings mWater = null;
    private static PhysicsSettings mPhysics = null;
    private static ExplosionSettings mExplosion = null;
    private static CharacterSettings mCharacter = null;
    private static List<TeamSettings> mTeams = null;
    private static ConfigLoader mKits = null;
    private static WeaponRules mWeaponRules = null;
    private static MatchRules mMatch = null;
    private static WeaponCatalog mWeapons = null;
    private static ClimateDef mClimate = null;
    private static AnimationLibrary mAnimations = null;
    private static DamageRules mDamage = null;
    /** Cartella della configurazione in uso, per rileggerla. */
    private static Path mConfigRoot = null;


    private Settings() {
    }

    /**
     * Carica la configurazione e configura il logger.
     * @param mConfigDir cartella che contiene game.properties
     * @param mLogDir cartella dei log (null = nessun file di log)
     */
    public static synchronized GameSettings load(Path mConfigDir, Path mLogDir) {
        ConfigLoader mConfig = ConfigLoader.load(mConfigDir.resolve(GAME_CONFIG_FILE));

        Map<LogCategory, LogLevel> mOverrides = new EnumMap<>(LogCategory.class);
        for (LogCategory mCategory : LogCategory.values()) {
            String mKey = "log.level." + mCategory.name();
            if (mConfig.has(mKey)) {
                mOverrides.put(mCategory, mConfig.getEnum(mKey, LogLevel.class, LogLevel.INFO));
            }
        }

        GameSettings mSettings = new GameSettings(
                mConfig.getString("window.title", "Artillery Engine [v1.0-alpha]"),
                mConfig.getInt("render.virtualWidth", 1280, 320, 7680),
                mConfig.getInt("render.virtualHeight", 720, 180, 4320),
                mConfig.getInt("window.width", 1280, 320, 7680),
                mConfig.getInt("window.height", 720, 180, 4320),
                mConfig.getBoolean("window.resizable", true),
                mConfig.getBoolean("window.fullscreen", false),
                mConfig.getInt("loop.ups", 120, 30, 1000),
                mConfig.getBoolean("debug", true),
                mConfig.getBoolean("debug.overlay", false),
                mConfig.getEnum("log.level", LogLevel.class, LogLevel.INFO),
                mOverrides,
                mConfig.getBoolean("log.file", true)
        );

        CameraSettings mCameraSettings = CameraSettings.from(mConfig);
        PhysicsSettings mPhysicsSettings = PhysicsSettings.from(mConfig);
        ExplosionSettings mExplosionSettings = ExplosionSettings.from(mConfig);
        ConfigLoader mMapConfig = ConfigLoader.load(mConfigDir.resolve(MAP_CONFIG_FILE));
        MapSettings mMapSettings = MapSettings.from(mMapConfig);
        WaterSettings mWaterSettings = WaterSettings.from(mMapConfig);
        CharacterSettings mCharacterSettings = CharacterSettings.from(mConfig);
        WeaponRules mWeaponRulesSettings = WeaponRules.from(mConfig);
        MatchRules mMatchRules = MatchRules.from(mConfig);

        Log.configure(mSettings.logLevel(), mSettings.logLevelOverrides(), mSettings.logToFile() ? mLogDir : null);
        logValues("config", mConfig);
        logValues("map", mMapConfig);

        // Dopo Log.configure: WARN ed ERROR delle schede finiscono anche nel file di log.
        List<TeamSettings> mTeamSettings = new ArrayList<>();
        for (int i = 0; i < TEAM_COLORS.length; i++) mTeamSettings.add(loadTeam(mConfigDir, "team" + (i + 1), TEAM_COLORS[i]));

        mMap = mMapSettings;
        mCamera = mCameraSettings;
        mWater = mWaterSettings;
        mPhysics = mPhysicsSettings;
        mExplosion = mExplosionSettings;
        mCharacter = mCharacterSettings;
        mWeaponRules = mWeaponRulesSettings;
        mMatch = mMatchRules;
        mTeams = List.copyOf(mTeamSettings);
        mKits = ConfigLoader.load(mConfigDir.resolve(KITS_CONFIG_FILE));
        mWeapons = WeaponCatalog.load(WEAPONS_DIR);
        mClimate = ClimateDef.load(CLIMATES_DIR, mMapSettings.climate());
        mAnimations = AnimationLibrary.load(ANIMATIONS_DIR);
        mDamage = DamageRules.load(mConfigDir, WEAPONS_DIR, null);
        mConfigRoot = mConfigDir;
        RiseRules.check(mTeams, mAnimations);

        mCurrent = mSettings;
        return mSettings;
    }

    private static TeamSettings loadTeam(Path mConfigDir, String mKey, int iColor) {
        ConfigLoader mTeamConfig = ConfigLoader.load(mConfigDir.resolve(mKey + ".properties"));
        TeamSettings mTeam = TeamSettings.from(mKey, iColor, mTeamConfig, mId -> {
            ConfigLoader mSheetConfig = ConfigLoader.load(mConfigDir.resolve(CHARACTERS_DIR).resolve(mId + ".properties"));
            CharacterSheet mSheet = CharacterSheet.from(mId, mSheetConfig);
            logValues("character " + mId, mSheetConfig);
            return mSheet;
        });
        logValues(mKey, mTeamConfig);
        return mTeam;
    }

    private static void logValues(String mPrefix, ConfigLoader mLoader) {
        mLoader.effectiveValues().forEach((mKey, mValue) -> Log.info(LogCategory.CONFIG, mPrefix + " " + mKey + " = " + mValue));
    }

    /** Impostazioni correnti; IllegalStateException se load() non e' stato chiamato. */
    public static synchronized GameSettings get() {
        if (mCurrent == null) {
            throw new IllegalStateException("Settings.get() chiamato prima di Settings.load()");
        }
        return mCurrent;
    }

    /** Impostazioni di mappa e terreno (map.properties). */
    public static synchronized MapSettings map() {
        get();
        return mMap;
    }

    /** Impostazioni della camera (game.properties). */
    public static synchronized CameraSettings camera() {
        get();
        return mCamera;
    }

    /** Impostazioni dell'acqua e delle particelle (map.properties). */
    public static synchronized WaterSettings water() {
        get();
        return mWater;
    }

    /** Impostazioni della fisica dei corpi (game.properties). */
    public static synchronized PhysicsSettings physics() {
        get();
        return mPhysics;
    }

    /** Impostazioni delle esplosioni (game.properties). */
    public static synchronized ExplosionSettings explosion() {
        get();
        return mExplosion;
    }

    /** Valori base dei personaggi (game.properties). */
    public static synchronized CharacterSettings character() {
        get();
        return mCharacter;
    }

    /** Le due squadre, con le schede dei componenti. */
    public static synchronized List<TeamSettings> teams() {
        get();
        return mTeams;
    }

    /** Pezzi dei vestiti che mostrano pelle nuda (kits.properties). */
    public static synchronized ConfigLoader kits() {
        get();
        return mKits;
    }

    /** Regole della partita (game.properties). */
    public static synchronized MatchRules match() {
        get();
        return mMatch;
    }

    /** Regole delle armi e trucchi (game.properties). */
    public static synchronized WeaponRules weaponRules() {
        get();
        return mWeaponRules;
    }

    /** Armi trovate in resources/weapons/. */
    public static synchronized WeaponCatalog weapons() {
        get();
        return mWeapons;
    }

    /** Clima della mappa; ClimateDef.NONE se spento. */
    public static synchronized ClimateDef climate() {
        get();
        return mClimate;
    }

    /** Azzera lo stato (solo per i test). */
    public static synchronized void resetForTests() {
        mCurrent = null;
        mMap = null;
        mCamera = null;
        mWater = null;
        mPhysics = null;
        mExplosion = null;
        mCharacter = null;
        mTeams = null;
        mKits = null;
        mWeaponRules = null;
        mWeapons = null;
        mClimate = null;
        mAnimations = null;
        mDamage = null;
        mConfigRoot = null;
    }

    /** Danni delle armi (damage.properties e arma.properties). */
    public static synchronized DamageRules damage() {
        get();
        return mDamage;
    }

    /** Rilegge i danni; i valori non validi restano quelli di prima. */
    public static synchronized void reloadDamage() {
        mDamage = DamageRules.load(mConfigRoot, WEAPONS_DIR, damage());
        Log.info(LogCategory.CONFIG, "Danni riletti");
    }

    /** Animazioni dei personaggi (resources/animations). */
    public static synchronized AnimationLibrary animations() {
        get();
        return mAnimations;
    }

    /** Rilegge i file delle animazioni; quelle sbagliate restano com'erano. */
    public static synchronized void reloadAnimations() {
        animations().reload();
        RiseRules.check(mTeams, mAnimations);
    }
}
