package states;

import core.Settings;
import core.debug.DebugOverlay;
import core.debug.DebugScript;
import core.config.ExplosionSettings;
import core.config.PhysicsSettings;
import core.config.TerrainMaterial;
import core.config.WaterSettings;
import core.debug.PngWriter;
import effects.ExplosionEffects;
import effects.LightMap;
import effects.LightSources;
import effects.ParticleRenderer;
import effects.ParticleSprites;
import effects.ParticleSystem;
import effects.Smolder;
import core.log.Log;
import core.log.LogCategory;
import ecs.World;
import ecs.systems.ExplosionSystem;
import ecs.systems.ExplosionSystem.Explosion;
import ecs.systems.LifetimeSystem;
import ecs.systems.MotionSystem;
import ecs.systems.PhysicsQueries;
import ecs.systems.RenderSystem;
import ecs.systems.TerrainCollisionSystem;
import ecs.systems.WaterSystem;
import game.Bodies;
import graphics.Texture;
import graphics.renderer2d.Camera2D;
import graphics.renderer2d.CameraController;
import graphics.renderer2d.CameraShake;
import graphics.renderer2d.ParallaxBackground;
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
import resources.TextureLoader;
import terrain.TerrainGenerator;
import terrain.TerrainMask;
import terrain.TerrainRenderer;
import terrain.TerrainTile;
import water.Splashes;
import water.WaterRenderer;
import water.WaterSurface;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Locale;
import java.util.OptionalLong;
import java.util.Random;

/**************************************************************************
 * Stato della partita. Mappa procedurale distruttibile, acqua dinamica
 * con particelle, corpi fisici (ECS), camera navigabile (frecce, trascinamento col tasto centrale,
 * rotella = zoom sul cursore). In debug: click destro = esplosione, click
 * sinistro = splash (Shift = pesante), F6 sfere (Shift = detriti), F7/F8 vento, F5 nuova mappa, F12 screenshot.
 */
public class MatchState extends GameState {

    public static final String STATE_NAME = "MATCH_STATE";
    private static final int[] SPAWN_COLORS = {0xFFE4572E, 0xFFF3A712, 0xFF76B041, 0xFF2E86AB, 0xFF9B5DE5, 0xFFF15BB5};
    /** Raggio del cratere a cui si riferisce explosion.push, e quello che da' il tremolio massimo (px). */
    private static final double REFERENCE_RADIUS = 40.0;
    private static final double FULL_SHAKE_RADIUS = 80.0;
    private static final String SMOKE_SHEET = "particles/smoke.png";
    private static final String FIRE_SHEET = "particles/fire.png";
    private static final String TERRAIN_ATLAS = "terrains/terrain_atlas.png";

    protected Renderer2D mRenderer;
    protected Camera2D mCamera;
    protected CameraController mCameraController;
    protected World mWorld;
    protected DebugOverlay mDebugOverlay;

    protected TerrainMask mMask;
    protected TerrainRenderer mTerrainRenderer;
    protected Texture mTerrainTile;
    protected Texture mBackgroundImage;
    protected ParallaxBackground mBackground;
    protected long nSeed;
    protected double fSolidPercent;

    protected WaterSurface mWater;
    protected WaterRenderer mWaterRenderer;
    protected ParticleSystem mParticles;
    protected ParticleRenderer mParticleRenderer;
    protected Texture[] mSmokeSprites;
    protected Texture[] mFireSprites;
    /** Fumo del colore del terreno: il materiale non cambia tra una mappa e l'altra, si calcola una volta. */
    protected Texture[] mDustSprites;
    protected Texture mSparkSprite;
    protected Texture mFlashSprite;
    /** Buio e luci dello schermo; null = giorno pieno (light.ambient=1), nessun calcolo. */
    protected LightMap mLightMap;
    protected double fWind = 0.0;

    protected WaterSystem mWaterSystem;
    protected ExplosionSystem mExplosions;
    protected Smolder mSmolder;
    protected CameraShake mCameraShake;
    /** Step di simulazione da saltare (fermo immagine). */
    protected int nHitStopSteps = 0;
    protected Random mSpawnRandom;
    /** Tempo dallo spawn in attesa di assestamento; negativo = niente in attesa. */
    protected double fSettleTime = -1.0;

    protected GameAction mToggleOverlay;
    protected GameAction mRegenerate;
    protected GameAction mPanLeft;
    protected GameAction mPanRight;
    protected GameAction mPanUp;
    protected GameAction mPanDown;
    protected GameAction mScreenshot;
    protected GameAction mWindLeft;
    protected GameAction mWindRight;
    protected GameAction mHeavyModifier;
    protected GameAction mSpawn;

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
        double fAmbient = Settings.map().ambientLight();
        this.mLightMap = fAmbient >= 1.0 ? null : new LightMap(mViewport.getVirtualWidth(), mViewport.getVirtualHeight(), fAmbient);
        this.mCamera = new Camera2D(0, 0, 1.0);
        this.mCameraController = new CameraController(this.mCamera,
                mViewport.getVirtualWidth(), mViewport.getVirtualHeight(), Settings.camera());
        this.mDebugOverlay = new DebugOverlay(Settings.get().debugOverlay());

        this.mToggleOverlay = this.mKeyInput.createKeyBinding("TOGGLE_DEBUG_OVERLAY", KeyCode.F3);
        this.mRegenerate = this.mKeyInput.createKeyBinding("DEBUG_REGENERATE_MAP", KeyCode.F5);
        this.mPanLeft = this.mKeyInput.createKeyBinding("CAMERA_LEFT", KeyCode.LEFT);
        this.mPanRight = this.mKeyInput.createKeyBinding("CAMERA_RIGHT", KeyCode.RIGHT);
        this.mPanUp = this.mKeyInput.createKeyBinding("CAMERA_UP", KeyCode.UP);
        this.mPanDown = this.mKeyInput.createKeyBinding("CAMERA_DOWN", KeyCode.DOWN);
        this.mScreenshot = this.mKeyInput.createKeyBinding("DEBUG_SCREENSHOT", KeyCode.F12);
        this.mWindLeft = this.mKeyInput.createKeyBinding("DEBUG_WIND_LEFT", KeyCode.F7);
        this.mWindRight = this.mKeyInput.createKeyBinding("DEBUG_WIND_RIGHT", KeyCode.F8);
        this.mHeavyModifier = this.mKeyInput.createKeyBinding("DEBUG_HEAVY_SPLASH", KeyCode.SHIFT);
        this.mSpawn = this.mKeyInput.createKeyBinding("DEBUG_SPAWN", KeyCode.F6);

        String mScriptPath = System.getProperty("engine.debugScript");
        if (mScriptPath != null && !mScriptPath.isBlank()) {
            this.mDebugScript = DebugScript.load(Path.of(mScriptPath));
        }

        this.mTerrainTile = this.loadTerrainTile(Settings.map().material());
        // Se manca il file resta il colore del cielo (l'errore e' gia' nel log).
        if (!Settings.map().background().isEmpty()) {
            this.mBackgroundImage = TextureLoader.loadBackground(Settings.map().background());
        }
        this.mSmokeSprites = ParticleSprites.fromSheet(TextureLoader.loadTexture(SMOKE_SHEET), 0x1A1818, 1.0);
        this.mFireSprites = ParticleSprites.fromSheet(TextureLoader.loadTexture(FIRE_SHEET), null, 1.0);
        this.mSparkSprite = ParticleSprites.radial(0xFFFFB040, 0.0);
        this.mFlashSprite = ParticleSprites.radial(0xFFFFE0A0, 0.0);
        this.generateMap(TerrainGenerator.resolveSeed(Settings.map().seed()));
        this.setPhase(StatePhase.LOADED);
    }

    /** Tile del materiale scelto; null (colori di configurazione) se non usa l'atlas o l'atlas manca. */
    private Texture loadTerrainTile(TerrainMaterial mMaterial) {
        if (!mMaterial.hasTile()) return null;
        Texture mTile = TerrainTile.fromAtlas(TextureLoader.loadTexture(TERRAIN_ATLAS), mMaterial);
        if (mTile != null) {
            Log.info(LogCategory.TERRAIN, "Materiale " + mMaterial + ": tile " + mTile.getWidth() + "x" + mTile.getHeight());
        }
        return mTile;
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
        this.mTerrainRenderer = new TerrainRenderer(this.mMask, Settings.map(), this.mTerrainTile);
        this.mBackground = this.mBackgroundImage == null ? null : new ParallaxBackground(this.mBackgroundImage,
                mViewport.getVirtualWidth(), mViewport.getVirtualHeight(), nWidth, nHeight);
        this.updateSolidPercent();
        WaterSettings mWaterSettings = Settings.water();
        this.mWater = new WaterSurface(nWidth, nHeight - mWaterSettings.level(), mWaterSettings, 1.0 / Settings.get().ups());
        this.mWater.setWind(this.fWind);
        this.mWaterRenderer = new WaterRenderer(this.mWater, mWaterSettings, nHeight);
        if (this.mDustSprites == null) {
            this.mDustSprites = ParticleSprites.fromSheet(TextureLoader.loadTexture(SMOKE_SHEET), this.mTerrainRenderer.dustColor() & 0xFFFFFF, 1.0);
        }
        this.mParticleRenderer = new ParticleRenderer(mWaterSettings, this.mSmokeSprites, this.mDustSprites,
                this.mFireSprites, this.mSparkSprite, this.mFlashSprite);
        this.mParticles = new ParticleSystem(mWaterSettings.particlesMax(), nNewSeed);
        this.buildWorld();
        this.mCameraController.setWorldBounds(nWidth, nHeight);
        this.mCameraController.setTargetZoom(1.0);
        this.mCameraController.frameBottom();
        Log.info(LogCategory.MATCH, "Mappa pronta (seed " + nNewSeed + ")");
    }

    /** Nuovo mondo ECS per la mappa corrente: i corpi della mappa precedente spariscono. */
    private void buildWorld() {
        PhysicsSettings mPhysics = Settings.physics();
        this.mWaterSystem = new WaterSystem(this.mWater, this.mParticles, this.mMask, Settings.water(), mPhysics);
        ExplosionSettings mSettings = Settings.explosion();
        // Generatori separati: gli effetti non cambiano la sequenza casuale della fisica.
        this.mExplosions = new ExplosionSystem(this.mMask, mSettings, new Random(this.nSeed),
                this.mTerrainRenderer::dustColor, this::onExplosion);
        this.mSmolder = new Smolder(mSettings.smolderPoints(), mSettings.smolderTime(), new Random(this.nSeed));
        this.mCameraShake = new CameraShake(mSettings.shake(), new Random(this.nSeed));
        this.nHitStopSteps = 0;
        this.mWorld = new World();
        this.mWorld.registerSystem(new MotionSystem(mPhysics, () -> this.fWind));
        this.mWorld.registerSystem(new TerrainCollisionSystem(this.mMask, mPhysics));
        this.mWorld.registerSystem(this.mWaterSystem);
        this.mWorld.registerSystem(this.mExplosions);
        this.mWorld.registerSystem(new LifetimeSystem());
        this.mWorld.registerSystem(new RenderSystem(this.mRenderer));
        this.mSpawnRandom = new Random(this.nSeed);
        this.fSettleTime = -1.0;
    }

    /** Effetti di un'esplosione gia' eseguita (cratere e spinta sono fatti). */
    private void onExplosion(Explosion e, int nRemoved) {
        if (nRemoved > 0) {
            this.mTerrainRenderer.scorch(e.x(), e.y(), e.radius());
            this.mSmolder.ignite(this.mMask, this.mWater, e.x(), e.y(), e.radius());
            this.updateSolidPercent();
        }
        ExplosionEffects.emit(this.mParticles, this.mWater, e.x(), e.y(), e.radius(), nRemoved > 0);
        this.mCameraShake.add(Math.min(1.0, e.radius() / FULL_SHAKE_RADIUS));
        this.nHitStopSteps = (int) Math.round(Settings.explosion().hitStop() * Settings.get().ups());
        this.fSettleTime = 0.0;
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
            this.debugExplode(vWorld.getX(), vWorld.getY(), Settings.camera().debugCarveRadius());
        }
        if (this.mMouseInput.isButtonJustPressed(MouseButton.PRIMARY)) {
            this.debugSplash(this.mMouseInput.getWorldPosition(this.mCamera).getX(), this.mHeavyModifier.isPressed());
        }
        if (this.mSpawn.isJustPressed()) {
            if (this.mHeavyModifier.isPressed()) {
                Vector2D vWorld = this.mMouseInput.getWorldPosition(this.mCamera);
                this.debugDebris(vWorld.getX(), vWorld.getY(), 12);
            } else {
                this.debugSpawn(Settings.physics().debugSpawnCount());
            }
        }
        if (this.mWindLeft.isJustPressed()) this.setWind(this.fWind - 0.1);
        if (this.mWindRight.isJustPressed()) this.setWind(this.fWind + 0.1);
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
        this.mCameraShake.update(fDeltaTime);
        if (this.nHitStopSteps > 0) {
            this.nHitStopSteps--;
        } else {
            this.mWorld.update(fDeltaTime);
            this.mSmolder.step(fDeltaTime, this.mParticles, this.mMask, this.mWater);
            this.checkSettled(fDeltaTime);
        }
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
        double fCameraX = this.mCamera.getPosition().getX(), fCameraY = this.mCamera.getPosition().getY();
        try {
            // Tremolio solo in disegno: la posizione vera torna nel finally.
            this.mCamera.translate(this.mCameraShake.offsetX() / this.mCamera.getZoom(), this.mCameraShake.offsetY() / this.mCamera.getZoom());
            Viewport mViewport = this.mRenderer.getViewport();
            Vector2D vTopLeft = this.mCamera.screenToWorld(0, 0, mViewport.getVirtualWidth(), mViewport.getVirtualHeight());
            Vector2D vBottomRight = this.mCamera.screenToWorld(mViewport.getVirtualWidth(), mViewport.getVirtualHeight(),
                    mViewport.getVirtualWidth(), mViewport.getVirtualHeight());
            double fX0 = vTopLeft.getX(), fX1 = vBottomRight.getX(), fBottom = vBottomRight.getY();

            if (this.mBackground != null) this.mBackground.draw(this.mRenderer, this.mCamera);
            boolean bBubblesOnTop = Settings.water().bubblesOnTop();
            this.mRenderer.pushCamera(this.mCamera);
                this.mWaterRenderer.drawBack(this.mRenderer, fX0, fX1, fBottom);
                this.mTerrainRenderer.draw(this.mRenderer);
                this.mWorld.render(fAlpha);
                if (!bBubblesOnTop) this.mParticleRenderer.drawBubbles(this.mRenderer, this.mParticles);
                this.mWaterRenderer.drawFront(this.mRenderer, fX0, fX1, fBottom);
                if (bBubblesOnTop) this.mParticleRenderer.drawBubbles(this.mRenderer, this.mParticles);
                this.mParticleRenderer.drawSurfaceEffects(this.mRenderer, this.mParticles);
                this.mParticleRenderer.drawExplosions(this.mRenderer, this.mParticles);
            this.mRenderer.popCamera();
            this.drawLight();

            if (this.mDebugOverlay.isVisible()) {
                this.mDebugOverlay.draw(this.mRenderer, this.debugLines());
            }
        } finally {
            this.mCamera.setPosition(fCameraX, fCameraY);
            this.mRenderer.end();
        }
        this.fRenderMs = ema(this.fRenderMs, (System.nanoTime() - nStart) / 1e6);
        if (this.mPendingShot != null) {
            this.saveScreenshot(this.mPendingShot);
            this.mPendingShot = null;
        }
    }

    /** Stende buio e luci sulla scena; va chiamato con la camera ancora spostata dal tremolio. */
    private void drawLight() {
        if (this.mLightMap == null) return;
        Viewport mViewport = this.mRenderer.getViewport();
        Texture mTexture = this.mLightMap.texture();
        this.mLightMap.clear();
        LightSources.collect(this.mLightMap, this.mParticles, this.mWater, this.mCamera,
                mViewport.getVirtualWidth(), mViewport.getVirtualHeight());
        this.mLightMap.bake();
        this.mRenderer.updateTextureRegion(mTexture, 0, 0, mTexture.getWidth(), mTexture.getHeight());
        this.mRenderer.setImageSmoothing(true);
        this.mRenderer.drawTexture(mTexture, 0, 0, this.mLightMap.drawWidth(), this.mLightMap.drawHeight());
        this.mRenderer.setImageSmoothing(false);
    }

    // ---------------------------------------------------------------
    // Debug: crateri, script di comandi, screenshot
    // ---------------------------------------------------------------

    /** Esplosione di prova: spinta proporzionale al raggio (explosion.push vale per un cratere da 40 px). */
    private void debugExplode(double fX, double fY, double fRadius) {
        this.mExplosions.explode(fX, fY, fRadius, Settings.explosion().push() * fRadius / REFERENCE_RADIUS);
    }

    private void debugCarve(double fX, double fY, double fRadius) {
        int nRemoved = this.mMask.carveCircle(fX, fY, fRadius);
        this.updateSolidPercent();
        Log.info(LogCategory.TERRAIN, String.format(Locale.ROOT,
                "Cratere di debug in (%.1f, %.1f) raggio %.1f: %d celle rimosse", fX, fY, fRadius, nRemoved));
    }

    /** Splash di prova: "granata" (600 px/s, massa 1, raggio 6) o "personaggio" (700, 4, 11). */
    private void debugSplash(double fX, boolean bHeavy) {
        if (fX < 0 || fX > this.mMask.width()) return;
        // Niente splash dove la superficie passa dentro la roccia (un corpo non entrerebbe in acqua li').
        if (this.mMask.isSolid((int) Math.floor(fX), (int) Math.floor(this.mWater.surfaceY(fX)))) {
            Log.debug(LogCategory.WATER, String.format(Locale.ROOT, "Splash di debug ignorato in x=%.1f: superficie nel terreno", fX));
            return;
        }
        if (bHeavy) {
            Splashes.splash(this.mWater, this.mParticles, fX, 700, 4, 11);
        } else {
            Splashes.splash(this.mWater, this.mParticles, fX, 600, 1, 6);
        }
        Log.debug(LogCategory.WATER, "Splash di debug (" + (bHeavy ? "personaggio" : "granata") + ")");
    }

    /** Sfere colorate (una ogni 5 e' un manichino) che cadono dal bordo alto della vista. */
    private void debugSpawn(int nCount) {
        Viewport mViewport = this.mRenderer.getViewport();
        double fW = mViewport.getVirtualWidth(), fH = mViewport.getVirtualHeight();
        Vector2D vTopLeft = this.mCamera.screenToWorld(0, 0, fW, fH), vTopRight = this.mCamera.screenToWorld(fW, 0, fW, fH);
        Random r = this.mSpawnRandom;
        for (int i = 0; i < nCount; i++) {
            double x = vTopLeft.getX() + r.nextDouble() * (vTopRight.getX() - vTopLeft.getX()), y = vTopLeft.getY() + 20.0;
            if (i % 5 == 4) {
                Bodies.dummy(this.mWorld, x, y);
            } else {
                Bodies.sphere(this.mWorld, x, y, 4.0 + r.nextDouble() * 6.0, SPAWN_COLORS[r.nextInt(SPAWN_COLORS.length)]);
            }
        }
        this.onSpawned(nCount + " sfere");
    }

    /** Ventaglio di detriti verso l'alto dal punto dato. */
    private void debugDebris(double fX, double fY, int nCount) {
        Random r = this.mSpawnRandom;
        int iColor = this.mTerrainRenderer.dustColor();
        for (int i = 0; i < nCount; i++) {
            double fAngle = -Math.PI / 2.0 + (r.nextDouble() - 0.5) * Math.PI * 0.8, fSpeed = 300.0 + r.nextDouble() * 300.0;
            Bodies.debris(this.mWorld, fX, fY, Math.cos(fAngle) * fSpeed, Math.sin(fAngle) * fSpeed, 2.0 + r.nextDouble(), 6.0, iColor);
        }
        this.onSpawned(nCount + " detriti");
    }

    private void onSpawned(String mWhat) {
        this.fSettleTime = 0.0;
        Log.info(LogCategory.PHYSICS, "Creati per debug: " + mWhat);
    }

    /** Segnala una volta quando, dopo uno spawn, tutti i corpi sono fermi. */
    private void checkSettled(double fDeltaTime) {
        if (this.fSettleTime < 0) return;
        this.fSettleTime += fDeltaTime;
        if (!PhysicsQueries.isSettled(this.mWorld)) return;
        Log.info(LogCategory.PHYSICS, String.format(Locale.ROOT, "Assestamento completato in %.2f s (%d corpi)",
                this.fSettleTime, this.mWorld.getEntityCount()));
        this.fSettleTime = -1.0;
    }

    private void setWind(double fNewWind) {
        this.fWind = Math.max(-1.0, Math.min(1.0, Math.round(fNewWind * 10.0) / 10.0));
        this.mWater.setWind(this.fWind);
        Log.info(LogCategory.WATER, String.format(Locale.ROOT, "Vento di debug: %.1f", this.fWind));
    }

    /** Esegue un comando dello script di debug (-Dengine.debugScript=file). */
    protected void runDebugCommand(DebugScript.Command mCommand) {
        List<String> a = mCommand.args();
        Log.info(LogCategory.CORE, "Script di debug: " + mCommand.name() + " " + String.join(" ", a));
        try {
            switch (mCommand.name()) {
                case "carve" -> this.debugCarve(Double.parseDouble(a.get(0)), Double.parseDouble(a.get(1)),
                        a.size() > 2 ? Double.parseDouble(a.get(2)) : Settings.camera().debugCarveRadius());
                case "explode" -> this.debugExplode(Double.parseDouble(a.get(0)), Double.parseDouble(a.get(1)),
                        a.size() > 2 ? Double.parseDouble(a.get(2)) : Settings.camera().debugCarveRadius());
                case "zoom" -> this.mCameraController.setTargetZoom(Double.parseDouble(a.get(0)));
                case "move" -> this.mCameraController.moveTo(Double.parseDouble(a.get(0)), Double.parseDouble(a.get(1)));
                case "snap" -> this.mCameraController.snap();
                case "overlay" -> { if (!this.mDebugOverlay.isVisible()) this.mDebugOverlay.toggle(); }
                case "regen" -> this.generateMap(a.isEmpty()
                        ? TerrainGenerator.resolveSeed(OptionalLong.empty()) : Long.parseLong(a.get(0)));
                case "shot" -> this.mPendingShot = a.isEmpty() ? "shot-" + System.currentTimeMillis() : a.get(0);
                case "splash" -> this.debugSplash(Double.parseDouble(a.get(0)), a.size() > 1 && a.get(1).equals("heavy"));
                case "spawn" -> this.debugSpawn(a.isEmpty() ? Settings.physics().debugSpawnCount() : Integer.parseInt(a.get(0)));
                case "debris" -> this.debugDebris(Double.parseDouble(a.get(0)), Double.parseDouble(a.get(1)),
                        a.size() > 2 ? Integer.parseInt(a.get(2)) : 12);
                case "dummy" -> {
                    Bodies.dummy(this.mWorld, Double.parseDouble(a.get(0)), Double.parseDouble(a.get(1)));
                    this.onSpawned("1 manichino");
                }
                case "wind" -> this.setWind(Double.parseDouble(a.get(0)));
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
                "cella          " + mCell,
                String.format(Locale.ROOT, "vento          %.1f   energia acqua %.0f", this.fWind, this.mWater.energy()),
                String.format(Locale.ROOT, "luce ambiente  %.2f", Settings.map().ambientLight()),
                String.format(Locale.ROOT, "corpi          %d (svegli %d)  splash %d", this.mWorld.getEntityCount(),
                        PhysicsQueries.awakeCount(this.mWorld), this.mWaterSystem.splashCount()),
                String.format(Locale.ROOT, "particelle     gocce %d  bolle %d  anelli %d  scartate %d",
                        this.mParticles.count(ParticleSystem.Kind.DROP), this.mParticles.count(ParticleSystem.Kind.BUBBLE),
                        this.mParticles.count(ParticleSystem.Kind.RING), this.mParticles.droppedCount()),
                String.format(Locale.ROOT, "effetti        fuoco %d  fumo %d  scintille %d  braci %d",
                        this.mParticles.count(ParticleSystem.Kind.FIRE),
                        this.mParticles.count(ParticleSystem.Kind.SMOKE) + this.mParticles.count(ParticleSystem.Kind.DUST),
                        this.mParticles.count(ParticleSystem.Kind.SPARK), this.mSmolder.count()));
    }

    private static String fmt(String mLabel, Vector2D vPos) {
        return String.format(Locale.ROOT, "%s %.1f, %.1f", mLabel, vPos.getX(), vPos.getY());
    }
}
