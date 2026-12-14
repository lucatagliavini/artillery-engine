package states;

import core.Settings;
import core.debug.DebugOverlay;
import core.log.Log;
import core.log.LogCategory;
import ecs.World;
import graphics.renderer2d.Camera2D;
import graphics.renderer2d.Renderer2D;
import graphics.renderer2d.Viewport;
import inputs.GameAction;
import javafx.scene.input.KeyCode;
import math.Vector2D;

import java.util.List;
import java.util.Locale;

/**************************************************************************
 * Stato della partita. In M0 contiene solo una scena di prova per
 * verificare risoluzione virtuale, scaling FIT e mouse:
 * griglia mondo, bordo dell'area virtuale, marcatore sotto il cursore
 * e overlay di debug (F3).
 */
public class MatchState extends GameState {

    public static final String STATE_NAME = "MATCH_STATE";

    private static final int BACKGROUND_COLOR = 0xFF1A1A2E;
    private static final double GRID_STEP = 64.0;

    protected Renderer2D mRenderer;
    protected Camera2D mCamera;
    protected World mWorld;
    protected DebugOverlay mDebugOverlay;
    protected GameAction mToggleOverlay;


    public MatchState() {
        super(STATE_NAME);
    }

    @Override
    public void onInitialize() {
        Log.info(LogCategory.MATCH, "Stato " + this.getName() + " - inizializzazione");
        this.setPhase(StatePhase.INITIALIZING);
        this.onLoading();
        this.setPhase(StatePhase.INITIALIZED);
        Log.info(LogCategory.MATCH, "Stato " + this.getName() + " - pronto");
    }

    @Override
    public void onLoading() {
        this.setPhase(StatePhase.LOADING);
        Viewport mViewport = this.mGameWindow.getViewport();
        this.mRenderer = new Renderer2D(this.mGameCanvas.getGraphicsContext(), mViewport);
        // Camera centrata sull'area virtuale: all'avvio mondo == coordinate virtuali.
        this.mCamera = new Camera2D(mViewport.getVirtualWidth() / 2.0, mViewport.getVirtualHeight() / 2.0, 1.0);
        this.mWorld = new World();
        this.mDebugOverlay = new DebugOverlay(Settings.get().debugOverlay());
        this.mToggleOverlay = this.mKeyInput.createKeyBinding("TOGGLE_DEBUG_OVERLAY", KeyCode.F3);
        this.setPhase(StatePhase.LOADED);
        Log.info(LogCategory.MATCH, "Scena di prova M0 caricata");
    }

    @Override
    public void onHandleInputs(double fDeltaTime) {
        if (this.mToggleOverlay.isJustPressed()) {
            this.mDebugOverlay.toggle();
            Log.debug(LogCategory.INPUT, "Overlay di debug " + (this.mDebugOverlay.isVisible() ? "visibile" : "nascosto"));
        }
    }

    @Override
    public void onUpdate(double fDeltaTime) {
        this.mWorld.update(fDeltaTime);
    }

    @Override
    public void onRender(double fAlpha) {
        Viewport mViewport = this.mRenderer.getViewport();
        double fVw = mViewport.getVirtualWidth();
        double fVh = mViewport.getVirtualHeight();
        Vector2D vMouseWorld = this.mMouseInput.getWorldPosition(this.mCamera);

        this.mRenderer.begin(BACKGROUND_COLOR);
        try {

            // --- Mondo ---
            this.mRenderer.pushCamera(this.mCamera);
                this.drawGrid(fVw, fVh);
                this.mWorld.render(fAlpha);
                this.mRenderer.setFillColor(0xFFE74C3C);
                this.mRenderer.fillCircle(vMouseWorld.getX(), vMouseWorld.getY(), 6);
            this.mRenderer.popCamera();

            // --- Schermo (coordinate virtuali) ---
            this.mRenderer.setStrokeColor(0xFFFFD54A);
            this.mRenderer.setStrokeWidth(2.0);
            this.mRenderer.strokeRect(1, 1, fVw - 2, fVh - 2);
            this.mRenderer.setFillColor(0xFFFFFFFF);
            this.mRenderer.setFont("Arial", 14);
            this.mRenderer.drawText("M0 - scena di prova (F3 overlay, F11 fullscreen)", 16, 24);

            this.mDebugOverlay.draw(this.mRenderer, this.debugLines(mViewport, vMouseWorld));
        } finally {
            this.mRenderer.end();
        }
    }

    private void drawGrid(double fVw, double fVh) {
        this.mRenderer.setStrokeColor(0xFF2E3A5A);
        this.mRenderer.setStrokeWidth(1.0);
        for (double fX = 0; fX <= fVw; fX += GRID_STEP) {
            this.mRenderer.drawLine(fX, 0, fX, fVh);
        }
        for (double fY = 0; fY <= fVh; fY += GRID_STEP) {
            this.mRenderer.drawLine(0, fY, fVw, fY);
        }
    }

    private List<String> debugLines(Viewport mViewport, Vector2D vMouseWorld) {
        Vector2D vWindow = this.mMouseInput.getWindowPosition();
        Vector2D vVirtual = this.mMouseInput.getMousePosition();
        return List.of(
                "FPS            " + this.mGameContainer.getGameLoop().getMeasuredFps(),
                "UPS            " + this.mGameContainer.getGameLoop().getMeasuredUps(),
                "entity         " + this.mWorld.getEntityCount(),
                fmt("mouse finestra", vWindow),
                fmt("mouse virtuale", vVirtual),
                fmt("mouse mondo   ", vMouseWorld),
                String.format(Locale.ROOT, "scala viewport %.4f", mViewport.getScale()));
    }

    private static String fmt(String mLabel, Vector2D vPos) {
        return String.format(Locale.ROOT, "%s %.1f, %.1f", mLabel, vPos.getX(), vPos.getY());
    }
}
