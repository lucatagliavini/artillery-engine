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
import java.util.OptionalInt;
import java.util.OptionalLong;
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
    /** Sincronizzata: i kit dei vestiti sono letti da piu' thread (PuppetCast). */
    private final Map<String, String> mEffective = Collections.synchronizedMap(new TreeMap<>());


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

    /** Nome di una cartella di risorse: lettere, cifre, '_' e '-'; altro = ERROR e default. Vuoto solo se bEmptyAllowed. */
    public String getId(String mKey, String mDefault, boolean bEmptyAllowed) {
        String mRaw = this.raw(mKey, mDefault);
        if (mRaw == null) return this.remember(mKey, mDefault);
        return mRaw.matches("[A-Za-z0-9_-]+") || bEmptyAllowed && mRaw.isEmpty() ? this.remember(mKey, mRaw) : this.invalid(mKey, mRaw, mDefault);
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

    /** Colore "#AARRGGBB" o "#RRGGBB" (alpha FF). Valore effettivo registrato come #AARRGGBB. */
    public int getColor(String mKey, int iDefaultArgb) {
        String mRaw = this.raw(mKey, formatColor(iDefaultArgb));
        int iValue = iDefaultArgb;
        if (mRaw != null) {
            Integer iParsed = parseColor(mRaw);
            if (iParsed == null) {
                Log.error(LogCategory.CONFIG, "Valore non valido '" + mKey + "'='" + mRaw + "', uso default " + formatColor(iDefaultArgb));
            } else {
                iValue = iParsed;
            }
        }
        this.mEffective.put(mKey, formatColor(iValue));
        return iValue;
    }

    /** Come getColor, ma un valore vuoto usa il default senza ERROR. */
    public int getColorOrAuto(String mKey, int iDefaultArgb) {
        if (!this.isBlank(mKey)) return this.getColor(mKey, iDefaultArgb);
        this.mEffective.put(mKey, formatColor(iDefaultArgb));
        return iDefaultArgb;
    }

    /** Come getDouble, ma un valore vuoto usa il default senza ERROR. */
    public double getDoubleOrAuto(String mKey, double fDefault, double fMin, double fMax) {
        return this.isBlank(mKey) ? this.remember(mKey, fDefault) : this.getDouble(mKey, fDefault, fMin, fMax);
    }

    /** Come getBoolean, ma un valore vuoto usa il default senza ERROR. */
    public boolean getBooleanOrAuto(String mKey, boolean bDefault) {
        return this.isBlank(mKey) ? this.remember(mKey, bDefault) : this.getBoolean(mKey, bDefault);
    }

    /** Colore opzionale: assente o vuoto = empty senza WARN; non valido = ERROR + empty. */
    public OptionalInt getOptionalColor(String mKey) {
        String mRaw = this.mProperties.getProperty(mKey);
        Integer iParsed = null;
        if (mRaw != null && !mRaw.isBlank()) {
            iParsed = parseColor(mRaw.trim());
            if (iParsed == null) {
                Log.error(LogCategory.CONFIG, "Valore non valido '" + mKey + "'='" + mRaw.trim() + "', uso il valore automatico");
            }
        }
        this.mEffective.put(mKey, iParsed == null ? "(automatico)" : formatColor(iParsed));
        return iParsed == null ? OptionalInt.empty() : OptionalInt.of(iParsed);
    }

    /** True se la chiave e' presente ma vuota. */
    private boolean isBlank(String mKey) {
        String mRaw = this.mProperties.getProperty(mKey);
        return mRaw != null && mRaw.isBlank();
    }

    /** Long opzionale: assente o vuoto = empty senza WARN; non numerico = ERROR + empty. */
    public OptionalLong getOptionalLong(String mKey) {
        String mRaw = this.mProperties.getProperty(mKey);
        if (mRaw == null || mRaw.isBlank()) {
            this.mEffective.put(mKey, "(vuoto)");
            return OptionalLong.empty();
        }
        try {
            long nValue = Long.parseLong(mRaw.trim());
            this.mEffective.put(mKey, Long.toString(nValue));
            return OptionalLong.of(nValue);
        } catch (NumberFormatException e) {
            Log.error(LogCategory.CONFIG, "Valore non valido '" + mKey + "'='" + mRaw.trim() + "', uso default (vuoto)");
            this.mEffective.put(mKey, "(vuoto)");
            return OptionalLong.empty();
        }
    }

    static String formatColor(int iArgb) {
        return String.format(Locale.ROOT, "#%08X", iArgb);
    }

    private static Integer parseColor(String mRaw) {
        if (!mRaw.startsWith("#")) return null;
        String mHex = mRaw.substring(1);
        if (mHex.length() != 6 && mHex.length() != 8) return null;
        try {
            long nValue = Long.parseLong(mHex, 16);
            return (int) (mHex.length() == 6 ? (0xFF000000L | nValue) : nValue);
        } catch (NumberFormatException e) {
            return null;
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
