package game.character;

import ecs.components.CharacterComponent;
import ecs.components.CharacterComponent.State;

/**********************************************************************************************
 * Assetto di chi e' sbalzato. Il corpo e' un solo pezzo rigido tirato da una molla smorzata: nel primo volo si
 * inclina in avanti tanto piu' quanto va veloce, e "nuota"; toccato il suolo si distende lungo il pendio, testa
 * avanti, e ci scivola sopra; fermo si rimette in piedi con calma. Niente capriole agli urti (provate e scartate
 * dall'utente, 2026-12-18). Cambia solo il disegno, non la traiettoria.
 */
public final class Tumble {

    /** Assetto del primo volo e quanto cambia tra salita e discesa (gradi). */
    private static final double FLIGHT_TILT = 62.0, FLIGHT_DIVE = 14.0;
    /** Velocita' oltre cui il corpo e' del tutto inclinato nel primo volo (px/s). */
    private static final double FULL_TILT_SPEED = 80.0;
    /** Disteso: orizzontale piu' la pendenza, che il corpo asseconda fino a MAX_SLOPE (gradi). */
    private static final double LYING_TILT = 90.0, MAX_SLOPE = 60.0;
    /** Una normale con componente verticale oltre questa (verso l'alto) e' un suolo, non una parete o un soffitto. */
    private static final double FLOOR_NY = -0.5;
    /** Molla: prontezza (rad/s) nel seguire il volo e il pendio e nel raddrizzarsi in aria, smorzamento (1 = nessuna oscillazione). */
    private static final double FLIGHT_STIFFNESS = 16.0, RISE_STIFFNESS = 6.0, FLIGHT_DAMPING = 0.8, RISE_DAMPING = 1.0;
    /**
     * Fasi del rialzarsi da fermo (character.riseTime), in frazioni: fino a TUCK_PART porta le ginocchia sotto di se'
     * restando disteso, fino a ROLL_PART si raddrizza raccolto, poi da abbassato si alza in piedi.
     */
    private static final double TUCK_PART = 0.25, ROLL_PART = 0.6;
    /** Chi si ferma senza essersi disteso, quasi dritto, si rialza prima: durata minima rispetto a riseTime. */
    private static final double MIN_RISE_PART = 0.35;
    /** Chi striscia via senza staccarsi da terra dopo questo tempo e' comunque sul suolo (s). */
    private static final double SKID_TIME = 0.15;
    /** Tempo per distendere braccia e gambe a contatto col suolo (s). */
    private static final double LIE_TIME = 0.12;

    private Tumble() {
    }

    /** Inizio di un volo; nFacing e' il nuovo verso in cui guarda. */
    static void start(CharacterComponent c, int nFacing) {
        // Specchiando la figura si specchia anche l'angolo: a schermo non si muove nulla.
        if (nFacing != c.nFacing) {
            c.fTilt = -c.fTilt;
            c.fTiltSpeed = -c.fTiltSpeed;
        }
        c.nFacing = nFacing;
        c.bTouched = false;
        c.bLifted = false;
        c.bRising = false;
    }

    /** Fase del rialzarsi in cui raccoglie braccia e gambe: da 0 (disteso) a 1 (raccolto). */
    public static double tuck(CharacterComponent c) {
        return smooth(c.fRise / TUCK_PART);
    }

    /** Fase del rialzarsi in cui si raddrizza: da 0 (disteso) a 1 (dritto, abbassato). */
    public static double roll(CharacterComponent c) {
        return smooth((c.fRise - TUCK_PART) / (ROLL_PART - TUCK_PART));
    }

    /** Fase del rialzarsi in cui si alza: da 0 (abbassato) a 1 (in piedi). */
    public static double stand(CharacterComponent c) {
        return smooth((c.fRise - ROLL_PART) / (1 - ROLL_PART));
    }

    /**
     * @param bContact a contatto col terreno in questo step
     * @param nx normale del terreno nell'ultimo contatto (verso l'esterno), con ny
     * @param fRiseTime tempo per rialzarsi da disteso (s)
     */
    public static void update(CharacterComponent c, double vx, double vy, boolean bContact, double nx, double ny,
                              double fRiseTime, double fDt) {
        boolean bFlying = c.state == State.BLOWN;
        if (!bContact) c.bLifted = true;
        // Il terreno da cui parte non conta: lo tocca ancora nello step della spinta.
        boolean bOnFloor = bFlying && bContact && ny < FLOOR_NY && (c.bLifted || c.fStateTime > SKID_TIME);
        if (bOnFloor) {
            c.bTouched = true;
            // Positiva se il terreno scende nel verso in cui guarda: la testa sta piu' in basso dei piedi.
            double fSlope = Math.toDegrees(Math.atan2(nx, -ny)) * c.nFacing;
            c.fLieSlope = Math.max(-MAX_SLOPE, Math.min(MAX_SLOPE, fSlope));
        }
        // Fermo: le braccia e le gambe distese restano tali, la sequenza del rialzarsi parte da li'.
        boolean bLying = bOnFloor || (!bFlying && c.bTouched);
        c.fLying += Math.max(-fDt / LIE_TIME, Math.min(fDt / LIE_TIME, (bLying ? 1 : 0) - c.fLying));
        if (!bFlying) {
            rise(c, fRiseTime, fDt);
            return;
        }
        double fTarget = 0;
        if (c.bTouched) {
            fTarget = LYING_TILT + c.fLieSlope;
        } else {
            double fDive = FLIGHT_DIVE * Math.max(-1, Math.min(1, vy / 400));
            fTarget = (FLIGHT_TILT + fDive) * Math.min(1, Math.hypot(vx, vy) / FULL_TILT_SPEED);
        }
        // Segue in fretta volo e pendio, in aria si raddrizza con calma.
        boolean bEasing = !c.bTouched && fTarget < Math.abs(c.fTilt);
        double w = bEasing ? RISE_STIFFNESS : FLIGHT_STIFFNESS;
        double fDamping = bEasing ? RISE_DAMPING : FLIGHT_DAMPING;
        c.fTiltSpeed += (w * w * (fTarget - c.fTilt) - 2 * fDamping * w * c.fTiltSpeed) * fDt;
        c.fTilt += c.fTiltSpeed * fDt;
    }

    /** A terra dopo un volo: si raccoglie raddrizzandosi, poi si alza in piedi. */
    private static void rise(CharacterComponent c, double fRiseTime, double fDt) {
        if (!c.bRising) {
            if (c.fTilt == 0) return;
            c.bRising = true;
            c.fRise = 0;
            c.fRiseFrom = Math.IEEEremainder(c.fTilt, 360);
            c.fRiseSlope = c.bTouched ? c.fLieSlope : 0;
            double fPart = c.bTouched ? 1 : Math.max(MIN_RISE_PART, Math.min(1, Math.abs(c.fRiseFrom) / LYING_TILT));
            c.fRiseDuration = fRiseTime * fPart;
        }
        c.fRise = Math.min(1, c.fRise + fDt / c.fRiseDuration);
        c.fTilt = c.fRiseFrom * (1 - roll(c));
        c.fTiltSpeed = 0;
        if (c.fRise >= 1) {
            c.bRising = false;
            c.bTouched = false;
            c.fTilt = 0;
        }
    }

    private static double smooth(double u) {
        double k = Math.max(0, Math.min(1, u));
        return k * k * (3 - 2 * k);
    }
}
