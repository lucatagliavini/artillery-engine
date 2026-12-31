package graphics.renderer2d;

import core.config.CameraSettings;
import math.Vector2D;

/**********************************************************************************************
 * Controller della camera: insegue con avvicinamento esponenziale una posizione e uno zoom
 * obiettivo, e tiene la vista dentro i limiti della mappa.
 * Sull'asse in cui la vista e' piu' grande della mappa la camera resta al centro.
 * Lo zoom minimo e' quello che mostra la mappa intera.
 * (Assume angolo della camera nullo.)
 */
public final class CameraController {

    private final Camera2D mCamera;
    private final double fViewW;
    private final double fViewH;
    private final CameraSettings mSettings;

    private double fWorldW;
    private double fWorldH;
    private double fTargetX;
    private double fTargetY;
    private double fTargetZoom;
    /** Spostamento della vista dall'obiettivo (px schermo). */
    private double fLookX = 0.0;
    private double fLookY = 0.0;


    public CameraController(Camera2D mCamera, double fViewW, double fViewH, CameraSettings mSettings) {
        this.mCamera = mCamera;
        this.fViewW = fViewW;
        this.fViewH = fViewH;
        this.mSettings = mSettings;
        this.fWorldW = fViewW;
        this.fWorldH = fViewH;
        this.fTargetX = mCamera.getPosition().getX();
        this.fTargetY = mCamera.getPosition().getY();
        this.fTargetZoom = mCamera.getZoom();
    }

    public void setWorldBounds(double fWidth, double fHeight) {
        this.fWorldW = fWidth;
        this.fWorldH = fHeight;
        this.fTargetZoom = this.clampZoom(this.fTargetZoom);
    }

    /** Zoom che mostra l'intera mappa. */
    public double minZoom() {
        return Math.min(this.fViewW / this.fWorldW, this.fViewH / this.fWorldH);
    }

    public double maxZoom() {
        return Math.max(this.mSettings.zoomMax(), this.minZoom());
    }

    public void moveTo(double fX, double fY) {
        this.fTargetX = fX;
        this.fTargetY = fY;
    }

    public void setTargetZoom(double fZoom) {
        this.fTargetZoom = this.clampZoom(fZoom);
    }

    /**
     * Inquadratura iniziale della partita: centrata in x e appoggiata al fondo della mappa,
     * cosi' l'acqua e' sempre in vista (il clamp porta la camera dentro i limiti). Immediata.
     */
    public void frameBottom() {
        this.moveTo(this.fWorldW / 2.0, this.fWorldH);
        this.snap();
    }

    /** Porta subito la camera sull'obiettivo (limiti applicati). */
    public void snap() {
        this.clampTarget();
        this.mCamera.setZoom(this.fTargetZoom);
        this.mCamera.setPosition(this.fTargetX, this.fTargetY);
    }

    /** Sposta l'obiettivo di un delta in pixel schermo (trascinamento: il mondo segue il cursore). */
    public void panByScreen(double fDx, double fDy) {
        this.fTargetX -= fDx / this.fTargetZoom;
        this.fTargetY -= fDy / this.fTargetZoom;
    }

    /** Zoom per un fattore mantenendo sotto il cursore lo stesso punto di mondo (a zoom raggiunto). */
    public void zoomAtScreen(double fFactor, double fScreenX, double fScreenY) {
        if (!Double.isFinite(fFactor) || fFactor <= 0) return;
        double fOffX = fScreenX - this.fViewW / 2.0, fOffY = fScreenY - this.fViewH / 2.0;
        double fWorldX = this.fTargetX + fOffX / this.fTargetZoom;
        double fWorldY = this.fTargetY + fOffY / this.fTargetZoom;
        this.fTargetZoom = this.clampZoom(this.fTargetZoom * fFactor);
        this.fTargetX = fWorldX - fOffX / this.fTargetZoom;
        this.fTargetY = fWorldY - fOffY / this.fTargetZoom;
    }

    /**
     * Sposta la vista senza toccare l'obiettivo, che gli altri continuano a muovere; (0, 0) = nessuno sguardo.
     * @param fDx spostamento in px schermo, con fDy
     */
    public void look(double fDx, double fDy) {
        this.fLookX = fDx;
        this.fLookY = fDy;
    }

    /** Avvicina camera e zoom all'obiettivo, piu' lo sguardo, poi applica i limiti di mappa. */
    public void update(double fDt) {
        this.clampTarget();
        double fAlpha = 1.0 - Math.exp(-this.mSettings.smoothing() * fDt);
        double fZoom = this.mCamera.getZoom() + (this.fTargetZoom - this.mCamera.getZoom()) * fAlpha;
        this.mCamera.setZoom(fZoom);
        Vector2D vPos = this.mCamera.getPosition();
        // Limitato anche con lo sguardo: oltre il bordo non si accumula niente.
        double fGoalX = clampAxis(this.fTargetX + this.fLookX / this.fTargetZoom, this.fViewW, this.fTargetZoom, this.fWorldW);
        double fGoalY = clampAxis(this.fTargetY + this.fLookY / this.fTargetZoom, this.fViewH, this.fTargetZoom, this.fWorldH);
        double fX = vPos.getX() + (fGoalX - vPos.getX()) * fAlpha;
        double fY = vPos.getY() + (fGoalY - vPos.getY()) * fAlpha;
        this.mCamera.setPosition(clampAxis(fX, this.fViewW, fZoom, this.fWorldW), clampAxis(fY, this.fViewH, fZoom, this.fWorldH));
    }

    public double targetZoom() {
        return this.fTargetZoom;
    }

    public Vector2D targetPosition() {
        return new Vector2D(this.fTargetX, this.fTargetY);
    }

    // ---------------------------------------------------------------

    private double clampZoom(double fZoom) {
        if (!Double.isFinite(fZoom)) return this.fTargetZoom;
        return Math.max(this.minZoom(), Math.min(this.maxZoom(), fZoom));
    }

    private void clampTarget() {
        this.fTargetX = clampAxis(this.fTargetX, this.fViewW, this.fTargetZoom, this.fWorldW);
        this.fTargetY = clampAxis(this.fTargetY, this.fViewH, this.fTargetZoom, this.fWorldH);
    }

    /** Centro della camera su un asse: vista dentro [0, world], oppure al centro se la vista e' piu' grande. */
    private static double clampAxis(double fCenter, double fView, double fZoom, double fWorld) {
        double fHalf = fView / (2.0 * fZoom);
        if (2.0 * fHalf >= fWorld) return fWorld / 2.0;
        return Math.max(fHalf, Math.min(fWorld - fHalf, fCenter));
    }
}
