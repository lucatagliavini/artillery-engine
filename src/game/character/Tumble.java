package game.character;

import animation.Animation;
import ecs.World;
import ecs.components.CharacterComponent;
import ecs.components.CharacterComponent.State;

import java.util.function.Function;

/**********************************************************************************************
 * Assetto di chi e' sbalzato. Il corpo e' un solo pezzo rigido tirato da una molla smorzata: nel primo volo si
 * inclina nel verso del volo tanto piu' quanto va veloce: a testa avanti se colpito alle spalle, sulla schiena se di
 * fronte. Toccato il suolo si distende lungo il pendio, sempre a pancia sotto (da sulla schiena rotola sul fianco), e
 * ci scivola sopra; fermo si rimette in piedi con calma. Niente capriole agli urti (provate e scartate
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
    /** Passaggio dalla posa in cui si e' fermato all'animazione del rialzarsi: tempo (s), e al massimo questa parte della durata. */
    private static final double ENTRY_TIME = 0.15, ENTRY_PART = 0.2;
    /** Chi striscia via senza staccarsi da terra dopo questo tempo e' comunque sul suolo (s). */
    private static final double SKID_TIME = 0.15;
    /** Tempo per distendere braccia e gambe a contatto col suolo (s). */
    private static final double LIE_TIME = 0.12;

    /** Oltre questa inclinazione (gradi) un nuovo colpo non cambia verso al corpo: farebbe mezzo giro. */
    private static final double KEEP_TILT = 45.0;
    /** Rotola a pancia sotto quando manca meno di questo (gradi) a essere steso: visto di lato, si gira solo la pancia. */
    private static final double ROLL_NEAR = 25.0;
    /** E mai prima di questa inclinazione (gradi): chi striscia su un pendio ripido mentre vola via non deve girarsi in aria. */
    private static final double ROLL_TILT = 55.0;

    private Tumble() {
    }

    /** Inizio di un volo a velocita' orizzontale vx: chi va nel verso opposto a quello in cui guarda vola all'indietro. */
    static void start(CharacterComponent c, double vx) {
        c.bBackward = Math.abs(c.fTilt) > KEEP_TILT ? c.fTilt < 0 : vx * c.nFacing < 0;
        c.bTouched = false;
        c.bLifted = false;
        c.bRising = false;
    }

    /** Da sulla schiena a pancia sotto, girando attorno all'asse del corpo: a schermo testa e piedi restano dove sono. */
    static void roll(CharacterComponent c) {
        c.nFacing = -c.nFacing;
        c.fTilt = -c.fTilt;
        c.fTiltSpeed = -c.fTiltSpeed;
        c.fLastSpin = -c.fLastSpin;
        c.fLieSlope = -c.fLieSlope;
        c.bBackward = false;
        LimbInertia.mirror(c);
    }

    /** Quanto ha lasciato la posa in cui si e' fermato, da 0 a 1: poi vale solo l'animazione. */
    public static double entry(CharacterComponent c) {
        double fDuration = c.mRise.duration();
        return smooth(c.fRise * fDuration / Math.min(ENTRY_TIME, ENTRY_PART * fDuration));
    }

    /**
     * @param bContact a contatto col terreno in questo step
     * @param nx normale del terreno nell'ultimo contatto (verso l'esterno), con ny
     * @param mRise sceglie l'animazione quando comincia a rialzarsi
     */
    public static void update(CharacterComponent c, double vx, double vy, boolean bContact, double nx, double ny,
                              Function<CharacterComponent, Animation> mRise, double fDt) {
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
        if (c.bBackward && bOnFloor && c.fTilt < Math.min(-ROLL_TILT, -LYING_TILT + c.fLieSlope + ROLL_NEAR)) roll(c);
        // Fermatosi prima di stendersi: rotola se e' gia' ben inclinato, altrimenti si raddrizza e basta.
        if (c.bBackward && !bFlying) {
            if (c.fTilt < -ROLL_NEAR) roll(c);
            c.bBackward = false;
        }
        // Fermo: le braccia e le gambe distese restano tali, la sequenza del rialzarsi parte da li'.
        boolean bLying = !c.bBackward && (bOnFloor || (!bFlying && c.bTouched));
        c.fLying += Math.max(-fDt / LIE_TIME, Math.min(fDt / LIE_TIME, (bLying ? 1 : 0) - c.fLying));
        if (!bFlying) {
            rise(c, mRise, fDt);
            return;
        }
        double fTarget = 0;
        if (c.bTouched) {
            fTarget = (c.bBackward ? -LYING_TILT : LYING_TILT) + c.fLieSlope;
        } else {
            double fDive = FLIGHT_DIVE * Math.max(-1, Math.min(1, vy / 400));
            fTarget = (FLIGHT_TILT + fDive) * Math.min(1, Math.hypot(vx, vy) / FULL_TILT_SPEED);
            if (c.bBackward) fTarget = -fTarget;
        }
        // Segue in fretta volo e pendio, in aria si raddrizza con calma.
        boolean bEasing = !c.bTouched && Math.abs(fTarget) < Math.abs(c.fTilt);
        double w = bEasing ? RISE_STIFFNESS : FLIGHT_STIFFNESS;
        double fDamping = bEasing ? RISE_DAMPING : FLIGHT_DAMPING;
        c.fTiltSpeed += (w * w * (fTarget - c.fTilt) - 2 * fDamping * w * c.fTiltSpeed) * fDt;
        c.fTilt += c.fTiltSpeed * fDt;
    }

    /** A terra dopo un volo: si rialza come dice l'animazione scelta. */
    private static void rise(CharacterComponent c, Function<CharacterComponent, Animation> mRise, double fDt) {
        if (!c.bRising) {
            if (c.fTilt == 0) return;
            c.mRise = mRise.apply(c);
            c.bRising = true;
            c.fRise = 0;
            c.fRiseFrom = Math.IEEEremainder(c.fTilt, 360);
            c.fRiseSlope = c.bTouched ? c.fLieSlope : 0;
        }
        c.fRise = Math.min(1, c.fRise + fDt / c.mRise.duration());
        c.fTilt = c.fRiseFrom + (c.mRise.turnAt(c.fRise, c.fRiseSlope) - c.fRiseFrom) * entry(c);
        c.fTiltSpeed = 0;
        if (c.fRise >= 1) {
            c.bRising = false;
            c.bTouched = false;
            c.mLimbs = null;
            c.fTilt = 0;
        }
    }

    /** Qualcuno si sta ancora rialzando. */
    public static boolean anyRising(World w) {
        boolean[] bFound = {false};
        w.each(CharacterComponent.class, (e, c) -> bFound[0] |= c.bRising);
        return bFound[0];
    }

    private static double smooth(double u) {
        double k = Math.max(0, Math.min(1, u));
        return k * k * (3 - 2 * k);
    }
}
