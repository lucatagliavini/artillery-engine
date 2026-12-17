package game.character;

import ecs.components.CharacterComponent;
import ecs.components.CharacterComponent.State;

/**********************************************************************************************
 * Capriole di chi e' sbalzato. Il corpo e' un solo pezzo rigido tirato da una molla smorzata verso l'assetto giusto:
 * inclinato nel primo volo, poi steso. A ogni urto forte l'assetto avanza di mezzo giro nel verso del moto, quindi si
 * alternano schiena e pancia; a terra la molla lo rimette in piedi. Cambia solo il disegno, non la traiettoria.
 */
final class Tumble {

    /** Assetto del primo volo e quanto cambia tra salita e discesa (gradi). */
    private static final double FLIGHT_TILT = 62.0, FLIGHT_DIVE = 14.0;
    private static final double LYING_TILT = 90.0;
    /** Velocita' d'urto oltre cui il corpo si gira (px/s). */
    private static final double FLIP_SPEED = 80.0;
    /** Pendenza massima che il corpo steso asseconda (gradi). */
    private static final double MAX_SLOPE = 50.0;
    /** Molla: prontezza (rad/s) in volo e nel rialzarsi, smorzamento (1 = nessuna oscillazione). */
    private static final double FLIGHT_STIFFNESS = 13.0, RISE_STIFFNESS = 10.0, FLIGHT_DAMPING = 0.75, RISE_DAMPING = 1.0;
    /** Tempo per distendersi quando tocca terra (s). */
    private static final double LIE_TIME = 0.12;

    private Tumble() {
    }

    /** Inizio di un volo; nFacing e' il nuovo verso in cui guarda. */
    static void start(CharacterComponent c, int nFacing) {
        // Specchiando la figura si specchia anche l'angolo: a schermo non si muove nulla.
        double f = Math.IEEEremainder(c.fTilt, 360);
        c.fTilt = nFacing == c.nFacing ? f : -f;
        if (nFacing != c.nFacing) c.fTiltSpeed = -c.fTiltSpeed;
        c.nFacing = nFacing;
        c.bTouched = false;
        c.nHalfTurns = 0;
    }

    /** Urto col terreno di normale (nx, ny); vx e' la velocita' dopo il rimbalzo. */
    static void impact(CharacterComponent c, double nx, double ny, double fSpeed, double vx) {
        boolean bFloor = ny < -0.5;
        if (bFloor) {
            double fSlope = Math.toDegrees(Math.atan2(nx, -ny)) * c.nFacing;
            c.fLieSlope = Math.max(-MAX_SLOPE, Math.min(MAX_SLOPE, fSlope));
        }
        // Un altro mezzo giro solo a giro quasi finito, altrimenti urti ravvicinati lo farebbero frullare.
        boolean bReady = Math.abs(target(c, 0) - c.fTilt) < 100;
        if (fSpeed > FLIP_SPEED && bReady) c.nHalfTurns += vx * c.nFacing < 0 ? -1 : 1;
        if (bFloor || fSpeed > FLIP_SPEED) c.bTouched = true;
    }

    static void update(CharacterComponent c, double vy, boolean bContact, double fDt) {
        boolean bFlying = c.state == State.BLOWN;
        double fLie = bFlying && bContact ? 1 : 0;
        c.fLying += Math.max(-fDt / LIE_TIME, Math.min(fDt / LIE_TIME, fLie - c.fLying));
        if (!bFlying) {
            if (c.fTilt == 0) return;
            c.fTilt = Math.IEEEremainder(c.fTilt, 360);
            if (Math.abs(c.fTilt) < 1 && Math.abs(c.fTiltSpeed) < 20) {
                c.fTilt = 0;
                c.fTiltSpeed = 0;
                return;
            }
        }
        double fTarget = bFlying ? target(c, vy) : 0;
        double w = bFlying ? FLIGHT_STIFFNESS : RISE_STIFFNESS;
        double fDamping = bFlying ? FLIGHT_DAMPING : RISE_DAMPING;
        c.fTiltSpeed += (w * w * (fTarget - c.fTilt) - 2 * fDamping * w * c.fTiltSpeed) * fDt;
        c.fTilt += c.fTiltSpeed * fDt;
    }

    private static double target(CharacterComponent c, double vy) {
        if (!c.bTouched) return FLIGHT_TILT + FLIGHT_DIVE * Math.max(-1, Math.min(1, vy / 400));
        return LYING_TILT + 180 * c.nHalfTurns + c.fLieSlope;
    }
}
