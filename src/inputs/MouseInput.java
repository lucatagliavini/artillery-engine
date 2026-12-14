package inputs;

import javafx.scene.Scene;
import javafx.scene.input.MouseButton;
import javafx.scene.input.MouseEvent;
import javafx.scene.input.ScrollEvent;
import graphics.renderer2d.Camera2D;
import graphics.renderer2d.Viewport;
import math.Vector2D;

import java.util.HashMap;
import java.util.Map;

public class MouseInput {

    // Queste sono PRE-DEFINITE:
    public static final GameAction MOUSE_BUTTON_PRIMARY     = new GameAction("MOUSE_BUTTON_PRIMARY");
    public static final GameAction MOUSE_BUTTON_SECONDARY   = new GameAction("MOUSE_BUTTON_SECONDARY");
    public static final GameAction MOUSE_BUTTON_MIDDLE      = new GameAction("MOUSE_BUTTON_MIDDLE");

    // Parent SCENE dove prendere l'input:
    protected Scene mParent;

    // Viewport per convertire finestra -> virtuale:
    protected final Viewport mViewport;

    // Pulsanti del MOUSE:
    protected final Map<MouseButton, GameAction> mMouseButtons;

    // Drag button:
    protected MouseButton mDragButton = MouseButton.PRIMARY;

    // Vettore per gestire il mouse cursor:
    protected final Vector2D mMouseRawPosition;
    protected final Vector2D mMousePosition;
    protected final Vector2D mMouseDragStart;
    protected final Vector2D mMouseDeltaMove;
    protected double mScrollDelta;

    protected boolean isDragging;
    protected boolean hasMoved;
    protected boolean hasScrolled;


    /** Supportiamo questo numero di pulsanti del mouse */
    public MouseInput(Scene mScene, Viewport mViewport) {
        this.mParent = mScene;
        this.mViewport = mViewport;
        // Supporto questo numero di pulsanti:
        this.mMouseButtons = new HashMap<>();
        this.mMouseButtons.put(MouseButton.PRIMARY, MOUSE_BUTTON_PRIMARY);
        this.mMouseButtons.put(MouseButton.SECONDARY, MOUSE_BUTTON_SECONDARY);
        this.mMouseButtons.put(MouseButton.MIDDLE, MOUSE_BUTTON_MIDDLE);
        // Posizione del mouse:
        this.mMouseRawPosition = new Vector2D();
        this.mMousePosition = new Vector2D();
        this.mMouseDragStart = new Vector2D();
        this.mMouseDeltaMove = new Vector2D();
        // Stato del cursore:
        this.isDragging = false;
        this.hasMoved = false;
        this.hasScrolled = false;
        this.mScrollDelta = 0.0;
        this.registerListeners();
    }

    /** Metodo di UPDATE */
    public void onUpdate(double timeStep) {
        for( GameAction mGameAction : mMouseButtons.values() ) {
            mGameAction.onUpdate(timeStep);
        }
        // Reset stati cursore:
        this.mMouseDeltaMove.set(0.0, 0.0);
        this.hasMoved = false;
        this.hasScrolled = false;
        this.mScrollDelta = 0.0;
    }

    /** Metodo per registrare i listeners. */
    private void registerListeners() {
        // Pressione tasti:
        this.mParent.setOnMousePressed(this::onMousePressed);
        this.mParent.setOnMouseReleased(this::onMouseReleased);
        // Movimento del mouse:
        this.mParent.setOnMouseMoved(this::onMouseMoved);
        this.mParent.setOnMouseDragged(this::onMouseMoved);
        // Scrolling:
        this.mParent.setOnScroll(this::onMouseScroll);
    }

    /** Metodo per gestire lo scrolling. */
    private void onMouseScroll(ScrollEvent scrollEvent) {
        this.mScrollDelta += scrollEvent.getDeltaY();
        this.hasScrolled = true;
    }

    /** Metodo per gestione del mouse pressed. */
    private void onMousePressed(MouseEvent mouseEvent) {
        MouseButton mButton = mouseEvent.getButton();
        // Drag INIZIO:
        if (!this.isDragging && this.mDragButton == mButton) {
            this.isDragging = true;
            // Inizio del DRAG: (Con posizione mouse convertita)
            this.mMouseDragStart.set( this.mMousePosition );
        }
        // Setto l'azioen come PRESSED:
        GameAction mGameAction = mMouseButtons.get(mButton);
        if (mGameAction == null) return;
        mGameAction.onPressed();
    }

    /** Metodo per gestione del mouse pressed. */
    private void onMouseReleased(MouseEvent mouseEvent) {
        MouseButton mButton = mouseEvent.getButton();
        // Drag FINE:
        if (this.isDragging && this.mDragButton == mButton ) {
            this.isDragging = false;
        }
        // Setto l'azione come RELEASED:
        GameAction mGameAction = mMouseButtons.get(mButton);
        if (mGameAction == null) return;
        mGameAction.onReleased();
    }

    /** Gestiamo il movimento del mouse. */
    private void onMouseMoved(MouseEvent mouseEvent) {
        double fSceneX = mouseEvent.getSceneX();
        double fSceneY = mouseEvent.getSceneY();
        // Setto la posizione:
        this.mMouseRawPosition.set( fSceneX, fSceneY );
        // Conversione finestra -> coordinate virtuali (clampate all'area di gioco):
        Vector2D mTexturePos = this.mViewport.windowToVirtual(fSceneX, fSceneY);

        // Calcoliamo il DELTA prima di aggiornare la posizione:
        Vector2D mDeltaMovement = mTexturePos.sub( this.mMousePosition );
        this.mMouseDeltaMove.set( mDeltaMovement );

        // Aggiorniamo posizione corrente:
        this.mMousePosition.set( mTexturePos );
        // Inoltre si e' mosso:
        this.hasMoved = true;
    }

    /** Verifico se il bottone e' premuto. */
    public boolean isButtonPressed(MouseButton mButton) {
        GameAction mGameAction = this.mMouseButtons.get(mButton);
        if (mGameAction == null) return false;
        return mGameAction.isPressed();
    }

    /** Verifico se il bottone e' premuto. */
    public boolean isButtonReleased(MouseButton mButton) {
        GameAction mGameAction = this.mMouseButtons.get(mButton);
        if (mGameAction == null) return false;
        return mGameAction.isReleased();
    }

    /** Verifico se il bottone e' premuto. */
    public boolean isButtonJustPressed(MouseButton mButton) {
        GameAction mGameAction = this.mMouseButtons.get(mButton);
        if (mGameAction == null) return false;
        return mGameAction.isJustPressed();
    }

    /** Verifico se il bottone e' premuto. */
    public boolean isButtonJustReleased(MouseButton mButton) {
        GameAction mGameAction = this.mMouseButtons.get(mButton);
        if (mGameAction == null) return false;
        return mGameAction.isJustReleased();
    }

    /** E' dragged ? */
    public boolean isDragging() {
        return this.isDragging;
    }

    /** Si e' mosso dall'ultimo frame ? */
    public boolean hasMoved() {
        return this.hasMoved;
    }

    /** Metodo per recuperare se il mouse ha avuto scrolling. */
    public boolean hasScrolled() {
        return this.hasScrolled;
    }

    /** Recuperiamo quanto ha scrollato il mouse. */
    public double getScrollDelta() {
        return this.mScrollDelta;
    }

    /** Metodo per settare il drag button. */
    public void setDragButton(MouseButton dragButton) {
        this.mDragButton = dragButton;
    }

    /** Metodo per prelevareil drag button. */
    public MouseButton getDragButton() {
        return this.mDragButton;
    }

    /** Posizione del mouse in coordinate VIRTUALI (risoluzione logica del gioco). */
    public Vector2D getMousePosition() {
        return this.mMousePosition.copy();
    }

    /** Posizione del mouse in coordinate della finestra (pixel reali). */
    public Vector2D getWindowPosition() {
        return this.mMouseRawPosition.copy();
    }

    /** Posizione del mouse in coordinate MONDO secondo la camera data. */
    public Vector2D getWorldPosition(Camera2D mCamera) {
        return mCamera.screenToWorld(this.mMousePosition.getX(), this.mMousePosition.getY(),
                this.mViewport.getVirtualWidth(), this.mViewport.getVirtualHeight());
    }

    /** Prelevo il movimento fatto dal mouse. */
    public Vector2D getMouseDeltaMove() {
        return this.mMouseDeltaMove.copy();
    }

    /** Prelevo il drag start del mouse. */
    public Vector2D getDragStart() {
        return this.mMouseDragStart.copy();
    }

    /** Prelevo la quantità di dragging. */
    public double getDragDistance() {
        if (!this.isDragging) return 0.0;
        Vector2D mDragVector = Vector2D.sub(this.mMousePosition, this.mMouseDragStart);
        return mDragVector.length();
    }
}
