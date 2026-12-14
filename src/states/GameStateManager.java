package states;

import core.log.Log;
import core.log.LogCategory;

import core.GameCanvas;
import core.GameContainer;
import core.GameWindow;

import java.util.HashMap;
import java.util.Map;

public class GameStateManager {

    // Riferimento al GameContainer principale:
    protected final GameContainer mGameContainer;
    protected final GameWindow mGameWindow;
    protected final GameCanvas mGameCanvas;

    // Mappa di tutti gli stati possibili:
    protected final Map<String, GameState> mStateMap;

    // Gestiamo stato corrente e next:
    protected GameState mCurrentState;
    protected GameState mNextState;

    // Transizione in corso:
    protected boolean isTransitioning;


    /** Costruttore della classe: */
    public GameStateManager(GameContainer gameContainer) {
        this.mGameContainer = gameContainer;
        this.mGameWindow = this.mGameContainer.getGameWindow();
        this.mGameCanvas = this.mGameWindow.getGameCanvas();
        // Inizializziamo la mappa:
        this.mStateMap = new HashMap<String, GameState>();
        this.mCurrentState = null;
        this.mNextState = null;
        this.isTransitioning = false;
    }

    /** Aggiungiamo uno state all'attuale game state manager. */
    public void addGameState(GameState mGameState) {
        String mStateName = mGameState.getName();
        if ( this.mStateMap.containsKey(mStateName) ) {
            Log.warn(LogCategory.CORE, "Duplicate state: " + mStateName + " overwriting!");
        }
        // Inizializzazione del GameContainer nello state:
        mGameState.setGameContainer( this.mGameContainer );
        // Integrazione nell'attuale classe:
        this.mStateMap.put(mStateName, mGameState);
        Log.info(LogCategory.CORE, "Added state " + mStateName);
    }

    /** Settiamo lo stato iniziale. */
    public void onChangeState(String mStateName) {
        GameState mRequestedState = this.mStateMap.get(mStateName);
        if (mRequestedState == null) {
            Log.error(LogCategory.CORE, "State " + mStateName + " not found!");
            return;
        }
        // Se ho lo stato attuale nullo procedo immediatamente:
        if( this.mCurrentState == null ) {
            mRequestedState.onInitialize();
            this.mCurrentState = mRequestedState;
            return;
        }
        // Procedo immediatamente a dichiarare una transizione:
        this.mNextState = mRequestedState;
        this.isTransitioning = true;
    }

    /** Metodo per gestire gli update degli states. */
    public void onUpdate(double fDeltaTime) {
        if (this.isTransitioning && this.mNextState != null) {
            this.onTransitioning();
        }
        // Update dello stato corrente:
        if (this.mCurrentState == null) return;
        this.mCurrentState.onUpdate(fDeltaTime);
        this.mCurrentState.onHandleInputs(fDeltaTime);
    }


    /** Metodo per gestire il rendering degli states. */
    public void onRender(double fAlpha) {
        if (this.mCurrentState == null) return;
        this.mCurrentState.onRender(fAlpha);
    }


    /** Eseguo la transizione. */
    private void onTransitioning() {
        // Usciamo dallo stato corrente:
        if ( this.mCurrentState != null ) {
            Log.info(LogCategory.CORE, "Exiting state: " + this.mCurrentState.getName());
            this.mCurrentState.onDispose();
        }
        // Entriamo nel nuovo stato:
        this.mCurrentState = this.mNextState;
        Log.info(LogCategory.CORE, "Entering state: " + this.mCurrentState.getName());
        this.mCurrentState.onInitialize();
        // Reset della transizione:
        this.mNextState = null;
        this.isTransitioning = false;
    }

    /** Preleviamo il current state. */
    public GameState getCurrentState() {
        return this.mCurrentState;
    }
}
