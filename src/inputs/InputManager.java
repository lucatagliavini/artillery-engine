package inputs;

import core.GameWindow;
import javafx.scene.Scene;

public class InputManager {

    // Scena PARENT:
    protected GameWindow mGameWindow;
    protected Scene mParent;

    // Gestiamo input da KEYBOARD e da MOUSE:
    protected KeyInput mKeyInput;
    protected MouseInput mMouseInput;

    /** Costuisco l'InputManager. */
    public InputManager(GameWindow mGameWindow) {
        this.mGameWindow = mGameWindow;
        this.mParent = this.mGameWindow.getGameScene();
        this.mKeyInput = new KeyInput(this.mParent);
        this.mMouseInput = new MouseInput(this.mParent, this.mGameWindow.getViewport());
    }

    /** Gestione degli update. */
    public void onUpdate(double timeStep) {
        this.mKeyInput.onUpdate(timeStep);
        this.mMouseInput.onUpdate(timeStep);
    }

    /** Rilascia tasti e pulsanti: da chiamare quando la finestra perde il focus. */
    public void releaseAll() {
        this.mKeyInput.releaseAll();
        this.mMouseInput.releaseAll();
    }

    /** Restituisco l'input manager della KEYBOARD. */
    public KeyInput getKeyInput() {
        return this.mKeyInput;
    }

    /** Restituisco l'input manager del MOUSE. */
    public MouseInput getMouseInput() {
        return this.mMouseInput;
    }
}
