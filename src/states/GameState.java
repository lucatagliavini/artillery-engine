package states;

import core.GameCanvas;
import core.GameContainer;
import core.GameWindow;
import inputs.InputManager;
import inputs.KeyInput;
import inputs.MouseInput;

/**************************************************************************
 * Interfaccia per rappresentare uno STATO del gioco.
 * Ogni stato gestisce una diversa "scena": menu, gameplay, pausa, ecc...
 *
 */
public abstract class GameState {

    // Enumerator del tipo di stato:
    enum StatePhase {
        NOT_INITIALIZED,
        INITIALIZING,
        INITIALIZED,
        LOADING,
        LOADED,
        RUNNING,
        DISPOSING,
        DISPOSED;
    }

    // Variabili di definizione dello stato:
    protected String mStateName;
    protected StatePhase mStatePhase;

    // Variabili di gestione:
    protected GameContainer mGameContainer;
    protected GameStateManager mGameStateManager;
    protected GameWindow mGameWindow;
    protected GameCanvas mGameCanvas;

    // Gestiamo l'input:
    protected InputManager mInputManager;
    protected KeyInput mKeyInput;
    protected MouseInput mMouseInput;


    /** Costruttore dello state. */
    public GameState(String mStateName) {
        this.mStateName = mStateName;
        this.setPhase(StatePhase.NOT_INITIALIZED);
    }

    /** Metodi per gestire lo stato attuale. */
    public void setPhase(StatePhase mStatePhase) {
        this.mStatePhase = mStatePhase;
    }

    /** Settiamo il GameContainer inizializzando tutto. */
    public void setGameContainer(GameContainer mGameContainer) {
        this.mGameContainer = mGameContainer;
        this.mGameStateManager = mGameContainer.getGameStateManager();
        // Setup degli Inputs:
        this.mInputManager = this.mGameContainer.getInputManager();
        this.mKeyInput = this.mInputManager.getKeyInput();
        this.mMouseInput = this.mInputManager.getMouseInput();
        // Canvas:
        this.mGameWindow = this.mGameContainer.getGameWindow();
        this.mGameCanvas = this.mGameWindow.getGameCanvas();
    }

    /** Se viene chiamato il seguente evento, lo stato si attiva. */
    public abstract void onInitialize();

    /** Metodo che serve per caricare le risorse. */
    public abstract void onLoading();

    /** Metodo per la gestione degli inputs. */
    public abstract void onHandleInputs(double fDeltaTime);

    /** Metodo che serve per gestire il disposing delle risorse. */
    public void onDisposing() {
        // Non obbligatorio
    }

    /** Metodo per dismettere lo stato, quando viene disattivato. */
    public void onDispose() {
        // Non obbligatorio
    }

    /** Aggiorniamo la logica dello stato.
     * @param fDeltaTime Tempo trascorso dal frame di update precedente.
     */
    public abstract void onUpdate(double fDeltaTime);

    /** Rendering dello stato.
     * @param fAlpha Interpolazione per sub-stepping (0.0, 1.0)
     */
    public abstract void onRender(double fAlpha);

    /** Restituisco l'attuale nome dello state. */
    public String getName() {
        return this.mStateName;
    }

    /** Metodo per restituire l'attuale tipologia di stato. */
    public StatePhase getPhase() {
        return this.mStatePhase;
    }

    /** Metodo per prelevare il GameStateManager. */
    public GameStateManager getGameStateManager() {
        return this.mGameStateManager;
    }
}
