package states;

import core.Settings;
import core.config.CharacterSettings;
import core.config.ExplosionSettings;
import core.config.PhysicsSettings;
import core.config.TeamSettings;
import core.config.TerrainMaterial;
import core.config.WaterSettings;
import core.config.WeaponRules;
import effects.ExplosionEffects;
import effects.HitEffects;
import effects.LightMap;
import effects.LightSources;
import effects.ParticleRenderer;
import effects.ParticleSprites;
import effects.ParticleSystem;
import effects.RocketTrail;
import effects.Smolder;
import effects.climate.AmbientField;
import effects.climate.AmbientRenderer;
import effects.climate.ClimateDef;
import effects.climate.ClimateSprites;
import core.log.Log;
import core.log.LogCategory;
import ecs.Entity;
import ecs.World;
import ecs.components.CharacterComponent;
import ecs.components.TransformComponent;
import ecs.components.VelocityComponent;
import ecs.systems.DebrisSpinSystem;
import ecs.systems.ExplosionSystem;
import ecs.systems.ExplosionSystem.Explosion;
import ecs.systems.LifetimeSystem;
import ecs.systems.MotionSystem;
import ecs.systems.PhysicsEvents;
import ecs.systems.PhysicsQueries;
import ecs.systems.RenderSystem;
import ecs.systems.TerrainCollisionSystem;
import ecs.systems.WaterSystem;
import game.Bodies;
import game.damage.DamageSystem;
import game.character.CharacterCommand;
import game.weapon.AircraftSystem;
import game.weapon.ProjectileSystem;
import game.weapon.TeamArsenal;
import game.weapon.WeaponCatalog;
import game.weapon.WeaponCommand;
import game.weapon.WeaponDef;
import game.weapon.WeaponSystem;
import game.character.CharacterControllerSystem;
import game.character.CharacterStateSystem;
import game.character.RiseRules;
import game.character.PlayerControls;
import game.match.MatchFlow;
import game.match.MatchRules;
import game.team.SpawnPlanner;
import game.team.Squads;
import game.team.TurnFlow;
import graphics.Texture;
import graphics.hud.DamageNumbers;
import graphics.hud.EndScreen;
import graphics.hud.IntroBanner;
import graphics.hud.MatchHud;
import graphics.hud.TurnArrow;
import graphics.hud.WeaponHud;
import graphics.puppet.CharacterRenderSystem;
import graphics.puppet.PuppetCast;
import graphics.puppet.RiseLayout;
import graphics.renderer2d.Camera2D;
import graphics.renderer2d.CameraController;
import graphics.renderer2d.CameraShake;
import graphics.renderer2d.IntroCamera;
import graphics.renderer2d.ParallaxBackground;
import graphics.renderer2d.Renderer2D;
import graphics.renderer2d.SettleCamera;
import graphics.renderer2d.ShotCamera;
import graphics.renderer2d.StrikeCamera;
import graphics.renderer2d.Viewport;
import graphics.weapon.Blasts;
import graphics.weapon.WeaponArt;
import graphics.weapon.WeaponRenderSystem;
import graphics.weapon.WeaponSprites;
import math.Vector2D;
import resources.TextureLoader;
import terrain.TerrainGenerator;
import terrain.TerrainMask;
import terrain.TerrainQuery;
import terrain.TerrainRenderer;
import terrain.TerrainTile;
import water.WaterRenderer;
import water.WaterSurface;

import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.OptionalLong;
import java.util.Random;

/**************************************************************************
 * Stato della partita. Mappa procedurale distruttibile, acqua dinamica con
 * particelle, squadre e corpi fisici (ECS), luci. Comandi di prova, overlay e script
 * di debug stanno in MatchDebug.
 */
public class MatchState extends GameState {

    public static final String STATE_NAME = "MATCH_STATE";
    /** Raggio del cratere che da' il tremolio massimo (px). */
    private static final double FULL_SHAKE_RADIUS = 80.0;
    private static final String TERRAIN_ATLAS = "terrains/terrain_atlas.png";

    protected Renderer2D mRenderer;
    protected Camera2D mCamera;
    protected CameraController mCameraController;
    protected StrikeCamera mStrikeCamera;
    protected ShotCamera mShotCamera;
    protected SettleCamera mSettleCamera;
    /** Ultimo punto colpito nel turno; null = nessuno. */
    private Vector2D vLastHit = null;
    protected World mWorld;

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
    /** Sprite delle particelle; la polvere ha il colore del terreno, uguale per tutte le mappe. */
    protected final Map<ParticleSprites.Art, Texture[]> mSprites = new EnumMap<>(ParticleSprites.Art.class);
    /** Buio e luci dello schermo; null = giorno pieno (light.ambient=1), nessun calcolo. */
    protected LightMap mLightMap;
    protected double fWind = 0.0;
    /** Neve, sabbia, foglie... attorno alla camera; il clima resta lo stesso sulla mappa nuova. */
    protected ClimateDef mClimate;
    protected double fClimateIntensity;
    protected AmbientField mAmbient;
    private AmbientRenderer mAmbientRenderer;

    protected PhysicsEvents mEvents;
    /** Come ci si rialza dopo un volo; le prove possono imporre un'animazione. */
    protected final RiseRules mRiseRules = new RiseRules(Settings.animations());
    protected Squads mSquads;
    protected TurnFlow mTurnFlow;
    protected MatchFlow mMatchFlow;
    /** Regole della partita in vigore; con uno script di prova niente presentazione, vento casuale o tempo che scade. */
    protected MatchRules mMatchRules;
    protected WeaponSystem mWeapons;
    /** Immagini delle armi: non dipendono dalla mappa. */
    protected WeaponArt mWeaponArt;
    /** Animazioni delle esplosioni in corso. */
    private Blasts mBlasts;
    /** Pezzi dei personaggi: non dipendono dalla mappa. */
    protected PuppetCast mCast;
    protected PlayerControls mPlayerControls;
    /** Comando per il personaggio di turno, letto dagli input e consumato dallo step. */
    protected CharacterCommand mCommand = CharacterCommand.NONE;
    /** Comando delle armi; categoria e rotella restano in attesa fino al primo step utile, come il salto. */
    protected WeaponCommand mWeaponCommand = WeaponCommand.NONE;

    /** Punto dello schermo verso cui si guarda lontano; null = nessuno sguardo. */
    private Vector2D vLook = null;
    private boolean bLooking = false;

    protected WaterSystem mWaterSystem;
    protected ExplosionSystem mExplosions;
    protected DamageSystem mDamage;
    private DamageNumbers mDamageNumbers;
    private TurnArrow mTurnArrow;
    /** Presentazione in corso; null = nessuna. */
    private IntroCamera mIntro = null;
    private MatchHud mHud;
    protected Smolder mSmolder;
    private RocketTrail mRocketTrail;
    protected CameraShake mCameraShake;
    /** Step di simulazione da saltare (fermo immagine). */
    protected int nHitStopSteps = 0;
    /** Tempo dallo spawn in attesa di assestamento; negativo = niente in attesa. */
    protected double fSettleTime = -1.0;

    protected MatchDebug mDebug;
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
        this.mPlayerControls = new PlayerControls(this.mKeyInput, this.mMouseInput, this.mCamera);
        this.mDebug = new MatchDebug(this);
        this.mMatchRules = this.mDebug.scripted() ? Settings.match().forScript() : Settings.match();

        this.mTerrainTile = this.loadTerrainTile(Settings.map().material());
        // Se manca il file resta il colore del cielo (l'errore e' gia' nel log).
        if (!Settings.map().background().isEmpty()) {
            this.mBackgroundImage = TextureLoader.loadBackground(Settings.map().background());
        }
        this.mCast = PuppetCast.load(Settings.teams());
        RiseLayout.warmUp(Settings.teams().getFirst().members().getFirst());
        this.mWeaponArt = WeaponArt.load(Settings.weapons(), Settings.WEAPONS_DIR, Settings.character().height());
        this.mBlasts = new Blasts(Settings.WEAPONS_DIR, Settings.character().height());
        this.mBlasts.preload(ExplosionSystem.DEFAULT_STYLE);
        for (WeaponDef d : Settings.weapons().all()) this.mBlasts.preload(d.explosion());
        this.mClimate = Settings.climate();
        this.fClimateIntensity = Settings.map().climateIntensity();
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
    void generateMap(long nNewSeed) {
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
        if (this.mSprites.isEmpty()) {
            int iDust = this.mTerrainRenderer.dustColor() & 0xFFFFFF;
            for (ParticleSprites.Art a : ParticleSprites.Art.values()) this.mSprites.put(a, ParticleSprites.load(a, iDust));
        }
        this.mParticleRenderer = new ParticleRenderer(mWaterSettings, this.mSprites);
        this.mParticles = new ParticleSystem(mWaterSettings.particlesMax(), nNewSeed);
        this.mParticles.fillAmbientBubbles(this.mWater, this.mMask);
        this.buildWorld();
        this.mCameraController.setWorldBounds(nWidth, nHeight);
        this.mCameraController.setTargetZoom(1.0);
        this.mStrikeCamera = new StrikeCamera(this.mCameraController, mViewport.getVirtualWidth(), mViewport.getVirtualHeight());
        this.mShotCamera = new ShotCamera(this.mCameraController);
        this.mSettleCamera = new SettleCamera(this.mCameraController, mViewport.getVirtualWidth(), mViewport.getVirtualHeight());
        this.vLastHit = null;
        this.mCameraController.frameBottom();
        this.setClimate(this.mClimate, this.fClimateIntensity);
        Log.info(LogCategory.MATCH, "Mappa pronta (seed " + nNewSeed + ")");
    }

    /** Riempie l'aria con gli elementi di un clima; quelli di prima spariscono. */
    void setClimate(ClimateDef d, double fIntensity) {
        if (this.mAmbientRenderer == null || d != this.mClimate) {
            this.mAmbientRenderer = new AmbientRenderer(ClimateSprites.loadAll(Settings.CLIMATES_DIR, d));
        }
        this.mClimate = d;
        this.fClimateIntensity = fIntensity;
        Viewport mViewport = this.mRenderer.getViewport();
        this.mAmbient = new AmbientField(d, mViewport.getVirtualWidth(), mViewport.getVirtualHeight(), fIntensity, this.nSeed);
    }

    /** Nuovo mondo ECS per la mappa corrente: i corpi della mappa precedente spariscono. */
    private void buildWorld() {
        PhysicsSettings mPhysics = Settings.physics();
        this.mEvents = new PhysicsEvents();
        this.mBlasts.clear();
        CharacterSettings mCharacter = Settings.character();
        this.mWaterSystem = new WaterSystem(this.mWater, this.mParticles, this.mMask, Settings.water(), mPhysics, this.mEvents);
        ExplosionSettings mSettings = Settings.explosion();
        // Generatori separati: gli effetti non cambiano la sequenza casuale della fisica.
        this.mExplosions = new ExplosionSystem(this.mMask, mSettings, new Random(this.nSeed),
                this.mTerrainRenderer::dustColor, this::onExplosion, this.mEvents);
        this.mSmolder = new Smolder(mSettings.smolderPoints(), mSettings.smolderTime(), new Random(this.nSeed));
        this.mRocketTrail = new RocketTrail();
        this.mCameraShake = new CameraShake(mSettings.shake(), new Random(this.nSeed));
        this.nHitStopSteps = 0;
        this.mWorld = new World();
        this.mWorld.registerSystem(this.mEvents);
        this.mWorld.registerSystem(new CharacterControllerSystem(this.mMask, mCharacter,
                this::commandFor));
        this.mWorld.registerSystem(new MotionSystem(mPhysics, () -> this.fWind));
        this.mWorld.registerSystem(new TerrainCollisionSystem(this.mMask, mPhysics, this.mEvents));
        this.mWorld.registerSystem(this.mWaterSystem);
        this.mWorld.registerSystem(new ProjectileSystem(this.mEvents, this.mExplosions, mCharacter.height()));
        this.mWorld.registerSystem(this.mExplosions);
        this.mDamage = new DamageSystem(this.mEvents, this.mExplosions, Settings::damage, mCharacter.height(), Settings.teams().size());
        this.mWorld.registerSystem(this.mDamage);
        this.mDamageNumbers = new DamageNumbers();
        this.mTurnArrow = new TurnArrow();
        this.mIntro = null;
        this.mWorld.registerSystem(new CharacterStateSystem(mCharacter, this.mEvents, () -> this.mSquads.active(), this.mRiseRules));
        this.mWorld.registerSystem(new DebrisSpinSystem());
        this.mWorld.registerSystem(new LifetimeSystem());
        this.mWorld.registerSystem(new CharacterRenderSystem(this.mRenderer, this.mCamera, () -> this.mSquads.active(), mCharacter,
                this.mCast, this.mMask, () -> this.mGameContainer.getGameLoop().getGameTime(), this::heldWeapon));
        this.mWorld.registerSystem(new WeaponRenderSystem(this.mRenderer, this.mCamera, this.mWeaponArt, mCharacter.height()));
        this.mWorld.registerSystem(new RenderSystem(this.mRenderer));
        this.mSquads = this.createSquads(mCharacter);
        this.mHud = new MatchHud(this.mSquads, Settings.teams(), this.mCast);
        this.mTurnFlow = new TurnFlow(Settings.weaponRules().settleTimeout());
        this.mMatchFlow = new MatchFlow(this.mSquads, this.mTurnFlow, this.mMatchRules, Settings.weaponRules().settleTimeout(), this.nSeed,
                this::setWind, this.mDamage::dealt);
        // I trucchi accesi restano anche sulla mappa nuova.
        WeaponRules mRules = this.mWeapons == null ? Settings.weaponRules() : this.mWeapons.rules();
        this.mWeapons = new WeaponSystem(this.mSquads, createArsenals(), this.mTurnFlow, mRules, mCharacter, this.mMask,
                this.mExplosions, this.mEvents, () -> this.mWeaponCommand, () -> this.mCommand.aimX(), () -> this.fWind,
                d -> this.mWeaponArt.of(d).barrel());
        // Dopo CharacterControllerSystem, che sta nello stesso stage.
        this.mWorld.registerSystem(this.mWeapons);
        this.mWorld.registerSystem(new AircraftSystem(this.mMask));
        this.mCommand = CharacterCommand.NONE;
        this.mDebug.onNewWorld(this.nSeed);
        this.fSettleTime = 0.0;
    }

    /** Inventario iniziale di ogni squadra: le armi di default, piu' quella personale del suo capitano. */
    private static List<TeamArsenal> createArsenals() {
        WeaponCatalog mCatalog = Settings.weapons();
        List<WeaponDef> mStart = mCatalog.defaults(Settings.weaponRules());
        return Settings.teams().stream().map(t -> new TeamArsenal(mStart, mCatalog.captainWeapon(t.captainWeapon()))).toList();
    }

    /** Arma da disegnare in mano a chi e' di turno. */
    private CharacterRenderSystem.Held heldWeapon() {
        WeaponDef d = this.mWeapons.selected();
        if (d == null) return null;
        WeaponSprites s = this.mWeaponArt.of(d);
        // Lanciata la granata, la mano resta vuota fino al turno dopo.
        if (s.leavesHand() && this.mTurnFlow.phase() != TurnFlow.Phase.AIMING) return null;
        return new CharacterRenderSystem.Held(s, this.mWeapons.shotAge());
    }

    private void drawHud() {
        boolean bOver = this.mMatchFlow.phase() == MatchFlow.Phase.FINE_PARTITA, bIntro = this.mIntro != null;
        WeaponDef d = this.mWeapons.selected();
        if (d != null && !bOver && !bIntro) WeaponHud.draw(this.mRenderer, d, this.mWeaponArt.of(d), this.mWeapons.ammo(), this.mWeapons.charge());
        WeaponRules r = this.mWeapons.rules();
        this.mHud.draw(this.mRenderer, this.mMatchFlow.timeLeft(), this.mTurnFlow.windowLeft(), r);
        if (bIntro) IntroBanner.draw(this.mRenderer, Settings.teams().get(this.mSquads.activeTeam()));
        if (bOver) EndScreen.draw(this.mRenderer, Settings.teams(), this.mMatchFlow.winner(), new int[] {this.mDamage.dealt(0), this.mDamage.dealt(1)});
    }

    private void drawTurnArrow() {
        Entity e = this.mSquads.active();
        if (e == null) return;
        Vector2D v = this.position(e);
        this.mTurnArrow.draw(this.mRenderer, this.mCamera,
                new Vector2D(v.getX(), v.getY() + Bodies.CHARACTER_RADIUS - Settings.character().height()), this.mSquads.color(this.mSquads.activeTeam()));
    }

    private CharacterCommand commandFor(Entity e) {
        if (!e.equals(this.mSquads.active())) return CharacterCommand.NONE;
        return this.mTurnFlow.allowed(this.mCommand);
    }

    private Squads createSquads(CharacterSettings mCharacter) {
        List<TeamSettings> mTeams = Settings.teams();
        int nPerTeam = mTeams.stream().mapToInt(t -> t.members().size()).max().orElse(0);
        return new Squads(this.mWorld, mTeams, SpawnPlanner.plan(this.mMask, this.mWater.restY(), mCharacter.spawnMode(), nPerTeam,
                mCharacter.spawnDistance(), mCharacter.spawnArea(), Bodies.CHARACTER_RADIUS, new Random(this.nSeed)), mCharacter);
    }

    /** Effetti di un'esplosione gia' eseguita (cratere e spinta sono fatti). */
    private void onExplosion(Explosion e, int nRemoved) {
        if (nRemoved > 0) {
            this.mTerrainRenderer.scorch(e.x(), e.y(), e.radius());
            this.mSmolder.ignite(this.mMask, this.mWater, e.x(), e.y(), e.radius());
            this.updateSolidPercent();
        }
        ExplosionEffects.emit(this.mParticles, this.mWater, e.x(), e.y(), e.radius(), nRemoved > 0);
        // Nel liquido bastano gli spruzzi.
        if (!this.mWater.isUnderwater(e.x(), e.y())) {
            this.mBlasts.add(e.style(), e.x(), e.y(), e.radius(), this.mGameContainer.getGameLoop().getGameTime());
        }
        this.vLastHit = new Vector2D(e.x(), e.y());
        this.fSettleTime = 0.0;
        // Il buco di un colpo diretto non scuote lo schermo.
        if (e.push() <= 0) return;
        this.mCameraShake.add(Math.min(1.0, e.radius() / FULL_SHAKE_RADIUS));
        this.nHitStopSteps = (int) Math.round(Settings.explosion().hitStop() * Settings.get().ups());
    }

    @Override
    public void onHandleInputs(double fDeltaTime) {
        this.mDebug.handleInputs(fDeltaTime);
        // Un salto premuto durante il fermo immagine aspetta il primo step utile.
        CharacterCommand mRead = this.mPlayerControls.read();
        this.mCommand = mRead.withJump(mRead.jump() || this.mCommand.jump());
        WeaponCommand mWeapon = this.mPlayerControls.readWeapon();
        this.mWeaponCommand = mWeapon.keepEvents(this.mWeaponCommand);
        this.vLook = this.mPlayerControls.readLook();
        if (this.mPlayerControls.readConfirm()) this.confirm();
    }

    @Override
    public void onUpdate(double fDeltaTime) {
        long nStart = System.nanoTime();
        this.mDebug.runScript(this.mGameContainer.getGameLoop().getGameTime());
        this.mCommand = this.mDebug.overrideCommand(this.mCommand, fDeltaTime);
        this.mWeaponCommand = this.mDebug.overrideWeapon(this.mWeaponCommand, fDeltaTime);
        this.playIntro(fDeltaTime);
        this.followActive();
        this.mShotCamera.update(WeaponSystem.thrownShot(this.mWorld));
        if (this.mStrikeCamera.update(this.mWeapons.choosingStrike() || WeaponSystem.strikeInbound(this.mWorld), this::strikeTarget,
                WeaponSystem.strikeBombs(this.mWorld), fDeltaTime)) this.centerOnActive();
        this.followSettling();
        this.lookAhead(this.mIntro != null ? null : this.mDebug.overrideLook(this.vLook));
        this.mCameraController.update(fDeltaTime);
        this.mCameraShake.update(fDeltaTime);
        Vector2D vCamera = this.mCamera.getPosition();
        this.mAmbient.step(fDeltaTime, this.fWind, vCamera.getX(), vCamera.getY(), this.mCamera.getZoom());
        if (this.nHitStopSteps > 0) {
            this.nHitStopSteps--;
        } else {
            this.mWorld.update(fDeltaTime);
            this.mDamageNumbers.step(fDeltaTime);
            for (PhysicsEvents.Event e : this.mEvents.all()) {
                if (e instanceof PhysicsEvents.Hurt h) this.mDamageNumbers.add(h);
                if (e instanceof PhysicsEvents.Struck h) {
                    HitEffects.emit(this.mParticles, this.mWater, h.x(), h.y(), h.dirX(), h.dirY());
                    this.vLastHit = new Vector2D(h.x(), h.y());
                }
            }
            CharacterCommand mUsed = this.mCommand;
            this.mCommand = this.mCommand.withJump(false);
            this.mWeaponCommand = this.mWeaponCommand.held();
            boolean bProjectiles = WeaponSystem.projectilesAlive(this.mWorld) > 0;
            if (this.mMatchFlow.step(this.mWorld, this.mEvents.all(), bProjectiles, this.mWeapons.rules().infiniteTime(), fDeltaTime)) this.showActive();
            this.mTurnArrow.step(this.mTurnFlow.allowed(mUsed), this.mWeapons.charge(), this.mTurnFlow.phase() == TurnFlow.Phase.AIMING, fDeltaTime);
            if (this.mMatchFlow.phase() == MatchFlow.Phase.PRESENTAZIONE && this.mIntro == null) this.startIntro();
            this.mSmolder.step(fDeltaTime, this.mParticles, this.mMask, this.mWater);
            this.mRocketTrail.step(fDeltaTime, this.mWorld, this.mParticles, this.mWater);
            this.checkSettled(fDeltaTime);
        }
        this.mHud.step(fDeltaTime);
        this.fUpdateMs = ema(this.fUpdateMs, (System.nanoTime() - nStart) / 1e6);
    }

    /**
     * La camera segue il personaggio di turno solo mentre si muove, anche nella caduta iniziale: da fermo la si sposta a mano. Dopo lo sparo resta
     * sul punto colpito fino al cambio di turno, anche se l'esplosione sbalza chi ha sparato.
     */
    private void followActive() {
        if (!this.mTurnFlow.canAct() && this.mMatchFlow.phase() != MatchFlow.Phase.CADUTA) return;
        Entity e = this.mSquads.active();
        if (e == null) return;
        CharacterComponent c = this.mWorld.getComponent(e, CharacterComponent.class);
        if (c.bWalking || c.state != CharacterComponent.State.GROUNDED) this.centerOnActive();
    }

    /** Sposta la vista verso il mouse; all'inizio dello sguardo l'obiettivo torna su chi gioca, se tocca ancora a lui. */
    private void lookAhead(Vector2D vMouse) {
        if (vMouse != null && !this.bLooking && this.mTurnFlow.canAct()) this.centerOnActive();
        this.bLooking = vMouse != null;
        Viewport mViewport = this.mRenderer.getViewport();
        double k = Settings.camera().lookAhead();
        if (vMouse == null) this.mCameraController.look(0, 0);
        else this.mCameraController.look(k * (vMouse.getX() - mViewport.getVirtualWidth() / 2.0),
                k * (vMouse.getY() - mViewport.getVirtualHeight() / 2.0));
    }

    /** Finito il turno, in vista il punto colpito e chi vola via; l'incursione e il colpo in volo hanno gia' la loro camera. */
    private void followSettling() {
        boolean bSettling = this.mMatchFlow.phase() == MatchFlow.Phase.ASSESTAMENTO && Double.isNaN(this.mWeapons.strikeX())
                && WeaponSystem.thrownShot(this.mWorld) == null;
        if (!bSettling) return;
        List<Vector2D> lFlying = new ArrayList<>();
        this.mWorld.view(CharacterComponent.class, TransformComponent.class).forEach((e, c, t) -> {
            if (c.state == CharacterComponent.State.GROUNDED) return;
            lFlying.add(t.vPosition);
            lFlying.add(SettleCamera.ahead(t.vPosition, this.mWorld.getComponent(e, VelocityComponent.class).vVelocity));
        });
        this.mSettleCamera.update(true, this.vLastHit, lFlying);
    }

    /** La camera e' stata mossa a mano: chi la stava guidando la lascia al giocatore. @param bZoomOnly solo lo zoom: il colpo in volo si segue ancora */
    void releaseCameras(boolean bZoomOnly) {
        if (!bZoomOnly) this.mShotCamera.release();
        this.mStrikeCamera.release();
        this.mSettleCamera.release();
    }

    /** La squadra che comincia, poi tutta la mappa. */
    private void startIntro() {
        Viewport mViewport = this.mRenderer.getViewport();
        List<Vector2D> lTeam = this.mSquads.alive(this.mSquads.activeTeam()).stream().map(this::position).toList();
        this.mIntro = new IntroCamera(this.mCameraController, lTeam, this.position(this.mSquads.active()), this.mMask.width(),
                mViewport.getVirtualWidth(), mViewport.getVirtualHeight());
    }

    /** Avanza la presentazione; spazio o click la saltano, e quella pressione non arriva alle armi. */
    private void playIntro(double fDeltaTime) {
        if (this.mIntro == null) return;
        if (this.mWeaponCommand.firePressed()) this.mIntro.skip();
        this.mWeaponCommand = this.mWeaponCommand.held();
        if (!this.mIntro.step(fDeltaTime)) return;
        this.mIntro = null;
        this.mMatchFlow.introDone();
        this.showActive();
    }

    /** La camera la muove la presentazione. */
    boolean cameraLocked() {
        return this.mIntro != null;
    }

    private Vector2D position(Entity e) {
        return this.mWorld.getComponent(e, TransformComponent.class).vPosition;
    }

    /** Invio: salta la presentazione, e a partita finita ne comincia un'altra. */
    void confirm() {
        if (this.mIntro != null) this.mIntro.skip();
        if (this.mMatchFlow.phase() != MatchFlow.Phase.FINE_PARTITA) return;
        Log.info(LogCategory.MATCH, "Partita nuova");
        this.generateMap(TerrainGenerator.resolveSeed(OptionalLong.empty()));
    }

    /** Regole complete anche con uno script di prova. */
    void useMatchRules() {
        this.mMatchRules = Settings.match();
        this.mMatchFlow.setRules(this.mMatchRules);
    }

    /** Punto dell'incursione, sul terreno; null se invece si e' cambiata arma. */
    private Vector2D strikeTarget() {
        double x = this.mWeapons.strikeX();
        if (Double.isNaN(x)) return null;
        // Sotto il bordo alto, che e' roccia.
        double fTop = Settings.map().borderThickness() + 1;
        return new Vector2D(x, Math.min(this.mWater.restY(), fTop + TerrainQuery.raycast(this.mMask, x, fTop, 0, 1, this.mMask.height())));
    }

    /** Comincia un turno: la camera lascia l'incursione e va sul personaggio nuovo, con la freccia. */
    private void showActive() {
        this.mTurnArrow.newTurn();
        this.mStrikeCamera.turnPassed();
        this.mSettleCamera.turnPassed();
        this.vLastHit = null;
        this.centerOnActive();
    }

    private void centerOnActive() {
        Entity e = this.mSquads.active();
        if (e == null) return;
        Vector2D vPos = this.position(e);
        this.mCameraController.moveTo(vPos.getX(), vPos.getY());
    }

    /** Passa il turno e porta la camera sul nuovo personaggio; fuori da un turno non fa nulla. */
    void nextCharacter() {
        if (this.mMatchFlow.skipTurn()) this.showActive();
    }

    /** Media mobile esponenziale per i tempi mostrati nell'overlay. */
    private static double ema(double fOld, double fNew) {
        return fOld * 0.95 + fNew * 0.05;
    }

    @Override
    public void onRender(double fAlpha) {
        long nStart = System.nanoTime();
        this.mRenderer.begin(Settings.map().colorSky());
        // Prima del tremolio, altrimenti le coordinate del mouse ballerebbero.
        List<String> mDebugLines = this.mDebug.overlayLines();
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
            this.mAmbientRenderer.drawBack(this.mRenderer, this.mAmbient);
            boolean bBubblesOnTop = Settings.water().bubblesOnTop();
            this.mRenderer.pushCamera(this.mCamera);
                this.mWaterRenderer.drawBack(this.mRenderer, fX0, fX1, fBottom);
                this.mTerrainRenderer.draw(this.mRenderer);
                this.mWorld.render(fAlpha);
                if (!bBubblesOnTop) this.mParticleRenderer.drawBubbles(this.mRenderer, this.mParticles);
                this.mWaterRenderer.drawFront(this.mRenderer, fX0, fX1, fBottom);
                if (bBubblesOnTop) this.mParticleRenderer.drawBubbles(this.mRenderer, this.mParticles);
                this.mParticleRenderer.drawSurfaceEffects(this.mRenderer, this.mParticles);
                this.mBlasts.draw(this.mRenderer, this.mCamera.getZoom() * mViewport.getScale(), this.mGameContainer.getGameLoop().getGameTime());
                this.mParticleRenderer.drawExplosions(this.mRenderer, this.mParticles);
            this.mRenderer.popCamera();
            this.mAmbientRenderer.drawFront(this.mRenderer, this.mAmbient, false);
            this.drawLight();
            this.mAmbientRenderer.drawFront(this.mRenderer, this.mAmbient, true);
            // Dopo il buio: i numeri si leggono anche di notte.
            this.mRenderer.pushCamera(this.mCamera);
            this.mDamageNumbers.draw(this.mRenderer);
            this.mRenderer.popCamera();
            this.drawTurnArrow();
            this.drawHud();

            this.mDebug.drawOverlay(this.mRenderer, mDebugLines);
        } finally {
            this.mCamera.setPosition(fCameraX, fCameraY);
            this.mRenderer.end();
        }
        this.fRenderMs = ema(this.fRenderMs, (System.nanoTime() - nStart) / 1e6);
        this.mDebug.savePendingShot();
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
        this.mRenderer.drawTexture(mTexture, 0, 0, this.mLightMap.drawWidth(), this.mLightMap.drawHeight());
    }

    /** Corpi appena creati: avvisa nel log quando si saranno fermati. */
    void watchSettling() {
        this.fSettleTime = 0.0;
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

    /** Vento della partita, da -1 a 1 a passi di 0.1. */
    void setWind(double fNewWind) {
        this.fWind = Math.max(-1.0, Math.min(1.0, Math.round(fNewWind * 10.0) / 10.0));
        this.mWater.setWind(this.fWind);
        Log.info(LogCategory.WATER, String.format(Locale.ROOT, "Vento: %.1f", this.fWind));
    }

    void updateSolidPercent() {
        this.fSolidPercent = 100.0 * this.mMask.solidCount() / ((double) this.mMask.width() * this.mMask.height());
    }
}
