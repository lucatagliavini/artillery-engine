package inputs;

import javafx.scene.Scene;
import javafx.scene.input.KeyCode;
import javafx.scene.input.KeyEvent;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

public class KeyInput {

    // Parent SCENE a cui bindare le INPUTS:
    protected Scene mParent;

    // Gestiamo tutte le KEYBOARD input in questa HashMap:
    protected final Map<KeyCode, List<GameAction>> mKeyBindings;


    /** Costruttore dell'input manager. */
    public KeyInput(Scene mScene) {
        this.mParent = mScene;
        this.mKeyBindings = new HashMap<>();
        this.registerListeners();
    }

    /** Metodo per gestire l'update di tutte le actions. */
    public void onUpdate(double timeStep) {
        // Per ogni Key prevista:
        for ( KeyCode mKeyCode : this.mKeyBindings.keySet() ) {
            List<GameAction> mGameActions = this.mKeyBindings.get(mKeyCode);
            // Aggiorno per tutti i binding tutte le action:
            for ( GameAction mGameAction : mGameActions ) {
                mGameAction.onUpdate(timeStep);
            }
        }
    }

    /** Metodo per registrare i listener delle key. */
    private void registerListeners() {
        this.mParent.setOnKeyPressed(this::onKeyPressed);
        this.mParent.setOnKeyReleased(this::onKeyReleased);
    }

    /** Associa una key a un'azione. */
    public GameAction createKeyBinding(String mActionName, KeyCode mKeyCode) {
        GameAction mGameAction = new GameAction(mActionName);
        List<GameAction> mGameActions = this.mKeyBindings.get(mKeyCode);
        if (mGameActions == null) {
            mGameActions = new ArrayList<>();
            this.mKeyBindings.put(mKeyCode, mGameActions);
        }
        mGameActions.add(mGameAction);
        return mGameAction;
    }

    /** Rimozione di una action. */
    public void removeGameAction(GameAction mGameAction) {
        // Rimuovo dalla lista:
        this.mKeyBindings.values().forEach(gameActions -> gameActions.remove(mGameAction));
    }

    /** Rimuove il binding di una singola key. */
    public void unbindKey(GameAction mGameAction, KeyCode mKeyCode) {
        List<GameAction> mGameActions = this.mKeyBindings.get(mKeyCode);
        if (mGameActions == null) return;
        mGameActions.remove(mGameAction);
        // Se non ho piu' action associate rimuovo tutto:
        if (mGameActions.isEmpty()) this.mKeyBindings.remove(mKeyCode);
    }

    /** Event Handler per KEY PRESSED */
    private void onKeyPressed(KeyEvent event) {
        KeyCode key = event.getCode();
        List<GameAction> mActions = this.mKeyBindings.get( key );

        // Potrei non avere action associate alla key:
        if (mActions == null) return;
        for (GameAction mAction : mActions) {
            mAction.onPressed();
        }
    }

    /** Event handler per KEY RELEASED */
    private void onKeyReleased(KeyEvent event) {
        KeyCode key = event.getCode();
        List<GameAction> mActions = this.mKeyBindings.get( key );

        // Potrei non avere action associate alla key:
        if (mActions == null) return;
        for (GameAction mAction : mActions) {
            mAction.onReleased();
        }
    }

    /** Rilascia tutte le action (es. perdita del focus della finestra). */
    public void releaseAll() {
        this.mKeyBindings.values().forEach(mActions -> mActions.forEach(GameAction::reset));
    }

    /** Metodo per cancellare tutte le actions. */
    public void unbindAll() {
        this.mKeyBindings.clear();
    }
}
