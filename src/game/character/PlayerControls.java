package game.character;

import graphics.renderer2d.Camera2D;
import inputs.GameAction;
import inputs.KeyInput;
import inputs.MouseInput;
import game.weapon.WeaponCommand;
import game.weapon.WeaponInput;
import javafx.scene.input.KeyCode;
import javafx.scene.input.MouseButton;
import math.Vector2D;

/** Tasti e mouse del giocatore tradotti in comandi per il personaggio di turno. */
public final class PlayerControls {

    private final MouseInput mMouse;
    private final Camera2D mCamera;
    private final GameAction[] mLeft;
    private final GameAction[] mRight;
    private final GameAction[] mJump;
    private final GameAction[] mCrouch;
    private final GameAction mFire;
    private final GameAction mCtrl;
    private final WeaponInput mWeaponInput = new WeaponInput();


    public PlayerControls(KeyInput mKeys, MouseInput mMouse, Camera2D mCamera) {
        this.mMouse = mMouse;
        this.mCamera = mCamera;
        this.mLeft = bind(mKeys, "WALK_LEFT", KeyCode.A, KeyCode.LEFT);
        this.mRight = bind(mKeys, "WALK_RIGHT", KeyCode.D, KeyCode.RIGHT);
        this.mJump = bind(mKeys, "JUMP", KeyCode.W, KeyCode.UP);
        this.mCrouch = bind(mKeys, "CROUCH", KeyCode.S, KeyCode.DOWN);
        this.mFire = mKeys.createKeyBinding("FIRE", KeyCode.SPACE);
        this.mCtrl = mKeys.createKeyBinding("WEAPON_CTRL", KeyCode.CONTROL);
    }

    /** Comando del momento: si salta solo alla pressione, non tenendo premuto. */
    public CharacterCommand read() {
        boolean bJump = false;
        for (GameAction a : this.mJump) bJump |= a.isJustPressed();
        Vector2D vAim = this.mMouse.getWorldPosition(this.mCamera);
        return new CharacterCommand((isPressed(this.mRight) ? 1 : 0) - (isPressed(this.mLeft) ? 1 : 0), bJump, isPressed(this.mCrouch),
                vAim.getX(), vAim.getY());
    }

    /** Armi: spazio o click sinistro tenuti = carica e sparo, click del tasto centrale = categoria, rotella = arma. */
    public WeaponCommand readWeapon() {
        Vector2D vMouse = this.mMouse.getMousePosition();
        return this.mWeaponInput.step(this.mFire.isPressed() || this.mMouse.isButtonPressed(MouseButton.PRIMARY),
                this.mMouse.isButtonPressed(MouseButton.MIDDLE), vMouse.getX(), vMouse.getY(),
                this.mMouse.hasScrolled() ? this.mMouse.getScrollDelta() : 0, this.mCtrl.isPressed());
    }

    private static GameAction[] bind(KeyInput mKeys, String mName, KeyCode mFirst, KeyCode mSecond) {
        return new GameAction[]{mKeys.createKeyBinding(mName, mFirst), mKeys.createKeyBinding(mName, mSecond)};
    }

    private static boolean isPressed(GameAction[] mActions) {
        for (GameAction a : mActions) if (a.isPressed()) return true;
        return false;
    }
}
