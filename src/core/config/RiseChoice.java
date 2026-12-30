package core.config;

import ecs.components.HitKind;

import java.util.EnumMap;
import java.util.Map;

/**
 * Modo di rialzarsi scelto nella scheda di un personaggio, facoltativo.
 * @param all animazione per ogni colpo; null = nessuna preferenza
 * @param byHit animazione per un tipo di colpo, piu' importante di all
 */
public record RiseChoice(String all, Map<HitKind, String> byHit) {

    public static final RiseChoice NONE = new RiseChoice(null, Map.of());

    public RiseChoice {
        byHit = Map.copyOf(byHit);
    }

    /** Chiavi "rise" e "rise.<colpo>"; se mancano non e' un errore. */
    static RiseChoice from(ConfigLoader c) {
        Map<HitKind, String> m = new EnumMap<>(HitKind.class);
        for (HitKind k : HitKind.values()) {
            String s = id(c, "rise." + k.key());
            if (s != null) m.put(k, s);
        }
        return new RiseChoice(id(c, "rise"), m);
    }

    private static String id(ConfigLoader c, String mKey) {
        if (!c.has(mKey)) return null;
        String s = c.getId(mKey, "", false);
        return s.isEmpty() ? null : s;
    }
}
