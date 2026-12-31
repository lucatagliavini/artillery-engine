package states;

import core.Settings;
import core.debug.DebugOverlay;
import core.debug.DebugScript;
import core.debug.PngWriter;
import core.log.Log;
import core.log.LogCategory;
import ecs.Entity;
import ecs.components.TransformComponent;
import ecs.systems.ExplosionSystem;
import ecs.systems.PhysicsQueries;
import effects.ParticleSystem;
import effects.climate.ClimateDef;
import game.weapon.ScriptedWeapon;
import game.weapon.WeaponCategory;
import game.weapon.WeaponCommand;
import game.Bodies;
import game.character.CharacterCommand;
import game.damage.Blow;
import graphics.renderer2d.CameraController;
import graphics.renderer2d.Renderer2D;
import graphics.renderer2d.Viewport;
import inputs.GameAction;
import inputs.KeyInput;
import inputs.MouseInput;
import javafx.application.Platform;
import javafx.scene.canvas.Canvas;
import javafx.scene.image.PixelFormat;
import javafx.scene.image.WritableImage;
import javafx.scene.input.KeyCode;
import javafx.scene.input.MouseButton;
import math.Vector2D;
import terrain.TerrainGenerator;
import terrain.TerrainMask;
import water.Splashes;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.OptionalLong;
import java.util.Random;

/**************************************************************************
 * Strumenti di prova della partita: camera libera, esplosioni, splash, corpi,
 * vento, nuova mappa, screenshot, overlay F3 e script di comandi.
 * Non usa i tasti riservati al gioco: frecce, WASD, spazio, click sinistro,
 * click destro senza Maiusc e rotella senza Ctrl (design sez. 5.6 e 5.7).
 */
final class MatchDebug {

    private static final int[] SPAWN_COLORS = {0xFFE4572E, 0xFFF3A712, 0xFF76B041, 0xFF2E86AB, 0xFF9B5DE5, 0xFFF15BB5};
    /** Raggio del cratere a cui si riferisce explosion.push (px). */
    private static final double REFERENCE_RADIUS = 40.0;
    /** Arma da cui le esplosioni di prova prendono il danno. */
    private static final String DEBUG_WEAPON = "bug_critico";

    private final MatchState mMatch;
    private final MouseInput mMouse;
    private final DebugOverlay mDebugOverlay;
    private final DebugScript mDebugScript;
    private Random mSpawnRandom;
    private String mPendingShot;

    /** Comandi dello script per il personaggio di turno: durate in secondi, NaN = nessuna mira. */
    private int nScriptWalk = 0;
    private double fScriptWalkTime = 0.0;
    private double fScriptCrouchTime = 0.0;
    private boolean bScriptJump = false;
    private final ScriptedWeapon mScriptWeapon = new ScriptedWeapon();
    /** Mouse dello script col tasto destro tenuto (coordinate virtuali); null = rilasciato. */
    private Vector2D vScriptLook = null;
    private double fScriptAimX = Double.NaN;
    private double fScriptAimY = Double.NaN;

    private final GameAction mToggleOverlay;
    private final GameAction mRegenerate;
    private final GameAction mPanLeft;
    private final GameAction mPanRight;
    private final GameAction mPanUp;
    private final GameAction mPanDown;
    private final GameAction mZoomModifier;
    private final GameAction mScreenshot;
    private final GameAction mWindLeft;
    private final GameAction mWindRight;
    private final GameAction mHeavyModifier;
    private final GameAction mSpawn;
    private final GameAction mSplash;
    private final GameAction mNext;
    private final GameAction mCheatAmmo;
    private final GameAction mCheatTime;
    private final GameAction mCheatWeapons;
    private final GameAction mReloadFiles;


    MatchDebug(MatchState mMatch) {
        this.mMatch = mMatch;
        this.mMouse = mMatch.mMouseInput;
        this.mDebugOverlay = new DebugOverlay(Settings.get().debugOverlay());
        KeyInput k = mMatch.mKeyInput;
        this.mToggleOverlay = k.createKeyBinding("TOGGLE_DEBUG_OVERLAY", KeyCode.F3);
        this.mRegenerate = k.createKeyBinding("DEBUG_REGENERATE_MAP", KeyCode.F5);
        this.mPanLeft = k.createKeyBinding("DEBUG_CAMERA_LEFT", KeyCode.J);
        this.mPanRight = k.createKeyBinding("DEBUG_CAMERA_RIGHT", KeyCode.L);
        this.mPanUp = k.createKeyBinding("DEBUG_CAMERA_UP", KeyCode.I);
        this.mPanDown = k.createKeyBinding("DEBUG_CAMERA_DOWN", KeyCode.K);
        this.mZoomModifier = k.createKeyBinding("DEBUG_ZOOM", KeyCode.CONTROL);
        this.mScreenshot = k.createKeyBinding("DEBUG_SCREENSHOT", KeyCode.F12);
        this.mWindLeft = k.createKeyBinding("DEBUG_WIND_LEFT", KeyCode.F7);
        this.mWindRight = k.createKeyBinding("DEBUG_WIND_RIGHT", KeyCode.F8);
        this.mHeavyModifier = k.createKeyBinding("DEBUG_HEAVY", KeyCode.SHIFT);
        this.mSpawn = k.createKeyBinding("DEBUG_SPAWN", KeyCode.F6);
        this.mSplash = k.createKeyBinding("DEBUG_SPLASH", KeyCode.F9);
        this.mNext = k.createKeyBinding("DEBUG_NEXT_CHARACTER", KeyCode.TAB);
        this.mCheatAmmo = k.createKeyBinding("CHEAT_AMMO", KeyCode.F1);
        this.mCheatTime = k.createKeyBinding("CHEAT_TIME", KeyCode.F2);
        this.mCheatWeapons = k.createKeyBinding("CHEAT_WEAPONS", KeyCode.F4);
        this.mReloadFiles = k.createKeyBinding("DEBUG_RELOAD_FILES", KeyCode.F10);
        String mScriptPath = System.getProperty("engine.debugScript");
        this.mDebugScript = mScriptPath == null || mScriptPath.isBlank() ? null : DebugScript.load(Path.of(mScriptPath));
    }

    /** Nuova mappa: stessa sequenza di corpi di prova per lo stesso seed. */
    void onNewWorld(long nSeed) {
        this.mSpawnRandom = new Random(nSeed);
    }

    /** Overlay e camera sempre; il resto solo con debug=true. */
    void handleInputs(double fDeltaTime) {
        if (this.mToggleOverlay.isJustPressed()) {
            this.mDebugOverlay.toggle();
            Log.debug(LogCategory.INPUT, "Overlay di debug " + (this.mDebugOverlay.isVisible() ? "visibile" : "nascosto"));
        }
        this.moveCamera(fDeltaTime);
        if (!Settings.get().debug()) return;
        Vector2D vWorld = this.mMouse.getWorldPosition(this.mMatch.mCamera);
        boolean bHeavy = this.mHeavyModifier.isPressed();
        if (bHeavy && this.mMouse.isButtonJustPressed(MouseButton.SECONDARY)) {
            this.debugExplode(vWorld.getX(), vWorld.getY(), Settings.camera().debugCarveRadius());
        }
        if (this.mNext.isJustPressed()) this.mMatch.nextCharacter();
        if (this.mCheatAmmo.isJustPressed()) this.mMatch.mWeapons.toggleInfiniteAmmo();
        if (this.mCheatTime.isJustPressed()) this.mMatch.mWeapons.toggleInfiniteTime();
        if (this.mCheatWeapons.isJustPressed()) this.mMatch.mWeapons.giveAll(Settings.weapons());
        if (this.mReloadFiles.isJustPressed()) this.reloadFiles();
        if (this.mSplash.isJustPressed()) this.debugSplash(vWorld.getX(), bHeavy);
        if (this.mSpawn.isJustPressed()) {
            if (bHeavy) this.debugDebris(vWorld.getX(), vWorld.getY(), 12);
            else this.debugSpawn(Settings.physics().debugSpawnCount());
        }
        if (this.mWindLeft.isJustPressed()) this.mMatch.setWind(this.mMatch.fWind - 0.1);
        if (this.mWindRight.isJustPressed()) this.mMatch.setWind(this.mMatch.fWind + 0.1);
        if (this.mScreenshot.isJustPressed()) this.mPendingShot = "shot-" + System.currentTimeMillis();
        if (this.mRegenerate.isJustPressed()) {
            Log.info(LogCategory.TERRAIN, "Rigenerazione della mappa (F5)");
            this.mMatch.generateMap(TerrainGenerator.resolveSeed(OptionalLong.empty()));
        }
    }

    /** Rilegge a gioco aperto animazioni e danni. */
    private void reloadFiles() {
        Settings.reloadAnimations();
        Settings.reloadDamage();
    }

    /** IJKL, trascinamento col tasto centrale, Ctrl + rotella = zoom sul cursore. */
    private void moveCamera(double fDeltaTime) {
        if (this.mMatch.cameraLocked()) return;
        CameraController mCamera = this.mMatch.mCameraController;
        double fPan = Settings.camera().keyPanSpeed() * fDeltaTime;
        double fKeyDx = (this.mPanRight.isPressed() ? fPan : 0) - (this.mPanLeft.isPressed() ? fPan : 0);
        double fKeyDy = (this.mPanDown.isPressed() ? fPan : 0) - (this.mPanUp.isPressed() ? fPan : 0);
        if (fKeyDx != 0 || fKeyDy != 0) {
            mCamera.panByScreen(-fKeyDx, -fKeyDy);
            this.mMatch.mShotCamera.release();
            this.mMatch.mStrikeCamera.release();
        }
        if (this.mMouse.isButtonPressed(MouseButton.MIDDLE) && this.mMouse.hasMoved()) {
            Vector2D vDelta = this.mMouse.getMouseDeltaMove();
            mCamera.panByScreen(vDelta.getX(), vDelta.getY());
            this.mMatch.mShotCamera.release();
            this.mMatch.mStrikeCamera.release();
        }
        if (this.mZoomModifier.isPressed() && this.mMouse.hasScrolled()) {
            Vector2D vMouse = this.mMouse.getMousePosition();
            double fFactor = Math.pow(Settings.camera().zoomStep(), this.mMouse.getScrollDelta() / 40.0);
            mCamera.zoomAtScreen(fFactor, vMouse.getX(), vMouse.getY());
            this.mMatch.mStrikeCamera.release();
        }
    }

    /** C'e' uno script di prova. */
    boolean scripted() {
        return this.mDebugScript != null;
    }

    /** Esegue i comandi dello script (-Dengine.debugScript=file) arrivati al loro tempo. */
    void runScript(double fGameTime) {
        if (this.mDebugScript == null) return;
        for (DebugScript.Command mCommand : this.mDebugScript.due(fGameTime)) this.runCommand(mCommand);
    }

    /** Con uno script in corso i suoi comandi sostituiscono tasti e mouse, cosi' la prova e' ripetibile. */
    CharacterCommand overrideCommand(CharacterCommand mPlayer, double fDeltaTime) {
        if (this.mDebugScript == null) return mPlayer;
        CharacterCommand mCommand = new CharacterCommand(this.fScriptWalkTime > 0 ? this.nScriptWalk : 0, this.bScriptJump || mPlayer.jump(),
                this.fScriptCrouchTime > 0, this.fScriptAimX, this.fScriptAimY);
        this.fScriptWalkTime -= fDeltaTime;
        this.fScriptCrouchTime -= fDeltaTime;
        this.bScriptJump = false;
        return mCommand;
    }

    /** Come overrideCommand, per le armi. */
    WeaponCommand overrideWeapon(WeaponCommand mPlayer, double fDeltaTime) {
        return this.mDebugScript == null ? mPlayer : this.mScriptWeapon.next(mPlayer, fDeltaTime);
    }

    /** Come overrideCommand, per lo sguardo col tasto destro. */
    Vector2D overrideLook(Vector2D vPlayer) {
        return this.mDebugScript == null ? vPlayer : this.vScriptLook;
    }

    /** Righe dell'overlay; vuoto se nascosto. */
    List<String> overlayLines() {
        return this.mDebugOverlay.isVisible() ? this.debugLines() : List.of();
    }

    void drawOverlay(Renderer2D mRenderer, List<String> mLines) {
        this.mDebugOverlay.draw(mRenderer, mLines);
    }

    /** Salva lo screenshot richiesto, se c'e': va chiamato a disegno finito. */
    void savePendingShot() {
        if (this.mPendingShot == null) return;
        this.saveScreenshot(this.mPendingShot);
        this.mPendingShot = null;
    }

    /** Esplosione di prova: spinta e danno proporzionali al raggio (explosion.push e il danno della granata valgono per un cratere da 40 px). */
    private void debugExplode(double fX, double fY, double fRadius) {
        this.mMatch.mExplosions.explode(fX, fY, fRadius, Settings.explosion().push() * fRadius / REFERENCE_RADIUS,
                ExplosionSystem.DEFAULT_STYLE, new Blow(DEBUG_WEAPON, -1, null, Double.NaN, fRadius / REFERENCE_RADIUS));
    }

    private void debugCarve(double fX, double fY, double fRadius) {
        int nRemoved = this.mMatch.mMask.carveCircle(fX, fY, fRadius);
        this.mMatch.updateSolidPercent();
        Log.info(LogCategory.TERRAIN, String.format(Locale.ROOT,
                "Cratere di debug in (%.1f, %.1f) raggio %.1f: %d celle rimosse", fX, fY, fRadius, nRemoved));
    }

    /** Splash di prova: "granata" (600 px/s, massa 1, raggio 6) o "personaggio" (700, 4, 11). */
    private void debugSplash(double fX, boolean bHeavy) {
        if (fX < 0 || fX > this.mMatch.mMask.width()) return;
        // Niente splash dove la superficie passa dentro la roccia (un corpo non entrerebbe in acqua li').
        if (this.mMatch.mMask.isSolid((int) Math.floor(fX), (int) Math.floor(this.mMatch.mWater.surfaceY(fX)))) {
            Log.debug(LogCategory.WATER, String.format(Locale.ROOT, "Splash di debug ignorato in x=%.1f: superficie nel terreno", fX));
            return;
        }
        if (bHeavy) {
            Splashes.splash(this.mMatch.mWater, this.mMatch.mParticles, fX, 700, 4, 11);
        } else {
            Splashes.splash(this.mMatch.mWater, this.mMatch.mParticles, fX, 600, 1, 6);
        }
        Log.debug(LogCategory.WATER, "Splash di debug (" + (bHeavy ? "personaggio" : "granata") + ")");
    }

    /** Sfere colorate (una ogni 5 e' un manichino) che cadono dal bordo alto della vista. */
    private void debugSpawn(int nCount) {
        Viewport mViewport = this.mMatch.mRenderer.getViewport();
        double fW = mViewport.getVirtualWidth(), fH = mViewport.getVirtualHeight();
        Vector2D vTopLeft = this.mMatch.mCamera.screenToWorld(0, 0, fW, fH), vTopRight = this.mMatch.mCamera.screenToWorld(fW, 0, fW, fH);
        Random r = this.mSpawnRandom;
        for (int i = 0; i < nCount; i++) {
            double x = vTopLeft.getX() + r.nextDouble() * (vTopRight.getX() - vTopLeft.getX()), y = vTopLeft.getY() + 20.0;
            if (i % 5 == 4) {
                Bodies.dummy(this.mMatch.mWorld, x, y);
            } else {
                Bodies.sphere(this.mMatch.mWorld, x, y, 4.0 + r.nextDouble() * 6.0, SPAWN_COLORS[r.nextInt(SPAWN_COLORS.length)]);
            }
        }
        this.onSpawned(nCount + " sfere");
    }

    /** Ventaglio di detriti verso l'alto dal punto dato. */
    private void debugDebris(double fX, double fY, int nCount) {
        Random r = this.mSpawnRandom;
        int iColor = this.mMatch.mTerrainRenderer.dustColor();
        for (int i = 0; i < nCount; i++) {
            double fAngle = -Math.PI / 2.0 + (r.nextDouble() - 0.5) * Math.PI * 0.8, fSpeed = 300.0 + r.nextDouble() * 300.0;
            Bodies.debris(this.mMatch.mWorld, fX, fY, Math.cos(fAngle) * fSpeed, Math.sin(fAngle) * fSpeed, 2.0 + r.nextDouble(), 6.0, iColor);
        }
        this.onSpawned(nCount + " detriti");
    }

    private void onSpawned(String mWhat) {
        this.mMatch.watchSettling();
        Log.info(LogCategory.PHYSICS, "Creati per debug: " + mWhat);
    }

    /** Esegue un comando dello script di debug (-Dengine.debugScript=file). */
    private void runCommand(DebugScript.Command mCommand) {
        List<String> a = mCommand.args();
        Log.info(LogCategory.CORE, "Script di debug: " + mCommand.name() + " " + String.join(" ", a));
        try {
            switch (mCommand.name()) {
                case "carve" -> this.debugCarve(Double.parseDouble(a.get(0)), Double.parseDouble(a.get(1)),
                        a.size() > 2 ? Double.parseDouble(a.get(2)) : Settings.camera().debugCarveRadius());
                case "explode" -> this.debugExplode(Double.parseDouble(a.get(0)), Double.parseDouble(a.get(1)),
                        a.size() > 2 ? Double.parseDouble(a.get(2)) : Settings.camera().debugCarveRadius());
                case "blast" -> {
                    // Esplosione a (dx, dy) px dal personaggio di turno.
                    Vector2D v = this.mMatch.mWorld.getComponent(this.mMatch.mSquads.active(), TransformComponent.class).vPosition;
                    this.debugExplode(v.getX() + Double.parseDouble(a.get(0)), v.getY() + Double.parseDouble(a.get(1)),
                            a.size() > 2 ? Double.parseDouble(a.get(2)) : Settings.camera().debugCarveRadius());
                }
                case "zoom" -> this.mMatch.mCameraController.setTargetZoom(Double.parseDouble(a.get(0)));
                case "move" -> this.mMatch.mCameraController.moveTo(Double.parseDouble(a.get(0)), Double.parseDouble(a.get(1)));
                case "look" -> this.vScriptLook = a.get(0).equals("off") ? null
                        : new Vector2D(Double.parseDouble(a.get(0)), Double.parseDouble(a.get(1)));
                case "snap" -> this.mMatch.mCameraController.snap();
                case "overlay" -> { if (!this.mDebugOverlay.isVisible()) this.mDebugOverlay.toggle(); }
                case "regen" -> this.mMatch.generateMap(a.isEmpty()
                        ? TerrainGenerator.resolveSeed(OptionalLong.empty()) : Long.parseLong(a.get(0)));
                case "shot" -> this.mPendingShot = a.isEmpty() ? "shot-" + System.currentTimeMillis() : a.get(0);
                case "splash" -> this.debugSplash(Double.parseDouble(a.get(0)), a.size() > 1 && a.get(1).equals("heavy"));
                case "spawn" -> this.debugSpawn(a.isEmpty() ? Settings.physics().debugSpawnCount() : Integer.parseInt(a.get(0)));
                case "debris" -> this.debugDebris(Double.parseDouble(a.get(0)), Double.parseDouble(a.get(1)),
                        a.size() > 2 ? Integer.parseInt(a.get(2)) : 12);
                case "dummy" -> {
                    Bodies.dummy(this.mMatch.mWorld, Double.parseDouble(a.get(0)), Double.parseDouble(a.get(1)));
                    this.onSpawned("1 manichino");
                }
                case "walk" -> {
                    this.nScriptWalk = Integer.parseInt(a.get(0));
                    this.fScriptWalkTime = Double.parseDouble(a.get(1));
                }
                case "crouch" -> this.fScriptCrouchTime = Double.parseDouble(a.get(0));
                case "jump" -> this.bScriptJump = true;
                case "fire" -> this.mScriptWeapon.fire(a.isEmpty() ? 0 : Double.parseDouble(a.get(0)));
                case "strike" -> {
                    // Incursione sulla x data, come un click del mouse.
                    this.fScriptAimX = Double.parseDouble(a.get(0));
                    this.fScriptAimY = 0;
                    this.mScriptWeapon.click();
                }
                case "category" -> this.mScriptWeapon.category(WeaponCategory.values()[Integer.parseInt(a.get(0)) - 1]);
                case "cycle" -> this.mScriptWeapon.cycle(a.isEmpty() ? 1 : Integer.parseInt(a.get(0)));
                case "aim" -> {
                    this.fScriptAimX = Double.parseDouble(a.get(0));
                    this.fScriptAimY = Double.parseDouble(a.get(1));
                }
                case "cheat" -> {
                    switch (a.get(0)) {
                        case "ammo" -> this.mMatch.mWeapons.toggleInfiniteAmmo();
                        case "time" -> this.mMatch.mWeapons.toggleInfiniteTime();
                        default -> this.mMatch.mWeapons.giveAll(Settings.weapons());
                    }
                }
                case "hurt" -> this.mMatch.mDamage.hurt(this.mMatch.mWorld, this.mMatch.mSquads.active(), Double.parseDouble(a.get(0)), null, -1);
                case "match" -> this.mMatch.useMatchRules();
                case "confirm" -> this.mMatch.confirm();
                case "kill" -> {
                    // Tutta una squadra: 1 o 2.
                    for (Entity e : this.mMatch.mSquads.alive(Integer.parseInt(a.get(0)) - 1)) {
                        this.mMatch.mDamage.hurt(this.mMatch.mWorld, e, Integer.MAX_VALUE, null, -1);
                    }
                }
                case "next" -> this.mMatch.nextCharacter();
                case "climate" -> this.mMatch.setClimate(ClimateDef.load(Settings.CLIMATES_DIR, a.get(0).equals("none") ? "" : a.get(0)),
                        a.size() > 1 ? Double.parseDouble(a.get(1)) : 1.0);
                case "wind" -> this.mMatch.setWind(Double.parseDouble(a.get(0)));
                case "reload", "animations" -> this.reloadFiles();
                case "rise" -> this.mMatch.mRiseRules.force(a.get(0).equals("auto") ? null : a.get(0));
                case "quit" -> Platform.exit();
                default -> Log.warn(LogCategory.CORE, "Comando di debug sconosciuto: " + mCommand.name());
            }
        } catch (RuntimeException e) {
            Log.warn(LogCategory.CORE, "Comando di debug non valido '" + mCommand + "': " + e);
        }
    }

    /** Salva il contenuto del canvas in logs/shots/<nome>.png. */
    private void saveScreenshot(String mName) {
        Canvas mCanvas = this.mMatch.mGameCanvas.getGraphicsContext().getCanvas();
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

    private List<String> debugLines() {
        Vector2D vMouseWorld = this.mMouse.getWorldPosition(this.mMatch.mCamera);
        Vector2D vCam = this.mMatch.mCamera.getPosition();
        byte nCell = this.mMatch.mMask.get((int) Math.floor(vMouseWorld.getX()), (int) Math.floor(vMouseWorld.getY()));
        String mCell = switch (nCell) {
            case TerrainMask.DIRT -> "DIRT";
            case TerrainMask.BEDROCK -> "BEDROCK";
            default -> "EMPTY";
        };
        List<String> l = new ArrayList<>(List.of(
                "FPS            " + this.mMatch.mGameContainer.getGameLoop().getMeasuredFps(),
                "UPS            " + this.mMatch.mGameContainer.getGameLoop().getMeasuredUps(),
                String.format(Locale.ROOT, "cpu ms         update %.2f  render %.2f", this.mMatch.fUpdateMs, this.mMatch.fRenderMs),
                "seed           " + this.mMatch.nSeed,
                String.format(Locale.ROOT, "mappa          %dx%d  solido %.1f%%", this.mMatch.mMask.width(), this.mMatch.mMask.height(), this.mMatch.fSolidPercent),
                String.format(Locale.ROOT, "zoom           %.3f", this.mMatch.mCamera.getZoom()),
                fmt("camera        ", vCam),
                fmt("mouse mondo   ", vMouseWorld),
                "cella          " + mCell,
                "di turno       " + this.mMatch.mSquads.describeActive(),
                String.format(Locale.ROOT, "vento          %.1f   energia acqua %.0f", this.mMatch.fWind, this.mMatch.mWater.energy()),
                String.format(Locale.ROOT, "aria           %s %d di %d%s", this.mMatch.mClimate.id().isEmpty() ? "-" : this.mMatch.mClimate.id(),
                        this.mMatch.mAmbient.visible(), this.mMatch.mAmbient.count(), this.mMatch.mAmbient.gusting() ? "  folata" : ""),
                String.format(Locale.ROOT, "luce ambiente  %.2f", Settings.map().ambientLight()),
                String.format(Locale.ROOT, "corpi          %d (svegli %d)  splash %d", this.mMatch.mWorld.getEntityCount(),
                        PhysicsQueries.awakeCount(this.mMatch.mWorld), this.mMatch.mWaterSystem.splashCount()),
                String.format(Locale.ROOT, "particelle     gocce %d  bolle %d  anelli %d  scartate %d",
                        this.mMatch.mParticles.count(ParticleSystem.Kind.DROP), this.mMatch.mParticles.count(ParticleSystem.Kind.BUBBLE),
                        this.mMatch.mParticles.count(ParticleSystem.Kind.RING), this.mMatch.mParticles.droppedCount()),
                String.format(Locale.ROOT, "effetti        fuoco %d  fumo %d  scintille %d  braci %d",
                        this.mMatch.mParticles.count(ParticleSystem.Kind.FIRE),
                        this.mMatch.mParticles.count(ParticleSystem.Kind.SMOKE) + this.mMatch.mParticles.count(ParticleSystem.Kind.DUST),
                        this.mMatch.mParticles.count(ParticleSystem.Kind.SPARK), this.mMatch.mSmolder.count())));
        for (int t = 0; t < Settings.teams().size(); t++) l.add(String.format("%-14s ", Settings.teams().get(t).name()) + this.mMatch.mSquads.describeHealth(t));
        return l;
    }

    private static String fmt(String mLabel, Vector2D vPos) {
        return String.format(Locale.ROOT, "%s %.1f, %.1f", mLabel, vPos.getX(), vPos.getY());
    }
}
