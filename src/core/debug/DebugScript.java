package core.debug;

import core.log.Log;
import core.log.LogCategory;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.List;

/**********************************************************************************************
 * Script di debug: comandi a tempo di gioco, uno per riga, nel formato
 * "<secondi> <comando> [argomenti...]" (righe vuote e '#' ignorate).
 * Serve a riprodurre una sequenza di azioni senza tastiera (verifiche visive con
 * screenshot, riproduzione di bug). Lo stato che lo usa decide quali comandi supporta.
 */
public final class DebugScript {

    /** Comando con tempo, nome e argomenti. */
    public record Command(double time, String name, List<String> args) {
    }

    private final List<Command> mCommands;
    private int nNext = 0;


    private DebugScript(List<Command> mCommands) {
        this.mCommands = mCommands;
    }

    /** Analizza le righe; quelle non valide sono ignorate con WARN. */
    public static DebugScript parse(List<String> mLines) {
        List<Command> mCommands = new ArrayList<>();
        for (String mRaw : mLines) {
            String mLine = mRaw.trim();
            if (mLine.isEmpty() || mLine.startsWith("#")) continue;
            String[] mParts = mLine.split("\\s+");
            try {
                if (mParts.length < 2) throw new IllegalArgumentException("comando mancante");
                double fTime = Double.parseDouble(mParts[0]);
                mCommands.add(new Command(fTime, mParts[1], List.copyOf(Arrays.asList(mParts).subList(2, mParts.length))));
            } catch (IllegalArgumentException e) {
                Log.warn(LogCategory.CORE, "Riga dello script di debug ignorata: '" + mLine + "'");
            }
        }
        mCommands.sort(Comparator.comparingDouble(Command::time));
        return new DebugScript(mCommands);
    }

    /** Carica uno script da file; null (con ERROR) se non leggibile. */
    public static DebugScript load(Path mFile) {
        try {
            DebugScript mScript = parse(Files.readAllLines(mFile, StandardCharsets.UTF_8));
            Log.info(LogCategory.CORE, "Script di debug '" + mFile + "': " + mScript.size() + " comandi");
            return mScript;
        } catch (IOException e) {
            Log.error(LogCategory.CORE, "Script di debug non leggibile '" + mFile + "': " + e);
            return null;
        }
    }

    /** Comandi con tempo <= gameTime non ancora consegnati, in ordine. */
    public List<Command> due(double fGameTime) {
        List<Command> mDue = new ArrayList<>();
        while (this.nNext < this.mCommands.size() && this.mCommands.get(this.nNext).time() <= fGameTime) {
            mDue.add(this.mCommands.get(this.nNext++));
        }
        return mDue;
    }

    public int size() {
        return this.mCommands.size();
    }

    public boolean isFinished() {
        return this.nNext >= this.mCommands.size();
    }
}
