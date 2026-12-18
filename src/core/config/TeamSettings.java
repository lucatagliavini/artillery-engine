package core.config;

import core.log.Log;
import core.log.LogCategory;

import java.util.Arrays;
import java.util.List;
import java.util.function.Function;
import java.util.stream.IntStream;

/**
 * Squadra (team1.properties, team2.properties).
 * @param name nome mostrato in gioco
 * @param color colore della squadra (ARGB)
 * @param members schede dei componenti, in ordine di turno
 * @param captain scheda del capitano; vuota = nessun capitano
 * @param captainWeapon id dell'arma personale del capitano; vuota = nessuna
 */
public record TeamSettings(String name, int color, List<CharacterSheet> members, String captain, String captainWeapon) {

    private static final int DEFAULT_MEMBERS = 4;

    /** Squadra senza capitano. */
    public TeamSettings(String name, int color, List<CharacterSheet> members) {
        this(name, color, members, "", "");
    }


    /**
     * @param mKey nome del file senza estensione, usato per i valori di default
     * @param mSheets restituisce la scheda di un id
     */
    public static TeamSettings from(String mKey, int iDefaultColor, ConfigLoader c, Function<String, CharacterSheet> mSheets) {
        String mDefault = String.join(",", IntStream.rangeClosed(1, DEFAULT_MEMBERS).mapToObj(i -> mKey + "_" + i).toList());
        List<String> mIds = split(c.getString("members", mDefault));
        if (mIds.isEmpty()) {
            Log.error(LogCategory.CONFIG, "Nessun componente in '" + c.getSource() + "', uso " + mDefault);
            mIds = split(mDefault);
        }
        String mCaptain = c.getString("captain", "").trim();
        if (!mCaptain.isEmpty() && !mIds.contains(mCaptain)) {
            Log.warn(LogCategory.CONFIG, "Capitano '" + mCaptain + "' non e' tra i componenti di '" + c.getSource() + "': nessun capitano");
            mCaptain = "";
        }
        return new TeamSettings(c.getString("name", mKey), c.getColor("color", iDefaultColor), mIds.stream().map(mSheets).toList(),
                mCaptain, mCaptain.isEmpty() ? "" : c.getString("captain.weapon", "").trim());
    }

    private static List<String> split(String mList) {
        return Arrays.stream(mList.split(",")).map(String::trim).filter(s -> !s.isEmpty()).toList();
    }
}
