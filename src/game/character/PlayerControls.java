package game.character;

import graphics.renderer2d.Camera2D;
import inputs.GameAction;
import inputs.KeyInput;
import inputs.MouseInput;
import javafx.scene.input.KeyCode;
import math.Vector2D;

/** Tasti e mouse del giocatore tradotti in comandi per il personaggio di turno. */
public final class PlayerControls {

    private final MouseInput mMouse;
    private final Camera2D mCamera;
    private final GameAction[] mLeft;
    private final GameAction[] mRight;
    private final GameAction[] mJump;
    private final GameAction[] mCrouch;


    public PlayerControls(KeyInput mKeys, MouseInput mMouse, Camera2D mCamera) {
        this.mMouse = mMouse;
        this.mCamera = mCamera;
        this.mLeft = bind(mKeys, "WALK_LEFT", KeyCode.A, KeyCode.LEFT);
        this.mRight = bind(mKeys, "WALK_RIGHT", KeyCode.D, KeyCode.RIGHT);
        this.mJump = bind(mKeys, "JUMP", KeyCode.W, KeyCode.UP);
        this.mCrouch = bind(mKeys, "CROUCH", KeyCode.S, KeyCode.DOWN);
    }

    /** Comando del momento: si salta solo alla pressione, non tenendo premuto. */
    public CharacterCommand read() {
        boolean bJump = false;
        for (GameAction a : this.mJump) bJump |= a.isJustPressed();
        Vector2D vAim = this.mMouse.getWorldPosition(this.mCamera);
        return new CharacterCommand((isPressed(this.mRight) ? 1 : 0) - (isPressed(this.mLeft) ? 1 : 0), bJump, isPressed(this.mCrouch),
                vAim.getX(), vAim.getY());
    }

    private static GameAction[] bind(KeyInput mKeys, String mName, KeyCode mFirst, KeyCode mSecond) {
        return new GameAction[]{mKeys.createKeyBinding(mName, mFirst), mKeys.createKeyBinding(mName, mSecond)};
    }

    private static boolean isPressed(GameAction[] mActions) {
        for (GameAction a : mActions) if (a.isPressed()) return true;
        return false;
    }
}
