package game.character;

import animation.Advance;
import animation.Animation;
import animation.AnimationLibrary;
import animation.Channel;
import animation.Contact;
import animation.Easing;
import animation.Face;
import animation.Key;
import animation.Support;
import animation.Value;
import core.config.CharacterSheet;
import core.config.RiseChoice;
import core.config.TeamSettings;
import core.log.Log;
import core.log.LogCategory;
import ecs.components.CharacterComponent;
import ecs.components.HitKind;

import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**********************************************************************************************
 * Come si rialza un personaggio: prima la sua scheda per quel tipo di colpo, poi la scheda per tutti i colpi, poi la
 * regola di personaggio.json. Chi non si e' disteso si raddrizza e basta.
 */
public final class RiseRules {

    /** Rialzo di chi non si e' disteso, e riserva degli altri. */
    public static final String STRAIGHTEN = "raddrizzarsi";
    /** Riserva dell'ultima riserva: dalla posa in cui si e' fermato passa in piedi (s). */
    private static final Animation PLAIN = plain(0.42);

    private final AnimationLibrary mLibrary;
    private String mForced = null;


    public RiseRules(AnimationLibrary mLibrary) {
        this.mLibrary = mLibrary;
    }

    AnimationLibrary animations() {
        return this.mLibrary;
    }

    public Animation choose(CharacterComponent c) {
        if (this.mForced != null && this.mLibrary.rises(this.mForced)) return this.mLibrary.get(this.mForced);
        if (c.bTouched) {
            RiseChoice r = c.mSheet.rise();
            for (String s : new String[] {r.byHit().get(c.hitKind), r.all(), this.mLibrary.cast().rises().get(c.hitKind)}) {
                if (s != null && this.mLibrary.rises(s)) return this.mLibrary.get(s);
            }
        }
        return this.mLibrary.rises(STRAIGHTEN) ? this.mLibrary.get(STRAIGHTEN) : PLAIN;
    }

    /** Per le prove: tutti si rialzano cosi'; null = torna alla regola. */
    public void force(String mId) {
        this.mForced = mId;
    }

    /** Un ERROR per ogni animazione scelta che non c'e' o non serve a rialzarsi. */
    public static void check(List<TeamSettings> l, AnimationLibrary a) {
        for (TeamSettings t : l) {
            for (CharacterSheet s : t.members()) {
                check(a, s.rise().all(), "scheda '" + s.id() + "', rise");
                for (HitKind k : HitKind.values()) check(a, s.rise().byHit().get(k), "scheda '" + s.id() + "', rise." + k.key());
            }
        }
        for (HitKind k : HitKind.values()) check(a, a.cast().rises().get(k), "personaggio.json, rialzi." + k.key());
        check(a, STRAIGHTEN, "chi non si e' disteso");
    }

    private static void check(AnimationLibrary a, String mId, String mWhere) {
        if (mId == null || a.rises(mId)) return;
        Log.error(LogCategory.CONFIG, "Animazioni: " + mWhere + ": '" + mId + "' "
                + (a.has(mId) ? "non ha appoggio 'punti'" : "non esiste") + "; uso la scelta successiva");
    }

    private static Animation plain(double fDuration) {
        Map<Channel, Value> m = new EnumMap<>(Channel.class);
        for (Channel c : Channel.values()) m.put(c, new Value(0, List.of(), List.of()));
        return new Animation("riserva", Advance.stato, Support.punti, fDuration, List.of(new Key(0, Easing.lineare, m, null, Face.NORMAL,
                Set.of(Contact.piede_vicino, Contact.piede_lontano), 0, 0, 0, 0, false, false)));
    }
}
