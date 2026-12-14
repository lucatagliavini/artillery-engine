package states;

import core.Settings;
import core.debug.DebugOverlay;
import core.debug.DebugScript;
import core.debug.PngWriter;
import core.log.Log;
import core.log.LogCategory;
import ecs.World;
import graphics.renderer2d.Camera2D;
import graphics.renderer2d.CameraController;
import graphics.renderer2d.Renderer2D;
import graphics.renderer2d.Viewport;
import inputs.GameAction;
import javafx.application.Platform;
import javafx.scene.canvas.Canvas;
import javafx.scene.image.PixelFormat;
import javafx.scene.image.WritableImage;
import javafx.scene.input.KeyCode;
import javafx.scene.input.MouseButton;
import math.Vector2D;
import terrain.TerrainGenerator;
import terrain.TerrainMask;
import terrain.TerrainRenderer;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Locale;
import java.util.OptionalLong;

/**************************************************************************
 * Stato della partita. In M1a: mappa procedurale distruttibile e camera
 * navigabile (frecce, trascinamento col tasto centrale, rotella = zoom sul
 * cursore). In debug: click destro scava un cratere, F5 rigenera la mappa.
 */
public class MatchState extends GameState {

    public static final String STATE_NAME = "MATCH_STATE";

    protected Renderer2D mRenderer;
    protected Camera2D mCamera;
    protected CameraController mCameraController;
    protected World mWorld;
    protected DebugOverlay mDebugOverlay;

    protected TerrainMask mMask;
    protected TerrainRenderer mTerrainRenderer;
    protected long nSeed;
    protected double fSolidPercent;

    protected GameAction mToggleOverlay;
    protected GameAction mRegenerate;
    protected GameAction mPanLeft;
    protected GameAction mPanRight;
    protected GameAction mPanUp;
    protected GameAction mPanDown;
    protected GameAction mScreenshot;

    protected DebugScript mDebugScript;
    protected String mPendingShot;
    protected double fUpdateMs;
    protected double fRenderMs;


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
        this.mCamera = new Camera2D(0, 0, 1.0);
        this.mCameraController = new CameraController(this.mCamera,
                mViewport.getVirtualWidth(), mViewport.getVirtualHeight(), Settings.camera());
        this.mWorld = new World();
        this.mDebugOverlay = new DebugOverlay(Settings.get().debugOverlay());

        this.mToggleOverlay = this.mKeyInput.createKeyBinding("TOGGLE_DEBUG_OVERLAY", KeyCode.F3);
        this.mRegenerate = this.mKeyInput.createKeyBinding("DEBUG_REGENERATE_MAP", KeyCode.F5);
        this.mPanLeft = this.mKeyInput.createKeyBinding("CAMERA_LEFT", KeyCode.LEFT);
        this.mPanRight = this.mKeyInput.createKeyBinding("CAMERA_RIGHT", KeyCode.RIGHT);
        this.mPanUp = this.mKeyInput.createKeyBinding("CAMERA_UP", KeyCode.UP);
        this.mPanDown = this.mKeyInput.createKeyBinding("CAMERA_DOWN", KeyCode.DOWN);
        this.mScreenshot = this.mKeyInput.createKeyBinding("DEBUG_SCREENSHOT", KeyCode.F12);

        String mScriptPath = System.getProperty("engine.debugScript");
        if (mScriptPath != null && !mScriptPath.isBlank()) {
            this.mDebugScript = DebugScript.load(Path.of(mScriptPath));
        }

        this.generateMap(TerrainGenerator.resolveSeed(Settings.map().seed()));
        this.setPhase(StatePhase.LOADED);
    }

    /** Genera una nuova mappa e centra la camera. */
    private void generateMap(long nNewSeed) {
        Viewport mViewport = this.mRenderer.getViewport();
        int nWidth = Settings.map().mapWidth(mViewport.getVirtualWidth());
        int nHeight = Settings.map().mapHeight(mViewport.getVirtualHeight());
        if (this.mTerrainRenderer != null) {
            this.mRenderer.invalidateTexture(this.mTerrainRenderer.texture());
        }
        this.nSeed = nNewSeed;
        this.mMask = TerrainGenerator.generate(nWidth, nHeight, nNewSeed, Settings.map());
        this.mTerrainRenderer = new TerrainRenderer(this.mMask, Settings.map());
        this.updateSolidPercent();
        this.mCameraController.setWorldBounds(nWidth, nHeight);
        this.mCameraController.setTargetZoom(1.0);
        this.mCameraController.moveTo(nWidth / 2.0, nHeight / 2.0);
        this.mCameraController.snap();
        Log.info(LogCategory.MATCH, "Mappa pronta (seed " + nNewSeed + ")");
    }

    @Override
    public void onHandleInputs(double fDeltaTime) {
        if (this.mToggleOverlay.isJustPressed()) {
            this.mDebugOverlay.toggle();
            Log.debug(LogCategory.INPUT, "Overlay di debug " + (this.mDebugOverlay.isVisible() ? "visibile" : "nascosto"));
        }

        // Camera: frecce, trascinamento col tasto centrale, rotella.
        double fPan = Settings.camera().keyPanSpeed() * fDeltaTime;
        double fKeyDx = (this.mPanRight.isPressed() ? fPan : 0) - (this.mPanLeft.isPressed() ? fPan : 0);
        double fKeyDy = (this.mPanDown.isPressed() ? fPan : 0) - (this.mPanUp.isPressed() ? fPan : 0);
        if (fKeyDx != 0 || fKeyDy != 0) this.mCameraController.panByScreen(-fKeyDx, -fKeyDy);
        if (this.mMouseInput.isButtonPressed(MouseButton.MIDDLE) && this.mMouseInput.hasMoved()) {
            Vector2D vDelta = this.mMouseInput.getMouseDeltaMove();
            this.mCameraController.panByScreen(vDelta.getX(), vDelta.getY());
        }
        if (this.mMouseInput.hasScrolled()) {
            Vector2D vMouse = this.mMouseInput.getMousePosition();
            double fFactor = Math.pow(Settings.camera().zoomStep(), this.mMouseInput.getScrollDelta() / 40.0);
            this.mCameraController.zoomAtScreen(fFactor, vMouse.getX(), vMouse.getY());
        }

        if (!Settings.get().debug()) return;
        if (this.mMouseInput.isButtonJustPressed(MouseButton.SECONDARY)) {
            Vector2D vWorld = this.mMouseInput.getWorldPosition(this.mCamera);
            this.debugCarve(vWorld.getX(), vWorld.getY(), Settings.camera().debugCarveRadius());
        }
        if (this.mScreenshot.isJustPressed()) {
            this.mPendingShot = "shot-" + System.currentTimeMillis();
        }
        if (this.mRegenerate.isJustPressed()) {
            Log.info(LogCategory.TERRAIN, "Rigenerazione della mappa (F5)");
            this.generateMap(TerrainGenerator.resolveSeed(OptionalLong.empty()));
        }
    }

    @Override
    public void onUpdate(double fDeltaTime) {
        long nStart = System.nanoTime();
        if (this.mDebugScript != null) {
            for (DebugScript.Command mCommand : this.mDebugScript.due(this.mGameContainer.getGameLoop().getGameTime())) {
                this.runDebugCommand(mCommand);
            }
        }
        this.mCameraController.update(fDeltaTime);
        this.mWorld.update(fDeltaTime);
        this.fUpdateMs = ema(this.fUpdateMs, (System.nanoTime() - nStart) / 1e6);
    }

    /** Media mobile esponenziale per i tempi mostrati nell'overlay. */
    private static double ema(double fOld, double fNew) {
        return fOld * 0.95 + fNew * 0.05;
    }

    @Override
    public void onRender(double fAlpha) {
        long nStart = System.nanoTime();
        this.mRenderer.begin(Settings.map().colorSky());
        try {
            this.mRenderer.pushCamera(this.mCamera);
                this.mTerrainRenderer.draw(this.mRenderer);
                this.mWorld.render(fAlpha);
            this.mRenderer.popCamera();

            if (this.mDebugOverlay.isVisible()) {
                this.mDebugOverlay.draw(this.mRenderer, this.debugLines());
            }
        } finally {
            this.mRenderer.end();
        }
        this.fRenderMs = ema(this.fRenderMs, (System.nanoTime() - nStart) / 1e6);
        if (this.mPendingShot != null) {
            this.saveScreenshot(this.mPendingShot);
            this.mPendingShot = null;
        }
    }

    // ---------------------------------------------------------------
    // Debug: crateri, script di comandi, screenshot
    // ---------------------------------------------------------------

    private void debugCarve(double fX, double fY, double fRadius) {
        int nRemoved = this.mMask.carveCircle(fX, fY, fRadius);
        this.updateSolidPercent();
        Log.info(LogCategory.TERRAIN, String.format(Locale.ROOT,
                "Cratere di debug in (%.1f, %.1f) raggio %.1f: %d celle rimosse", fX, fY, fRadius, nRemoved));
    }

    /** Esegue un comando dello script di debug (-Dengine.debugScript=file). */
    protected void runDebugCommand(DebugScript.Command mCommand) {
        List<String> a = mCommand.args();
        Log.info(LogCategory.CORE, "Script di debug: " + mCommand.name() + " " + String.join(" ", a));
        try {
            switch (mCommand.name()) {
                case "carve" -> this.debugCarve(Double.parseDouble(a.get(0)), Double.parseDouble(a.get(1)),
                        a.size() > 2 ? Double.parseDouble(a.get(2)) : Settings.camera().debugCarveRadius());
                case "zoom" -> this.mCameraController.setTargetZoom(Double.parseDouble(a.get(0)));
                case "move" -> this.mCameraController.moveTo(Double.parseDouble(a.get(0)), Double.parseDouble(a.get(1)));
                case "snap" -> this.mCameraController.snap();
                case "overlay" -> { if (!this.mDebugOverlay.isVisible()) this.mDebugOverlay.toggle(); }
                case "regen" -> this.generateMap(a.isEmpty()
                        ? TerrainGenerator.resolveSeed(OptionalLong.empty()) : Long.parseLong(a.get(0)));
                case "shot" -> this.mPendingShot = a.isEmpty() ? "shot-" + System.currentTimeMillis() : a.get(0);
                case "quit" -> Platform.exit();
                default -> Log.warn(LogCategory.CORE, "Comando di debug sconosciuto: " + mCommand.name());
            }
        } catch (RuntimeException e) {
            Log.warn(LogCategory.CORE, "Comando di debug non valido '" + mCommand + "': " + e);
        }
    }

    /** Salva il contenuto del canvas in logs/shots/<nome>.png. */
    private void saveScreenshot(String mName) {
        Canvas mCanvas = this.mGameCanvas.getGraphicsContext().getCanvas();
        int nW = (int) mCanvas.getWidth(), nH = (int) mCanvas.getHeight();
        if (nW <= 0 || nH <= 0) return;
        WritableImage mImage = mCanvas.snapshot(null, null);
        int[] mPixels = new int[nW * nH];
        mImage.getPixelReader().getPixels(0, 0, nW, nH, PixelFormat.getIntArgbInstance(), mPixels, 0, nW);
        Path mFile = Path.of("logs", "shots", mName + ".png");
        try {
            Files.createDirectories(mFile.getParent());
            PngWriter.write(mFile, nW, nH, mPixels);
            Log.info(LogCategory.RENDER, "Screenshot salvato: " + mFile.toAbsolutePath());
        } catch (IOException e) {
            Log.error(LogCategory.RENDER, "Screenshot non salvato '" + mFile + "': " + e);
        }
    }

    private void updateSolidPercent() {
        this.fSolidPercent = 100.0 * this.mMask.solidCount() / ((double) this.mMask.width() * this.mMask.height());
    }

    private List<String> debugLines() {
        Vector2D vMouseWorld = this.mMouseInput.getWorldPosition(this.mCamera);
        Vector2D vCam = this.mCamera.getPosition();
        byte nCell = this.mMask.get((int) Math.floor(vMouseWorld.getX()), (int) Math.floor(vMouseWorld.getY()));
        String mCell = switch (nCell) {
            case TerrainMask.DIRT -> "DIRT";
            case TerrainMask.BEDROCK -> "BEDROCK";
            default -> "EMPTY";
        };
        return List.of(
                "FPS            " + this.mGameContainer.getGameLoop().getMeasuredFps(),
                "UPS            " + this.mGameContainer.getGameLoop().getMeasuredUps(),
                String.format(Locale.ROOT, "cpu ms         update %.2f  render %.2f", this.fUpdateMs, this.fRenderMs),
                "seed           " + this.nSeed,
                String.format(Locale.ROOT, "mappa          %dx%d  solido %.1f%%", this.mMask.width(), this.mMask.height(), this.fSolidPercent),
                String.format(Locale.ROOT, "zoom           %.3f", this.mCamera.getZoom()),
                fmt("camera        ", vCam),
                fmt("mouse mondo   ", vMouseWorld),
                "cella          " + mCell);
    }

    private static String fmt(String mLabel, Vector2D vPos) {
        return String.format(Locale.ROOT, "%s %.1f, %.1f", mLabel, vPos.getX(), vPos.getY());
    }
}
