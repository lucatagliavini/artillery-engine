package graphics.renderer2d;

import math.MathUtils;
import math.Vector2D;

import java.util.List;

/**********************************************************************************************
 * Presentazione della partita: la squadra che comincia da vicino, poi la mappa da un lato all'altro partendo dal piu'
 * vicino, infine chi gioca per primo. Muove l'obiettivo del CameraController, che ammorbidisce i passaggi.
 */
public final class IntroCamera {

    private static final double TEAM_ZOOM = 1.5, TEAM_TIME = 1.5, TOUR_TIME = 3.5, RETURN_TIME = 0.8;
    /** Bordo libero attorno alla squadra (px virtuali): in alto ci sta la figura intera. */
    private static final double MARGIN = 100;
    /** Sosta a ogni lato della mappa: la camera, che insegue in ritardo, fa in tempo ad arrivarci (s). */
    private static final double EDGE_PAUSE = 0.25;
    /** Parte del ritorno in cui l'obiettivo si muove; nel resto la camera lo raggiunge (s). */
    private static final double RETURN_MOVE = 0.5;

    private final CameraController mCamera;
    private final Vector2D vActive;
    private final Vector2D vTeam;
    private final double fTeamZoom;
    /** x dei due lati, nell'ordine in cui si toccano, e tempo per raggiungerli. */
    private final double fNear;
    private final double fFar;
    private final double fNearTime;
    private final double fFarTime;
    private double fTime = 0.0;
    private boolean bSkipped = false;


    /**
     * @param lTeam posizioni della squadra che comincia (almeno una)
     * @param vActive posizione di chi gioca per primo
     * @param fViewW larghezza della vista (px virtuali), con fViewH
     */
    public IntroCamera(CameraController mCamera, List<Vector2D> lTeam, Vector2D vActive, double fMapWidth, double fViewW, double fViewH) {
        this.mCamera = mCamera;
        this.vActive = vActive.copy();
        double fLeft = lTeam.stream().mapToDouble(Vector2D::getX).min().orElseThrow(), fRight = lTeam.stream().mapToDouble(Vector2D::getX).max().orElseThrow();
        double fTop = lTeam.stream().mapToDouble(Vector2D::getY).min().orElseThrow(), fBottom = lTeam.stream().mapToDouble(Vector2D::getY).max().orElseThrow();
        this.vTeam = new Vector2D((fLeft + fRight) / 2, (fTop + fBottom) / 2);
        // Se da vicino non ci stanno tutti ci si allarga.
        this.fTeamZoom = Math.min(TEAM_ZOOM, Math.min((fViewW - 2 * MARGIN) / Math.max(1, fRight - fLeft), (fViewH - 2 * MARGIN) / Math.max(1, fBottom - fTop)));
        double fFirst = Math.min(fViewW, fMapWidth) / 2, fLast = fMapWidth - fFirst, fStart = MathUtils.clamp(this.vTeam.getX(), fFirst, fLast);
        boolean bLeftFirst = fStart - fFirst <= fLast - fStart;
        this.fNear = bLeftFirst ? fFirst : fLast;
        this.fFar = bLeftFirst ? fLast : fFirst;
        // Stessa velocita' nei due tratti.
        double fToNear = Math.abs(fStart - this.fNear), fWhole = Math.max(1, fToNear + fLast - fFirst), fMoving = TOUR_TIME - 2 * EDGE_PAUSE;
        this.fNearTime = fMoving * fToNear / fWhole;
        this.fFarTime = fMoving - this.fNearTime;
    }

    /** Da chiamare a ogni step, prima di CameraController.update; true quando ha finito. */
    public boolean step(double dt) {
        this.fTime += dt;
        double t = this.fTime - TEAM_TIME;
        if (this.bSkipped || t >= TOUR_TIME + RETURN_TIME) {
            this.mCamera.setTargetZoom(1);
            this.mCamera.moveTo(this.vActive.getX(), this.vActive.getY());
            return true;
        }
        if (t < 0) {
            this.mCamera.setTargetZoom(this.fTeamZoom);
            this.mCamera.moveTo(this.vTeam.getX(), this.vTeam.getY());
            return false;
        }
        this.mCamera.setTargetZoom(1);
        double fFarStart = this.fNearTime + EDGE_PAUSE;
        if (t < fFarStart) {
            this.mCamera.moveTo(between(this.vTeam.getX(), this.fNear, t, this.fNearTime), this.vTeam.getY());
        } else if (t < TOUR_TIME) {
            this.mCamera.moveTo(between(this.fNear, this.fFar, t - fFarStart, this.fFarTime), this.vTeam.getY());
        } else {
            double u = t - TOUR_TIME;
            this.mCamera.moveTo(between(this.fFar, this.vActive.getX(), u, RETURN_MOVE), between(this.vTeam.getY(), this.vActive.getY(), u, RETURN_MOVE));
        }
        return false;
    }

    /** Finisce al prossimo step. */
    public void skip() {
        this.bSkipped = true;
    }

    /** Da a verso b, partendo e arrivando piano; oltre fDuration resta in b. */
    private static double between(double a, double b, double t, double fDuration) {
        double k = fDuration <= 0 ? 1 : MathUtils.clamp(t / fDuration, 0, 1);
        return a + (b - a) * k * k * (3 - 2 * k);
    }
}
