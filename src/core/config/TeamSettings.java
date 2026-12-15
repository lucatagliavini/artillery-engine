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
 */
public record TeamSettings(String name, int color, List<CharacterSheet> members) {

    private static final int DEFAULT_MEMBERS = 4;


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
        return new TeamSettings(c.getString("name", mKey), c.getColor("color", iDefaultColor), mIds.stream().map(mSheets).toList());
    }

    private static List<String> split(String mList) {
        return Arrays.stream(mList.split(",")).map(String::trim).filter(s -> !s.isEmpty()).toList();
    }
}
