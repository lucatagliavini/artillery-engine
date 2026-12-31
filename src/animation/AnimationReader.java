package animation;

import ecs.components.HitKind;
import tools.jackson.core.JacksonException;
import tools.jackson.core.StreamReadFeature;
import tools.jackson.core.json.JsonReadFeature;
import tools.jackson.databind.DeserializationFeature;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.EnumMap;
import java.util.EnumSet;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**********************************************************************************************
 * Legge i file delle animazioni (JSON, commenti ammessi). Severo: chiave ignota, mancante o ripetuta e valore non valido
 * sono errori, con file e percorso nel messaggio. E' l'unica classe che conosce Jackson.
 */
public final class AnimationReader {

    private static final String ID = "[A-Za-z0-9_-]+";
    private static final Set<Contact> FEET = EnumSet.of(Contact.piede_vicino, Contact.piede_lontano);
    /** Chiavi di una posa ammesse solo con l'appoggio "punti". */
    private static final List<String> POINT_KEYS = List.of("appoggi", "rotazione", "pendenza", "sposta", "altezza", "voltati");

    private static final JsonMapper MAPPER = JsonMapper.builder()
            .enable(JsonReadFeature.ALLOW_JAVA_COMMENTS)
            .enable(StreamReadFeature.STRICT_DUPLICATE_DETECTION)
            .enable(DeserializationFeature.FAIL_ON_TRAILING_TOKENS)
            .build();


    private AnimationReader() {
    }

    /** Animazione descritta da un file; l'id e' il nome del file. */
    public static Animation read(Path mFile) throws AnimationException {
        return parse(mFile, n -> animation(mFile.getFileName().toString().replaceFirst("\\.json$", ""), n));
    }

    /** Situazioni e tempi (personaggio.json). */
    public static Cast readCast(Path mFile) throws AnimationException {
        return parse(mFile, AnimationReader::cast);
    }

    @FunctionalInterface
    private interface Parser<T> {
        T parse(Node n) throws AnimationException;
    }

    private static <T> T parse(Path mFile, Parser<T> p) throws AnimationException {
        try {
            return p.parse(new Node(MAPPER.readTree(Files.readString(mFile, StandardCharsets.UTF_8)), ""));
        } catch (JacksonException e) {
            String mLine = e.getLocation() == null || e.getLocation().getLineNr() < 1 ? "" : " (riga " + e.getLocation().getLineNr() + ")";
            throw new AnimationException("'" + mFile + "'" + mLine + ": " + e.getOriginalMessage());
        } catch (IOException e) {
            throw new AnimationException("'" + mFile + "' non leggibile: " + e);
        } catch (AnimationException e) {
            throw new AnimationException("'" + mFile + "', " + e.getMessage());
        }
    }

    // ---- file ----

    private static Animation animation(String mId, Node n) throws AnimationException {
        n.keys("avanza", "appoggio", "durata", "faccia", "pose");
        Advance mAdvance = n.need("avanza").choice(Advance.class);
        Support mSupport = n.need("appoggio").choice(Support.class);
        boolean bPoints = mSupport == Support.punti;
        if (bPoints && mAdvance != Advance.stato) throw n.need("appoggio").error("'punti' vale solo con avanza 'stato'");
        double fDuration = 0;
        if (bPoints) fDuration = n.need("durata").number(1e-3, 60);
        else if (n.has("durata")) throw n.need("durata").error("ammessa solo con appoggio 'punti'");
        Face mFace = n.has("faccia") ? n.need("faccia").choice(Face.class) : null;
        List<Key> l = new ArrayList<>();
        boolean bTurned = false;
        for (Node k : n.need("pose").list()) {
            Key mKey = key(k, bPoints, mFace);
            if (!l.isEmpty() && mKey.at() <= l.getLast().at()) throw k.need("a").error("deve crescere da una posa all'altra");
            if (mAdvance == Advance.stato && (mKey.at() < 0 || mKey.at() > 1)) throw k.need("a").error("deve stare tra 0 e 1");
            if (mAdvance == Advance.strada && (mKey.at() < 0 || mKey.at() >= 1)) throw k.need("a").error("deve stare tra 0 e 1, escluso");
            if (mKey.turnAround() && mKey.contacts().isEmpty()) throw k.need("voltati").error("serve l'appoggio dei piedi");
            bTurned |= mKey.turnAround();
            // Voltandosi la figura si specchia: solo i piedi possono cambiare presa senza che si noti.
            if (bTurned && !FEET.containsAll(mKey.contacts())) throw k.need("appoggi").error("da 'voltati' in poi solo i piedi");
            l.add(mKey);
        }
        if (l.isEmpty()) throw n.need("pose").error("serve almeno una posa");
        return new Animation(mId, mAdvance, mSupport, fDuration, l);
    }

    private static Key key(Node n, boolean bPoints, Face mFileFace) throws AnimationException {
        n.keys("a", "arrivo", "angoli", "come", "faccia", "testa_specchiata", "appoggi", "rotazione", "pendenza", "sposta", "altezza", "voltati");
        if (!bPoints) for (String s : POINT_KEYS) if (n.has(s)) throw n.need(s).error("ammessa solo con appoggio 'punti'");
        Map<Channel, Value> mAngles = null;
        String mLike = null;
        if (n.has("come")) {
            if (n.has("angoli")) throw n.need("come").error("non si usa insieme ad 'angoli'");
            mLike = n.need("come").id();
        } else {
            mAngles = angles(n.need("angoli"));
        }
        Face mFace = n.has("faccia") ? n.need("faccia").choice(Face.class) : mFileFace;
        Set<Contact> mContacts = EnumSet.noneOf(Contact.class);
        if (n.has("appoggi")) for (Node c : n.need("appoggi").list()) mContacts.add(c.choice(Contact.class));
        if (n.has("altezza") && !mContacts.isEmpty()) throw n.need("altezza").error("non si usa insieme ad 'appoggi'");
        return new Key(n.need("a").number(-1e6, 1e6), n.has("arrivo") ? n.need("arrivo").choice(Easing.class) : Easing.lineare,
                mAngles, mLike, mFace == null && mLike == null ? Face.NORMAL : mFace, mContacts,
                n.number("rotazione", 0, -360, 360), n.number("pendenza", 0, 0, 1), n.number("sposta", 0, -2, 2), n.number("altezza", 0, 0, 2),
                n.has("testa_specchiata") && n.need("testa_specchiata").flag(), n.has("voltati") && n.need("voltati").flag());
    }

    private static Map<Channel, Value> angles(Node n) throws AnimationException {
        String[] mNames = new String[Channel.values().length];
        for (Channel c : Channel.values()) mNames[c.ordinal()] = c.name();
        n.keys(mNames);
        Map<Channel, Value> m = new EnumMap<>(Channel.class);
        for (Channel c : Channel.values()) {
            m.put(c, c == Channel.respiro && !n.has(c.name()) ? new Value(0, List.of(), List.of()) : value(n.need(c.name())));
        }
        return m;
    }

    private static Value value(Node n) throws AnimationException {
        if (n.json.isNumber()) return new Value(n.number(), List.of(), List.of());
        if (!n.json.isObject()) throw n.error("serve un numero o un oggetto con 'base'");
        n.keys("base", "onde", "segue");
        List<Value.Wave> mWaves = new ArrayList<>();
        if (n.has("onde")) for (Node w : n.need("onde").list()) mWaves.add(wave(w));
        List<Value.Follow> mFollows = new ArrayList<>();
        if (n.has("segue")) {
            for (Node f : n.need("segue").list()) {
                f.keys("grandezza", "fattore", "min", "max");
                double fMin = f.need("min").number();
                mFollows.add(new Value.Follow(f.need("grandezza").choice(Quantity.class), f.need("fattore").number(), fMin, f.need("max").number(fMin, 1e6)));
            }
        }
        return new Value(n.need("base").number(), mWaves, mFollows);
    }

    private static Value.Wave wave(Node n) throws AnimationException {
        n.keys("ampiezza", "pulsazione", "fase", "forma", "scala");
        boolean bHalf = false;
        if (n.has("forma")) {
            String s = n.need("forma").text();
            bHalf = s.equals("mezza_onda");
            if (!bHalf && !s.equals("onda")) throw n.need("forma").error("'" + s + "': valori ammessi onda, mezza_onda");
        }
        return new Value.Wave(n.need("ampiezza").number(), n.need("pulsazione").number(), n.number("fase", 0, -1e6, 1e6), bHalf,
                n.has("scala") ? scale(n.need("scala")) : null);
    }

    private static Value.Scale scale(Node n) throws AnimationException {
        n.keys("grandezza", "da", "a", "valori");
        double fFrom = n.need("da").number(), fTo = n.need("a").number();
        if (fFrom == fTo) throw n.error("'da' e 'a' uguali");
        List<Node> l = n.need("valori").list();
        if (l.size() != 2) throw n.need("valori").error("servono due numeri");
        return new Value.Scale(n.need("grandezza").choice(Quantity.class), fFrom, fTo, l.get(0).number(), l.get(1).number());
    }

    private static Cast cast(Node n) throws AnimationException {
        n.keys("animazioni", "stacco_caduta", "stacco_salto", "atterraggio", "ciclo_passo", "durata_colpo", "inerzia", "sguardo", "rialzi");
        Node a = n.need("animazioni"), l = n.need("atterraggio");
        a.keys(Cast.SITUATIONS.toArray(String[]::new));
        l.keys("durata", "intensita");
        Map<String, String> m = new HashMap<>();
        for (String s : Cast.SITUATIONS) m.put(s, a.need(s).id());
        Node r = n.need("rialzi");
        r.keys(Arrays.stream(HitKind.values()).map(HitKind::key).toArray(String[]::new));
        Map<HitKind, String> mRises = new EnumMap<>(HitKind.class);
        for (HitKind k : HitKind.values()) mRises.put(k, r.need(k.key()).id());
        return new Cast(m, n.need("stacco_caduta").number(1e-3, 10), n.need("stacco_salto").number(1e-3, 10),
                l.need("durata").number(1e-3, 10), l.need("intensita").number(0, 1), n.need("ciclo_passo").number(1e-3, 10),
                n.need("durata_colpo").number(0, 2), n.has("inerzia") ? inertia(n.need("inerzia")) : Inertia.DEFAULT,
                n.has("sguardo") ? look(n.need("sguardo")) : Look.DEFAULT, mRises);
    }

    private static Look look(Node n) throws AnimationException {
        n.keys("indietro", "avanti");
        return new Look(n.need("indietro").number(0, 90), n.need("avanti").number(0, 90));
    }

    private static Inertia inertia(Node n) throws AnimationException {
        n.keys("arti", "giunture", "tronco", "a_terra", "spinta", "colpo_massimo", "rotazione");
        return new Inertia(spring(n.need("arti")), spring(n.need("giunture")), spring(n.need("tronco")), spring(n.need("a_terra")),
                n.need("spinta").number(0, 5), n.need("colpo_massimo").number(0, 5000), n.need("rotazione").number(0, 1));
    }

    /** Oltre questi limiti la molla, calcolata a passi, diventerebbe instabile. */
    private static Inertia.Spring spring(Node n) throws AnimationException {
        n.keys("prontezza", "smorzamento");
        return new Inertia.Spring(n.need("prontezza").number(1, 40), n.need("smorzamento").number(0.05, 1.5));
    }

    // ---- nodi ----

    /** Valore JSON col suo percorso, per i messaggi d'errore. */
    private record Node(JsonNode json, String path) {

        AnimationException error(String mWhy) {
            return new AnimationException((this.path.isEmpty() ? "radice" : this.path) + ": " + mWhy);
        }

        private String child(String mKey) {
            return this.path.isEmpty() ? mKey : this.path + "." + mKey;
        }

        /** Il valore e' un oggetto e non ha altre chiavi. */
        void keys(String... mAllowed) throws AnimationException {
            if (!this.json.isObject()) throw this.error("serve un oggetto");
            Set<String> s = new HashSet<>(List.of(mAllowed));
            for (Map.Entry<String, JsonNode> e : this.json.properties()) {
                if (!s.contains(e.getKey())) throw new AnimationException(this.child(e.getKey()) + ": chiave sconosciuta");
            }
        }

        boolean has(String mKey) {
            return this.json.has(mKey);
        }

        Node need(String mKey) throws AnimationException {
            if (!this.json.has(mKey)) throw new AnimationException(this.child(mKey) + ": chiave mancante");
            return new Node(this.json.get(mKey), this.child(mKey));
        }

        List<Node> list() throws AnimationException {
            if (!this.json.isArray()) throw this.error("serve un elenco");
            List<Node> l = new ArrayList<>();
            for (int i = 0; i < this.json.size(); i++) l.add(new Node(this.json.get(i), this.path + "[" + i + "]"));
            return l;
        }

        double number() throws AnimationException {
            double v = this.json.isNumber() ? this.json.doubleValueOpt().orElse(Double.NaN) : Double.NaN;
            if (!Double.isFinite(v)) throw this.error("serve un numero");
            return v;
        }

        double number(double fMin, double fMax) throws AnimationException {
            double v = this.number();
            if (v < fMin || v > fMax) throw this.error(v + " fuori dai limiti " + fMin + ".." + fMax);
            return v;
        }

        double number(String mKey, double fDefault, double fMin, double fMax) throws AnimationException {
            return this.has(mKey) ? this.need(mKey).number(fMin, fMax) : fDefault;
        }

        boolean flag() throws AnimationException {
            if (!this.json.isBoolean()) throw this.error("serve true o false");
            return this.json.booleanValue();
        }

        String text() throws AnimationException {
            if (!this.json.isString()) throw this.error("serve un testo");
            return this.json.stringValue();
        }

        String id() throws AnimationException {
            String s = this.text();
            if (!s.matches(ID)) throw this.error("'" + s + "': nome non valido");
            return s;
        }

        <E extends Enum<E>> E choice(Class<E> mType) throws AnimationException {
            String s = this.text();
            for (E e : mType.getEnumConstants()) if (e.name().equals(s)) return e;
            throw this.error("'" + s + "': valori ammessi " + List.of(mType.getEnumConstants()));
        }
    }
}
