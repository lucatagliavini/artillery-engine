package core.config;

import core.log.Log;
import core.log.LogCategory;

import java.io.IOException;
import java.io.Reader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Collections;
import java.util.Locale;
import java.util.Map;
import java.util.Properties;
import java.util.TreeMap;

/**************************************************************************
 * Lettore di file .properties con default e validazione.
 *
 * - Chiave mancante      -> WARN  e valore di default.
 * - Valore non valido    -> ERROR e valore di default.
 * Ogni valore effettivamente usato e' registrato in effectiveValues()
 * per poterlo loggare all'avvio.
 */
public final class ConfigLoader {

    private final Path mSource;
    private final Properties mProperties;
    private final Map<String, String> mEffective = new TreeMap<>();


    private ConfigLoader(Path mSource, Properties mProperties) {
        this.mSource = mSource;
        this.mProperties = mProperties;
    }

    /** Carica il file; se manca o non e' leggibile si procede con proprieta' vuote (tutti default). */
    public static ConfigLoader load(Path mFile) {
        Properties mProps = new Properties();
        if (!Files.isRegularFile(mFile)) {
            Log.warn(LogCategory.CONFIG, "File di configurazione assente: '" + mFile + "', uso tutti i default");
            return new ConfigLoader(mFile, mProps);
        }
        try (Reader mReader = Files.newBufferedReader(mFile, StandardCharsets.UTF_8)) {
            mProps.load(mReader);
            Log.info(LogCategory.CONFIG, "Configurazione caricata da '" + mFile + "'");
        } catch (IOException | IllegalArgumentException e) {
            Log.error(LogCategory.CONFIG, "Lettura fallita di '" + mFile + "': " + e + ", uso tutti i default");
            mProps.clear();
        }
        return new ConfigLoader(mFile, mProps);
    }

    /** True se la chiave e' presente nel file (anche con valore non valido). */
    public boolean has(String mKey) {
        return this.mProperties.containsKey(mKey);
    }

    public String getString(String mKey, String mDefault) {
        String mRaw = this.raw(mKey, mDefault);
        String mValue = (mRaw == null) ? mDefault : mRaw;
        return this.remember(mKey, mValue);
    }

    public int getInt(String mKey, int nDefault, int nMin, int nMax) {
        String mRaw = this.raw(mKey, nDefault);
        if (mRaw == null) return this.remember(mKey, nDefault);
        try {
            int nValue = Integer.parseInt(mRaw);
            if (nValue < nMin || nValue > nMax) return this.invalid(mKey, mRaw, nDefault);
            return this.remember(mKey, nValue);
        } catch (NumberFormatException e) {
            return this.invalid(mKey, mRaw, nDefault);
        }
    }

    public double getDouble(String mKey, double fDefault, double fMin, double fMax) {
        String mRaw = this.raw(mKey, fDefault);
        if (mRaw == null) return this.remember(mKey, fDefault);
        try {
            double fValue = Double.parseDouble(mRaw);
            if (Double.isNaN(fValue) || fValue < fMin || fValue > fMax) return this.invalid(mKey, mRaw, fDefault);
            return this.remember(mKey, fValue);
        } catch (NumberFormatException e) {
            return this.invalid(mKey, mRaw, fDefault);
        }
    }

    public boolean getBoolean(String mKey, boolean bDefault) {
        String mRaw = this.raw(mKey, bDefault);
        if (mRaw == null) return this.remember(mKey, bDefault);
        if (mRaw.equalsIgnoreCase("true")) return this.remember(mKey, true);
        if (mRaw.equalsIgnoreCase("false")) return this.remember(mKey, false);
        return this.invalid(mKey, mRaw, bDefault);
    }

    public <E extends Enum<E>> E getEnum(String mKey, Class<E> mType, E mDefault) {
        String mRaw = this.raw(mKey, mDefault);
        if (mRaw == null) return this.remember(mKey, mDefault);
        try {
            return this.remember(mKey, Enum.valueOf(mType, mRaw.toUpperCase(Locale.ROOT)));
        } catch (IllegalArgumentException e) {
            return this.invalid(mKey, mRaw, mDefault);
        }
    }

    /** Valori effettivamente usati (chiave -> valore), ordinati per chiave. */
    public Map<String, String> effectiveValues() {
        return Collections.unmodifiableMap(this.mEffective);
    }

    public Path getSource() {
        return this.mSource;
    }

    // ---------------------------------------------------------------

    /** Valore grezzo (trim) o null se assente; per le chiavi assenti logga WARN. */
    private String raw(String mKey, Object mDefault) {
        String mValue = this.mProperties.getProperty(mKey);
        if (mValue == null) {
            Log.warn(LogCategory.CONFIG, "Chiave mancante '" + mKey + "', uso default " + mDefault);
            return null;
        }
        return mValue.trim();
    }

    private <T> T invalid(String mKey, String mRaw, T mDefault) {
        Log.error(LogCategory.CONFIG, "Valore non valido '" + mKey + "'='" + mRaw + "', uso default " + mDefault);
        return this.remember(mKey, mDefault);
    }

    private <T> T remember(String mKey, T mValue) {
        this.mEffective.put(mKey, String.valueOf(mValue));
        return mValue;
    }
}
