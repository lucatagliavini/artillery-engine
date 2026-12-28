package animation;

import core.log.Log;
import core.log.LogCategory;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.EnumMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.stream.Stream;

/**********************************************************************************************
 * Tutte le animazioni di una cartella: un file JSON ciascuna, piu' personaggio.json. Un file sbagliato non ferma mai il
 * gioco: ERROR nel log e posa di riserva, o la versione precedente se si sta ricaricando.
 */
public final class AnimationLibrary {

    private static final String CAST_FILE = "personaggio.json";
    /** In piedi, immobile: per cio' che manca. */
    private static final Animation STILL = new Animation("riserva", Advance.tempo, Support.piedi, 0, List.of(still(Set.of())));

    private record Content(Map<String, Animation> animations, Cast cast) {}

    private final Path mDir;
    private volatile Content mContent = new Content(Map.of(), Cast.DEFAULT);


    private AnimationLibrary(Path mDir) {
        this.mDir = mDir;
    }

    public static AnimationLibrary load(Path mDir) {
        AnimationLibrary l = new AnimationLibrary(mDir);
        l.reload();
        return l;
    }

    /** Rilegge i file; di quelli sbagliati resta la versione precedente. */
    public void reload() {
        Content mOld = this.mContent;
        // File gia' segnalati: chi li usa non ripete l'errore.
        Set<String> mReported = new HashSet<>();
        Map<String, Animation> m = this.readAll(mOld.animations(), mReported);
        this.checkReferences(m, mOld.animations(), mReported);
        Cast mCast = mOld.cast();
        try {
            mCast = AnimationReader.readCast(this.mDir.resolve(CAST_FILE));
        } catch (AnimationException e) {
            Log.error(LogCategory.CONFIG, "Animazioni: " + e.getMessage() + "; uso i valori " + (mOld.animations().isEmpty() ? "di riserva" : "di prima"));
        }
        this.mContent = new Content(Map.copyOf(m), mCast);
        for (String s : Cast.SITUATIONS) {
            String mId = mCast.animations().get(s);
            if (this.usable(mId) || !this.has(mId) && mReported.contains(mId)) continue;
            Log.error(LogCategory.CONFIG, "Animazioni: '" + mId + "' per '" + s + "' "
                    + (this.has(mId) ? "ha appoggio 'punti', ammesso solo per rialzarsi" : "non esiste") + "; uso la posa di riserva");
        }
        Log.info(LogCategory.CONFIG, "Animazioni caricate da '" + this.mDir + "': " + m.size());
    }

    /** Animazione per id; una posa ferma se non c'e'. */
    public Animation get(String mId) {
        return this.mContent.animations().getOrDefault(mId, STILL);
    }

    public boolean has(String mId) {
        return this.mContent.animations().containsKey(mId);
    }

    /** Vero se l'animazione c'e' e serve a rialzarsi (appoggio a punti). */
    public boolean rises(String mId) {
        return this.has(mId) && this.get(mId).support() == Support.punti;
    }

    /** Animazione di una situazione (Cast.SITUATIONS). */
    public Animation of(String mSituation) {
        String mId = this.cast().animations().get(mSituation);
        return this.usable(mId) ? this.get(mId) : STILL;
    }

    public Cast cast() {
        return this.mContent.cast();
    }

    public Frame sample(String mId, Moment m) {
        return this.get(mId).sample(m, this::get);
    }

    // ---------------------------------------------------------------

    /** Vero se va bene per una posa continua. */
    private boolean usable(String mId) {
        return this.has(mId) && this.get(mId).support() != Support.punti;
    }

    private Map<String, Animation> readAll(Map<String, Animation> mOld, Set<String> mReported) {
        Map<String, Animation> m = new TreeMap<>();
        try (Stream<Path> s = Files.list(this.mDir)) {
            for (Path p : s.filter(f -> f.getFileName().toString().endsWith(".json")).sorted().toList()) {
                String mName = p.getFileName().toString();
                if (mName.equals(CAST_FILE)) continue;
                String mId = mName.substring(0, mName.length() - ".json".length());
                try {
                    m.put(mId, AnimationReader.read(p));
                } catch (AnimationException e) {
                    this.fallBack(mId, e.getMessage(), m, mOld, mReported);
                }
            }
        } catch (IOException e) {
            Log.error(LogCategory.CONFIG, "Animazioni: cartella '" + this.mDir + "' non leggibile: " + e);
        }
        for (String mId : mOld.keySet()) {
            if (!m.containsKey(mId) && !mReported.contains(mId)) this.fallBack(mId, "'" + mId + ".json' non c'e' piu'", m, mOld, mReported);
        }
        return m;
    }

    /** Riferimenti inesistenti o circolari: torna la versione di prima oppure l'animazione si scarta, finche' il resto e' coerente. */
    private void checkReferences(Map<String, Animation> m, Map<String, Animation> mOld, Set<String> mReported) {
        for (boolean bChanged = true; bChanged; ) {
            bChanged = false;
            for (Animation a : List.copyOf(m.values())) {
                String mWhy = badReference(a, m, new HashSet<>());
                if (mWhy == null) continue;
                Animation mPrevious = mOld.get(a.id());
                m.remove(a.id());
                if (mPrevious != a) this.fallBack(a.id(), "'" + a.id() + ".json': " + mWhy, m, mOld, mReported);
                bChanged = true;
            }
        }
    }

    private static String badReference(Animation a, Map<String, Animation> m, Set<String> mSeen) {
        if (!mSeen.add(a.id())) return "riferimento circolare";
        for (Key k : a.keys()) {
            if (k.like() == null) continue;
            Animation b = m.get(k.like());
            if (b == null) return "'" + k.like() + "' non esiste";
            String mWhy = badReference(b, m, new HashSet<>(mSeen));
            if (mWhy != null) return mWhy;
        }
        return null;
    }

    private void fallBack(String mId, String mWhy, Map<String, Animation> m, Map<String, Animation> mOld, Set<String> mReported) {
        Animation mPrevious = mOld.get(mId);
        if (mPrevious != null) m.put(mId, mPrevious);
        mReported.add(mId);
        Log.error(LogCategory.CONFIG, "Animazioni: " + mWhy + "; uso " + (mPrevious != null ? "la versione di prima" : "la posa di riserva"));
    }

    private static Key still(Set<Contact> mContacts) {
        Map<Channel, Value> m = new EnumMap<>(Channel.class);
        for (Channel c : Channel.values()) m.put(c, new Value(0, List.of(), List.of()));
        return new Key(0, Easing.lineare, m, null, Face.NORMAL, mContacts, 0, 0, 0, 0, false, false);
    }
}
