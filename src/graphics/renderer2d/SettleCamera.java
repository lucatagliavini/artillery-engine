package graphics.renderer2d;

import math.MathUtils;
import math.Vector2D;

import java.util.List;

/**********************************************************************************************
 * Assestamento: la camera si sposta e si allarga quanto basta per tenere in vista il punto colpito e chi vola via, senza
 * mai stringere. Al turno dopo torna lo zoom di prima. Muoverla a mano la lascia al giocatore fino ad allora.
 */
public final class SettleCamera {

    /** Bordo libero attorno a cio' che si segue (px virtuali). */
    private static final double MARGIN = 60;
    /** Anticipo su chi vola: la camera insegue in ritardo (s). */
    private static final double LEAD = 0.25;

    private final CameraController mCamera;
    private final double fViewW;
    private final double fViewH;
    private boolean bActive = false;
    private boolean bReleased = false;
    private double fZoomBefore;
    /** Ultimo zoom chiesto da qui: se l'obiettivo e' un altro, l'ha scelto il giocatore. */
    private double fZoomSet;


    /** @param fViewW larghezza della vista (px virtuali), con fViewH */
    public SettleCamera(CameraController mCamera, double fViewW, double fViewH) {
        this.mCamera = mCamera;
        this.fViewW = fViewW;
        this.fViewH = fViewH;
    }

    /**
     * Da chiamare a ogni step.
     * @param bSettling il turno e' finito e si aspetta che tutto si fermi
     * @param vHit ultimo punto colpito; null = nessuno
     * @param lFlying posizioni di chi vola via, presenti e prossime (vedi ahead)
     */
    public void update(boolean bSettling, Vector2D vHit, List<Vector2D> lFlying) {
        if (!bSettling || this.bReleased || vHit == null && lFlying.isEmpty()) return;
        if (!this.bActive) {
            this.bActive = true;
            this.fZoomBefore = this.mCamera.targetZoom();
        }
        double fLeft = Double.POSITIVE_INFINITY, fRight = Double.NEGATIVE_INFINITY, fTop = fLeft, fBottom = fRight;
        for (int i = vHit == null ? 0 : -1; i < lFlying.size(); i++) {
            Vector2D v = i < 0 ? vHit : lFlying.get(i);
            fLeft = Math.min(fLeft, v.getX());
            fRight = Math.max(fRight, v.getX());
            fTop = Math.min(fTop, v.getY());
            fBottom = Math.max(fBottom, v.getY());
        }
        double fFit = Math.min((this.fViewW - 2 * MARGIN) / Math.max(1, fRight - fLeft), (this.fViewH - 2 * MARGIN) / Math.max(1, fBottom - fTop));
        this.mCamera.setTargetZoom(Math.min(this.mCamera.targetZoom(), fFit));
        this.fZoomSet = this.mCamera.targetZoom();
        Vector2D vNow = this.mCamera.targetPosition();
        this.mCamera.moveTo(contain(vNow.getX(), fLeft, fRight, (this.fViewW / 2 - MARGIN) / this.fZoomSet),
                contain(vNow.getY(), fTop, fBottom, (this.fViewH / 2 - MARGIN) / this.fZoomSet));
    }

    /** Dove sara' tra poco un corpo che si muove: va aggiunto alla sua posizione, per non perderlo di vista. */
    public static Vector2D ahead(Vector2D vPosition, Vector2D vVelocity) {
        return new Vector2D(vPosition.getX() + vVelocity.getX() * LEAD, vPosition.getY() + vVelocity.getY() * LEAD);
    }

    /** La camera e' stata mossa a mano: se l'assestamento e' cominciato, resta al giocatore fino al turno dopo. */
    public void release() {
        this.bReleased = this.bActive;
    }

    /** Comincia un turno: torna lo zoom di prima, se nel frattempo il giocatore non ne ha scelto un altro. */
    public void turnPassed() {
        if (this.bActive && this.mCamera.targetZoom() == this.fZoomSet) this.mCamera.setTargetZoom(this.fZoomBefore);
        this.bActive = false;
        this.bReleased = false;
    }

    /** Centro della vista piu' vicino a quello attuale che contiene [fMin, fMax]; a meta' se non ci sta. */
    private static double contain(double fCenter, double fMin, double fMax, double fHalf) {
        return fMax - fMin > 2 * fHalf ? (fMin + fMax) / 2 : MathUtils.clamp(fCenter, fMax - fHalf, fMin + fHalf);
    }
}
