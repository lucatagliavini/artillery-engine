package core.log;

import java.io.BufferedWriter;
import java.io.IOException;
import java.io.PrintWriter;
import java.io.StringWriter;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.function.DoubleSupplier;

/**************************************************************************
 * Logger statico del motore: console + file opzionale (logs/engine.log).
 *
 * Formato riga (una riga per evento, facile da filtrare con grep):
 *   2026-12-14T10:15:02.113 [INFO ] [MATCH  ] t=12.350s messaggio
 * dove t= e' il tempo di gioco (fornito da setGameTimeSupplier).
 *
 * Le righe emesse prima della prima configure() vengono tenute in un buffer
 * e scritte nel file appena viene aperto.
 */
public final class Log {

    public static final String LOG_FILE_NAME = "engine.log";
    public static final String PREV_LOG_FILE_NAME = "engine.prev.log";

    private static final DateTimeFormatter TIMESTAMP_FORMAT =
            DateTimeFormatter.ofPattern("yyyy-MM-dd'T'HH:mm:ss.SSS");
    private static final int MAX_PENDING_LINES = 10_000;

    private static LogLevel mDefaultLevel = LogLevel.INFO;
    private static final Map<LogCategory, LogLevel> mOverrides = new EnumMap<>(LogCategory.class);
    private static DoubleSupplier mGameTimeSupplier = () -> 0.0;
    private static BufferedWriter mFileWriter = null;
    private static boolean bConfigured = false;
    private static final List<String> mPendingLines = new ArrayList<>();


    private Log() {
    }

    /**
     * Configura livelli e file di log.
     * @param mDefault livello di default per tutte le categorie
     * @param mCategoryOverrides livelli specifici per categoria
     * @param mLogDir cartella del file di log; null = solo console
     */
    public static synchronized void configure(LogLevel mDefault, Map<LogCategory, LogLevel> mCategoryOverrides, Path mLogDir) {
        closeWriter();
        mDefaultLevel = mDefault;
        mOverrides.clear();
        mOverrides.putAll(mCategoryOverrides);

        if (mLogDir != null) {
            openLogFile(mLogDir);
        }
        // Il buffer pre-configurazione serve solo fino alla prima configure():
        if (mFileWriter != null) {
            for (String mLine : mPendingLines) writeToFile(mLine);
        }
        mPendingLines.clear();
        bConfigured = true;
    }

    /** Sorgente del tempo di gioco (secondi) stampato come t= in ogni riga. */
    public static synchronized void setGameTimeSupplier(DoubleSupplier mSupplier) {
        mGameTimeSupplier = (mSupplier != null) ? mSupplier : () -> 0.0;
    }

    public static void trace(LogCategory mCategory, String mMessage) {
        log(LogLevel.TRACE, mCategory, mMessage);
    }

    public static void debug(LogCategory mCategory, String mMessage) {
        log(LogLevel.DEBUG, mCategory, mMessage);
    }

    public static void info(LogCategory mCategory, String mMessage) {
        log(LogLevel.INFO, mCategory, mMessage);
    }

    public static void warn(LogCategory mCategory, String mMessage) {
        log(LogLevel.WARN, mCategory, mMessage);
    }

    public static void error(LogCategory mCategory, String mMessage) {
        log(LogLevel.ERROR, mCategory, mMessage);
    }

    /** Errore con eccezione: lo stack trace viene accodato alla riga. */
    public static void error(LogCategory mCategory, String mMessage, Throwable mError) {
        StringWriter mTrace = new StringWriter();
        mError.printStackTrace(new PrintWriter(mTrace));
        log(LogLevel.ERROR, mCategory, mMessage + System.lineSeparator() + mTrace.toString().stripTrailing());
    }

    /** True se un messaggio di questo livello e categoria verrebbe emesso. */
    public static synchronized boolean isEnabled(LogCategory mCategory, LogLevel mLevel) {
        if (mLevel == LogLevel.OFF) return false;
        LogLevel mThreshold = mOverrides.getOrDefault(mCategory, mDefaultLevel);
        return mThreshold != LogLevel.OFF && mLevel.ordinal() >= mThreshold.ordinal();
    }

    /** Formatta una riga di log (pubblico per i test). */
    public static String formatLine(LocalDateTime mTimestamp, LogLevel mLevel, LogCategory mCategory,
                                    double fGameTime, String mMessage) {
        return String.format(Locale.ROOT, "%s [%-5s] [%-7s] t=%.3fs %s",
                TIMESTAMP_FORMAT.format(mTimestamp), mLevel.name(), mCategory.name(), fGameTime, mMessage);
    }

    /** Chiude il file di log (da chiamare all'uscita). */
    public static synchronized void shutdown() {
        closeWriter();
    }

    /** Riporta il logger allo stato iniziale (solo per i test). */
    public static synchronized void resetForTests() {
        closeWriter();
        mDefaultLevel = LogLevel.INFO;
        mOverrides.clear();
        mPendingLines.clear();
        bConfigured = false;
    }

    // ---------------------------------------------------------------

    private static synchronized void log(LogLevel mLevel, LogCategory mCategory, String mMessage) {
        if (!isEnabled(mCategory, mLevel)) return;
        String mLine = formatLine(LocalDateTime.now(), mLevel, mCategory, mGameTimeSupplier.getAsDouble(), mMessage);

        if (mLevel.ordinal() >= LogLevel.WARN.ordinal()) {
            System.err.println(mLine);
        } else {
            System.out.println(mLine);
        }

        if (mFileWriter != null) {
            writeToFile(mLine);
        } else if (!bConfigured && mPendingLines.size() < MAX_PENDING_LINES) {
            mPendingLines.add(mLine);
        }
    }

    private static void openLogFile(Path mLogDir) {
        try {
            Files.createDirectories(mLogDir);
            Path mLogFile = mLogDir.resolve(LOG_FILE_NAME);
            if (Files.exists(mLogFile)) {
                Files.move(mLogFile, mLogDir.resolve(PREV_LOG_FILE_NAME), StandardCopyOption.REPLACE_EXISTING);
            }
            mFileWriter = Files.newBufferedWriter(mLogFile, StandardCharsets.UTF_8);
        } catch (IOException | RuntimeException e) {
            mFileWriter = null;
            System.err.println(formatLine(LocalDateTime.now(), LogLevel.ERROR, LogCategory.CORE, 0.0,
                    "Impossibile aprire il file di log in '" + mLogDir + "': " + e + " - continuo solo su console"));
        }
    }

    private static void writeToFile(String mLine) {
        try {
            mFileWriter.write(mLine);
            mFileWriter.newLine();
            mFileWriter.flush();
        } catch (IOException e) {
            System.err.println("Scrittura log fallita, disattivo il file: " + e);
            closeWriter();
        }
    }

    private static void closeWriter() {
        if (mFileWriter == null) return;
        try {
            mFileWriter.close();
        } catch (IOException ignored) {
            // Chiusura best-effort.
        }
        mFileWriter = null;
    }
}
