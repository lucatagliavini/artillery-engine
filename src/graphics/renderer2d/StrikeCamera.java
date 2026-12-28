package graphics.renderer2d;

import math.MathUtils;
import math.Vector2D;

import java.util.List;
import java.util.function.Supplier;

/**********************************************************************************************
 * Incursione: dalla scelta del punto alla prima bomba la camera mostra tutta la mappa; poi si stringe sul bersaglio
 * man mano che le bombe cadono, tenendole in vista, e ci resta. Muoverla a mano durante la caduta la lascia al giocatore.
 */
public final class StrikeCamera {

    private enum Phase {IDLE, CHOOSING, FALLING}

    /** Bordo libero attorno a bombe e bersaglio (px virtuali). */
    private static final double MARGIN = 60;
    /** Tempo per completare l'avvicinamento se le bombe sono esplose prima della quota del bersaglio (s). */
    private static final double FINISH_TIME = 0.3;

    private final CameraController mCamera;
    private final double fViewW;
    private final double fViewH;
    private Phase mPhase = Phase.IDLE;
    private double fZoomBefore;
    private Vector2D vFrom;
    private Vector2D vTarget;
    /** Quota di sgancio; NaN finche' non si vede una bomba. */
    private double fDropY;
    /** Avanzamento della caduta, da 0 a 1: non torna mai indietro. */
    private double fProgress;


    /** @param fViewW larghezza della vista (px virtuali), con fViewH */
    public StrikeCamera(CameraController mCamera, double fViewW, double fViewH) {
        this.mCamera = mCamera;
        this.fViewW = fViewW;
        this.fViewH = fViewH;
    }

    /**
     * Da chiamare a ogni step.
     * @param bChoosing si sta scegliendo il punto o l'aereo sta arrivando
     * @param mTarget punto dell'incursione, chiesto una volta a scelta finita; null se si e' cambiata arma
     * @param lBombs posizioni delle bombe in volo
     * @return true nello step in cui la scelta finisce senza incursione: la camera va riportata dove serve
     */
    public boolean update(boolean bChoosing, Supplier<Vector2D> mTarget, List<Vector2D> lBombs, double fDt) {
        if (bChoosing) {
            if (this.mPhase == Phase.CHOOSING) return false;
            // Una nuova scelta durante la caduta conserva lo zoom di prima di quella vecchia.
            if (this.mPhase == Phase.IDLE) this.fZoomBefore = this.mCamera.targetZoom();
            this.mPhase = Phase.CHOOSING;
            this.mCamera.setTargetZoom(this.mCamera.minZoom());
            return false;
        }
        if (this.mPhase == Phase.CHOOSING) {
            this.vTarget = mTarget.get();
            if (this.vTarget == null) {
                this.mPhase = Phase.IDLE;
                this.mCamera.setTargetZoom(this.fZoomBefore);
                return true;
            }
            this.mPhase = Phase.FALLING;
            this.vFrom = this.mCamera.targetPosition();
            this.fDropY = Double.NaN;
            this.fProgress = 0;
        }
        if (this.mPhase == Phase.FALLING) this.follow(lBombs, fDt);
        return false;
    }

    /** La camera e' stata mossa a mano: durante la caduta resta al giocatore fino all'incursione dopo. */
    public void release() {
        if (this.mPhase == Phase.FALLING) this.mPhase = Phase.IDLE;
    }

    /** Il turno e' passato, anche con l'avvicinamento a meta' (una bomba affonda a lungo): la camera va al personaggio nuovo, con lo zoom di prima. */
    public void turnPassed() {
        if (this.mPhase != Phase.FALLING) return;
        this.mPhase = Phase.IDLE;
        this.mCamera.setTargetZoom(this.fZoomBefore);
    }

    private void follow(List<Vector2D> lBombs, double fDt) {
        double fLeft = this.vTarget.getX(), fRight = fLeft, fTop = this.vTarget.getY(), fBottom = fTop, fLowest = Double.NEGATIVE_INFINITY;
        for (Vector2D v : lBombs) {
            fLeft = Math.min(fLeft, v.getX());
            fRight = Math.max(fRight, v.getX());
            fTop = Math.min(fTop, v.getY());
            fBottom = Math.max(fBottom, v.getY());
            fLowest = Math.max(fLowest, v.getY());
        }
        if (lBombs.isEmpty()) {
            this.fProgress = Math.min(1, this.fProgress + fDt / FINISH_TIME);
        } else {
            if (Double.isNaN(this.fDropY)) this.fDropY = fLowest;
            double fHeight = this.vTarget.getY() - this.fDropY;
            this.fProgress = Math.max(this.fProgress, fHeight <= 0 ? 1 : MathUtils.clamp((fLowest - this.fDropY) / fHeight, 0, 1));
        }
        double k = this.fProgress * this.fProgress * (3 - 2 * this.fProgress), fMin = this.mCamera.minZoom();
        double fZoom = fMin * Math.pow(this.fZoomBefore / fMin, k);
        fZoom = Math.min(fZoom, Math.min((this.fViewW - 2 * MARGIN) / Math.max(1, fRight - fLeft), (this.fViewH - 2 * MARGIN) / Math.max(1, fBottom - fTop)));
        double fHalfW = (this.fViewW / 2 - MARGIN) / fZoom, fHalfH = (this.fViewH / 2 - MARGIN) / fZoom;
        double x = this.vFrom.getX() + (this.vTarget.getX() - this.vFrom.getX()) * k, y = this.vFrom.getY() + (this.vTarget.getY() - this.vFrom.getY()) * k;
        this.mCamera.setTargetZoom(fZoom);
        this.mCamera.moveTo(MathUtils.clamp(x, fRight - fHalfW, fLeft + fHalfW), MathUtils.clamp(y, fBottom - fHalfH, fTop + fHalfH));
        if (lBombs.isEmpty() && this.fProgress >= 1) this.mPhase = Phase.IDLE;
    }
}
