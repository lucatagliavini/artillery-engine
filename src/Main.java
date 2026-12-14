import core.GameContainer;
import core.Settings;
import core.log.Log;
import core.log.LogCategory;
import javafx.application.Application;

import java.nio.file.Path;

public class Main {

    /** Carichiamo la configurazione (e il log) e lanciamo l'applicazione. */
    public static void main(String[] args) {
        Path mConfigDir = Path.of(System.getProperty("engine.configDir", Settings.DEFAULT_CONFIG_DIR.toString()));
        Settings.load(mConfigDir, Path.of("logs"));
        Thread.setDefaultUncaughtExceptionHandler((mThread, mError) ->
                Log.error(LogCategory.CORE, "Eccezione non gestita nel thread " + mThread.getName(), mError));
        Log.info(LogCategory.CORE, "Avvio del motore, configurazione da '" + mConfigDir.toAbsolutePath() + "'");
        try {
            Application.launch(GameContainer.class, args);
        }
        catch (Exception e) {
            Log.error(LogCategory.CORE, "Errore fatale all'avvio", e);
        }
    }
}
