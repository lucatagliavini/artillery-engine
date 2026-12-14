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
        this.mMouseDragStart = new Vector2D();
        this.mMouseDeltaMove = new Vector2D();
        // Stato del cursore:
        this.isDragging = false;
        this.hasMoved = false;
        this.hasScrolled = false;
        this.mScrollDelta = 0.0;
        // Scene null = uso headless (test): gli eventi arrivano dai metodi onPointer*.
        if (this.mParent != null) this.registerListeners();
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

    /** Evento JavaFX: pressione di un pulsante. */
    private void onMousePressed(MouseEvent mouseEvent) {
        this.onPointerPressed(mouseEvent.getButton(), mouseEvent.getSceneX(), mouseEvent.getSceneY());
    }

    /** Evento JavaFX: rilascio di un pulsante. */
    private void onMouseReleased(MouseEvent mouseEvent) {
        this.onPointerReleased(mouseEvent.getButton(), mouseEvent.getSceneX(), mouseEvent.getSceneY());
    }

    /** Evento JavaFX: movimento/drag. */
    private void onMouseMoved(MouseEvent mouseEvent) {
        this.onPointerMoved(mouseEvent.getSceneX(), mouseEvent.getSceneY());
    }

    /** Pressione di un pulsante in coordinate finestra (anche la posizione viene aggiornata). */
    public void onPointerPressed(MouseButton mButton, double fSceneX, double fSceneY) {
        this.onPointerMoved(fSceneX, fSceneY);
        // Drag INIZIO:
        if (!this.isDragging && this.mDragButton == mButton) {
            this.isDragging = true;
            this.mMouseDragStart.set( this.getMousePosition() );
        }
        GameAction mGameAction = mMouseButtons.get(mButton);
        if (mGameAction == null) return;
        mGameAction.onPressed();
    }

    /** Rilascio di un pulsante in coordinate finestra. */
    public void onPointerReleased(MouseButton mButton, double fSceneX, double fSceneY) {
        this.onPointerMoved(fSceneX, fSceneY);
        // Drag FINE:
        if (this.isDragging && this.mDragButton == mButton ) {
            this.isDragging = false;
        }
        GameAction mGameAction = mMouseButtons.get(mButton);
        if (mGameAction == null) return;
        mGameAction.onReleased();
    }

    /** Movimento del puntatore in coordinate finestra. */
    public void onPointerMoved(double fSceneX, double fSceneY) {
        Vector2D vBefore = this.getMousePosition();
        this.mMouseRawPosition.set( fSceneX, fSceneY );
        Vector2D vAfter = this.getMousePosition();
        // Delta in coordinate virtuali, sommato su tutti gli eventi del tick (azzerato in onUpdate):
        this.mMouseDeltaMove.set(
                this.mMouseDeltaMove.getX() + vAfter.getX() - vBefore.getX(),
                this.mMouseDeltaMove.getY() + vAfter.getY() - vBefore.getY() );
        this.hasMoved = true;
    }

    /** Rilascia tutti i pulsanti (es. perdita del focus della finestra). */
    public void releaseAll() {
        for (GameAction mGameAction : this.mMouseButtons.values()) {
            mGameAction.reset();
        }
        this.isDragging = false;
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

    /** Posizione del mouse in coordinate VIRTUALI, calcolata con il viewport corrente
     * (resta corretta anche dopo resize/F11 senza movimento del mouse). */
    public Vector2D getMousePosition() {
        return this.mViewport.windowToVirtual(this.mMouseRawPosition.getX(), this.mMouseRawPosition.getY());
    }

    /** Posizione del mouse in coordinate della finestra (pixel reali). */
    public Vector2D getWindowPosition() {
        return this.mMouseRawPosition.copy();
    }

    /** Posizione del mouse in coordinate MONDO secondo la camera data. */
    public Vector2D getWorldPosition(Camera2D mCamera) {
        Vector2D vVirtual = this.getMousePosition();
        return mCamera.screenToWorld(vVirtual.getX(), vVirtual.getY(),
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
        Vector2D mDragVector = Vector2D.sub(this.getMousePosition(), this.mMouseDragStart);
        return mDragVector.length();
    }
}
