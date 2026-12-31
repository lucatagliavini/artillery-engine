package game.character;

import graphics.renderer2d.Camera2D;
import inputs.GameAction;
import inputs.KeyInput;
import inputs.MouseInput;
import game.weapon.WeaponCategory;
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
    /** Tasti 1, 2, 3 (anche del tastierino), nell'ordine delle categorie. */
    private final GameAction[][] mCategories;
    private final GameAction mFire;
    private final GameAction mCtrl;
    private final GameAction mShift;
    private final GameAction mConfirm;
    /** Tasto destro premuto per guardare lontano, e non ancora rilasciato. */
    private boolean bLooking = false;
    private final WeaponInput mWeaponInput = new WeaponInput();


    public PlayerControls(KeyInput mKeys, MouseInput mMouse, Camera2D mCamera) {
        this.mMouse = mMouse;
        this.mCamera = mCamera;
        this.mLeft = bind(mKeys, "WALK_LEFT", KeyCode.A, KeyCode.LEFT);
        this.mRight = bind(mKeys, "WALK_RIGHT", KeyCode.D, KeyCode.RIGHT);
        this.mJump = bind(mKeys, "JUMP", KeyCode.W, KeyCode.UP);
        this.mCrouch = bind(mKeys, "CROUCH", KeyCode.S, KeyCode.DOWN);
        this.mCategories = new GameAction[][]{bind(mKeys, "WEAPON_CATEGORY_1", KeyCode.DIGIT1, KeyCode.NUMPAD1),
                bind(mKeys, "WEAPON_CATEGORY_2", KeyCode.DIGIT2, KeyCode.NUMPAD2),
                bind(mKeys, "WEAPON_CATEGORY_3", KeyCode.DIGIT3, KeyCode.NUMPAD3)};
        this.mFire = mKeys.createKeyBinding("FIRE", KeyCode.SPACE);
        this.mCtrl = mKeys.createKeyBinding("WEAPON_CTRL", KeyCode.CONTROL);
        this.mShift = mKeys.createKeyBinding("LOOK_OFF", KeyCode.SHIFT);
        this.mConfirm = mKeys.createKeyBinding("CONFIRM", KeyCode.ENTER);
    }

    /** Invio appena premuto. */
    public boolean readConfirm() {
        return this.mConfirm.isJustPressed();
    }

    /** Punto dello schermo (coordinate virtuali) verso cui si guarda col tasto destro tenuto; null se no. Con Maiusc non parte. */
    public Vector2D readLook() {
        if (this.mMouse.isButtonJustPressed(MouseButton.SECONDARY)) this.bLooking = !this.mShift.isPressed();
        this.bLooking &= this.mMouse.isButtonPressed(MouseButton.SECONDARY);
        return this.bLooking ? this.mMouse.getMousePosition() : null;
    }

    /** Comando del momento: si salta solo alla pressione, non tenendo premuto. */
    public CharacterCommand read() {
        boolean bJump = false;
        for (GameAction a : this.mJump) bJump |= a.isJustPressed();
        Vector2D vAim = this.mMouse.getWorldPosition(this.mCamera);
        return new CharacterCommand((isPressed(this.mRight) ? 1 : 0) - (isPressed(this.mLeft) ? 1 : 0), bJump, isPressed(this.mCrouch),
                vAim.getX(), vAim.getY());
    }

    /** Armi: spazio o click sinistro tenuti = carica e sparo, tasti 1, 2, 3 = categoria, rotella = arma. */
    public WeaponCommand readWeapon() {
        return this.mWeaponInput.step(this.mFire.isPressed(), this.mMouse.isButtonPressed(MouseButton.PRIMARY),
                this.pressedCategory(), this.mMouse.hasScrolled() ? this.mMouse.getScrollDelta() : 0, this.mCtrl.isPressed());
    }

    private WeaponCategory pressedCategory() {
        for (int i = 0; i < this.mCategories.length; i++) {
            for (GameAction a : this.mCategories[i]) if (a.isJustPressed()) return WeaponCategory.values()[i];
        }
        return null;
    }

    private static GameAction[] bind(KeyInput mKeys, String mName, KeyCode mFirst, KeyCode mSecond) {
        return new GameAction[]{mKeys.createKeyBinding(mName, mFirst), mKeys.createKeyBinding(mName, mSecond)};
    }

    private static boolean isPressed(GameAction[] mActions) {
        for (GameAction a : mActions) if (a.isPressed()) return true;
        return false;
    }
}
