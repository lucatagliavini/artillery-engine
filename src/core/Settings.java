package core;

import core.config.ConfigLoader;
import core.config.CameraSettings;
import core.config.ExplosionSettings;
import core.config.GameSettings;
import core.config.MapSettings;
import core.config.PhysicsSettings;
import core.config.WaterSettings;
import core.log.Log;
import core.log.LogCategory;
import core.log.LogLevel;

import java.nio.file.Path;
import java.util.EnumMap;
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

    private static GameSettings mCurrent = null;
    private static MapSettings mMap = null;
    private static CameraSettings mCamera = null;
    private static WaterSettings mWater = null;
    private static PhysicsSettings mPhysics = null;
    private static ExplosionSettings mExplosion = null;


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

        Log.configure(mSettings.logLevel(), mSettings.logLevelOverrides(), mSettings.logToFile() ? mLogDir : null);
        mConfig.effectiveValues().forEach((mKey, mValue) ->
                Log.info(LogCategory.CONFIG, "config " + mKey + " = " + mValue));
        mMapConfig.effectiveValues().forEach((mKey, mValue) ->
                Log.info(LogCategory.CONFIG, "map " + mKey + " = " + mValue));

        mMap = mMapSettings;
        mCamera = mCameraSettings;
        mWater = mWaterSettings;
        mPhysics = mPhysicsSettings;
        mExplosion = mExplosionSettings;

        mCurrent = mSettings;
        return mSettings;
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

    /** Azzera lo stato (solo per i test). */
    public static synchronized void resetForTests() {
        mCurrent = null;
        mMap = null;
        mCamera = null;
        mWater = null;
        mPhysics = null;
        mExplosion = null;
    }
}
