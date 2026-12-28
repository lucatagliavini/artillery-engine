package graphics.renderer2d;

import math.Vector2D;

/** Colpo lanciato: la camera lo segue in volo e resta dove e' esploso. Spostarla a mano lascia andare quel colpo, non i successivi. */
public final class ShotCamera {

    private final CameraController mCamera;
    /** Il colpo in volo non va seguito: la camera la muove il giocatore. */
    private boolean bReleased = false;


    public ShotCamera(CameraController mCamera) {
        this.mCamera = mCamera;
    }

    /**
     * Da chiamare a ogni step.
     * @param vShot posizione del colpo in volo; null se non ce n'e'
     */
    public void update(Vector2D vShot) {
        if (vShot == null) this.bReleased = false;
        else if (!this.bReleased) this.mCamera.moveTo(vShot.getX(), vShot.getY());
    }

    /** La camera e' stata spostata a mano. */
    public void release() {
        this.bReleased = true;
    }
}
