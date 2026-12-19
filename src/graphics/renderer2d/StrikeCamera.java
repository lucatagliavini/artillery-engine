package graphics.renderer2d;

/** Scelta del punto di un'incursione: la camera si allontana fino a mostrare tutta la mappa, poi torna allo zoom di prima. */
public final class StrikeCamera {

    private final CameraController mCamera;
    private boolean bChoosing = false;
    private double fZoomBefore;


    public StrikeCamera(CameraController mCamera) {
        this.mCamera = mCamera;
    }

    /**
     * Da chiamare a ogni step.
     * @param bNow si sta scegliendo il punto
     * @return true nello step in cui la scelta finisce: la camera va riportata dove serve
     */
    public boolean update(boolean bNow) {
        if (bNow == this.bChoosing) return false;
        this.bChoosing = bNow;
        if (bNow) {
            this.fZoomBefore = this.mCamera.targetZoom();
            this.mCamera.setTargetZoom(this.mCamera.minZoom());
        } else {
            this.mCamera.setTargetZoom(this.fZoomBefore);
        }
        return !bNow;
    }
}
