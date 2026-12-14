package states;

import ecs.World;
import ecs.components.PhysicsBodyComponent;
import ecs.components.ShapeRenderComponent;
import ecs.components.TransformComponent;
import ecs.systems.PhysicsSystem;
import ecs.systems.RenderSystem;
import graphics.renderer2d.Camera2D;
import graphics.renderer2d.Renderer2D;
import math.Vector2D;
import math.physics.body.BodyType;
import math.physics.body.RigidBody;
import math.shape.AABB;
import math.shape.Circle;
import math.shape.Polygon;

public class PlayState extends GameState {

    protected Renderer2D mRenderer;
    protected Camera2D mCamera;
    protected World mWorld;

    // Riferimento diretto per far ruotare il quadrato demo (nessun system dedicato, YAGNI):
    protected TransformComponent mSquareTransform;

    /**
     * Costruttore dello state.
     *
     * @param mStateName
     */
    public PlayState(String mStateName) {
        super(mStateName);
    }

    /** Partiremo con l'inizializzazione del livello. */
    @Override
    public void onInitialize() {
        System.out.println("INFO: State " + this.getName() + " - INITIALIZING");
        this.setPhase(StatePhase.INITIALIZING);
        // Passiamo al loading:
        this.onLoading();
        System.out.println("INFO: State " + this.getName() + " - INITIALIZED");
        this.setPhase(StatePhase.INITIALIZED);
    }

    /** Metodo per il loading. */
    @Override
    public void onLoading() {
        System.out.println("INFO: State " + this.getName() + " - START LOADING");
        this.setPhase(StatePhase.LOADING);

        // Renderer 2D immediate-mode + camera mondo:
        this.mRenderer = new Renderer2D(this.mGameCanvas.getGraphicsContext(), this.mGameWindow.getViewport());
        this.mCamera = new Camera2D(0, 0, 1.0);

        // World ECS + system:
        this.mWorld = new World();
        this.mWorld.registerSystem(new PhysicsSystem());
        this.mWorld.registerSystem(new RenderSystem(this.mRenderer));
        this.createDemoEntities();

        // Fine LOADING:
        System.out.println("INFO: State " + this.getName() + " - LOADED");
        this.setPhase(StatePhase.LOADED);
    }

    /** Entity demo: quadrato rotante (solo visuale), cerchio dinamico (cade per gravita'),
     * triangolo statico — dimostra il bridge fisica-transform-rendering via ECS. */
    private void createDemoEntities() {
        // Quadrato rosso rotante al centro del mondo — nessuna fisica:
        var mSquare = this.mWorld.createEntity();
        this.mSquareTransform = new TransformComponent(new Vector2D(0, 0), 0.0, 1.0);
        this.mWorld.addComponent(mSquare, this.mSquareTransform);
        this.mWorld.addComponent(mSquare, new ShapeRenderComponent(
                new AABB(new Vector2D(0, 0), 80, 80), 0xFFE74C3C, true));

        // Cerchio verde — dinamico, cade per gravita':
        var mFallingCircle = this.mWorld.createEntity();
        RigidBody mCircleBody = new RigidBody(
                new Circle(new Vector2D(-150, -100), 50), BodyType.DYNAMIC,
                1.0, 1.0, 0.4, 0.2, 0.1, 0.1);
        this.mWorld.addComponent(mFallingCircle, new TransformComponent());
        this.mWorld.addComponent(mFallingCircle, new PhysicsBodyComponent(mCircleBody));
        this.mWorld.addComponent(mFallingCircle, new ShapeRenderComponent(
                new Circle(new Vector2D(0, 0), 50), 0xFF2ECC71, true));

        // Triangolo blu a destra — statico, solo visuale:
        var mTriangle = this.mWorld.createEntity();
        this.mWorld.addComponent(mTriangle, new TransformComponent(new Vector2D(150, 0), 0.0, 1.0));
        this.mWorld.addComponent(mTriangle, new ShapeRenderComponent(
                new Polygon(new Vector2D[]{
                        new Vector2D(0, -40),
                        new Vector2D(40, 40),
                        new Vector2D(-40, 40)
                }), 0xFF3498DB, true));
    }

    /** Gestione degli inputs. */
    public void onHandleInputs(double fDeltaTime) {
        // Nessun input nella demo.
    }

    /** Metodo obbligatorio per l'update. */
    @Override
    public void onUpdate(double fDeltaTime) {
        this.mSquareTransform.fRotation += fDeltaTime;
        this.mWorld.update(fDeltaTime);
    }

    /** Metodo per il rendering — World disegna le entity via RenderSystem, HUD fuori dalla camera. */
    @Override
    public void onRender(double fAlpha) {
        this.mRenderer.begin(0xFF1A1A2E);

        this.mRenderer.pushCamera(this.mCamera);
            this.mWorld.render(fAlpha);
        this.mRenderer.popCamera();

        // HUD in coordinate schermo, non risente della camera:
        this.mRenderer.setFillColor(0xFFFFFFFF);
        this.mRenderer.setFont("Arial", 14);
        this.mRenderer.drawText("DukeEngine — ECS demo", 16, 24);

        this.mRenderer.end();
    }
}
