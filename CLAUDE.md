# DukeEngine — CLAUDE.md

Game engine Java ispirato al Build Engine (Duke Nukem 3D). Rendering 3D via BSP + raycasting, gestione stati, fisica, collisioni.

## Ambiente

| Voce | Valore |
|------|--------|
| JDK | **Java 25** |
| UI/Runtime | **OpenJFX (JavaFX) 25.0.2** — `C:\Program Files\Java\OpenJFX\javafx-sdk-25.0.2\lib` |
| IDE | IntelliJ IDEA (modulo `DukeEngine.iml`) |
| Output | `out/production/DukeEngine/` |
| Sorgenti | `src/` |
| Risorse | `resources/` (texture, mappe) |

## Struttura Packages

```
src/
├── Main.java                      # Entrypoint — lancia BSPTest poi GameContainer
├── core/                          # Loop, Canvas, Window, Container, Settings
│   ├── GameContainer.java         # Application JavaFX principale
│   ├── GameLoop.java              # Fixed-timestep loop (120 UPS)
│   ├── GameCanvas.java            # Pixel buffer (800×600)
│   ├── GameWindow.java            # JavaFX Stage wrapper
│   └── Settings.java              # Costanti globali (risoluzione, UPS)
├── states/                        # Pattern State Machine
│   ├── GameState.java             # Interfaccia astratta
│   ├── GameStateManager.java      # Gestione cambio stati
│   └── PlayState.java             # Stato di gioco principale
├── inputs/                        # Input system
│   ├── InputManager.java
│   ├── KeyInput.java / MouseInput.java
│   └── GameAction.java / ActionState.java
├── graphics/                      # Rendering
│   ├── renderer2d/                # Renderer 2D immediate-mode (attivo)
│   │   ├── Renderer2D.java        # API disegno su GraphicsContext JavaFX
│   │   └── Camera2D.java          # Camera mondo 2D (posizione/zoom/rotazione)
│   ├── Texture.java               # Texture con WrapMode/FilterMode
│   ├── Pixel.java
│   └── ScreenPoint.java
├── ecs/                            # Entity-Component-System
│   ├── Entity.java / Component.java / ComponentStore.java
│   ├── World.java                 # registry entity/componenti + scheduler stage
│   ├── Stage.java / GameSystem.java
│   ├── View.java / EntityConsumer.java / EntityBiConsumer.java
│   ├── components/                # TransformComponent, ShapeRenderComponent, PhysicsBodyComponent
│   ├── systems/                   # PhysicsSystem (bridge math.physics), RenderSystem (bridge Renderer2D)
│   └── EcsTest.java                # test manuali (no JUnit)
├── math/                          # Libreria matematica custom
│   ├── Vector2D.java / Vector2i.java
│   ├── MathUtils.java             # Init richiesta prima del loop
│   ├── shape/                     # AABB, Circle, Polygon, Shape
│   ├── collision/                 # Broadphase + Narrowphase + Manifold
│   │   ├── broadphase/            # BruteForce, SweepAndPrune, SpatialGrid
│   │   └── narrowphase/          # CircleVsCircle, AABBvsAABB, ecc.
│   └── physics/                   # RigidBody, ForceGenerators, PhysicsWorld
└── resources/
    └── TextureLoader.java
```

## Costanti Chiave (Settings.java)

```java
WINDOW_WIDTH  = 1280
WINDOW_HEIGHT = 720
CANVAS_WIDTH  = 800    // buffer di rendering
CANVAS_HEIGHT = 600
UPS           = 120.0  // update per secondo
```

## Architettura Runtime

```
Main.main()
  └─ Application.launch(GameContainer)
       └─ GameContainer.start(Stage)
            ├─ GameLoop (120 UPS fixed timestep)
            ├─ InputManager
            ├─ GameStateManager → PlayState
            └─ MathUtils.initMath()
```

## Rendering Pipeline (Renderer2D)

Renderer immediate-mode su `GraphicsContext` JavaFX (no pixel buffer). Spec completa:
`docs/specs/2026-07-08-renderer2d-design.md`.

1. `Renderer2D.begin(argbBackground)` — clear frame
2. `pushCamera(camera)` → disegno mondo (shapes/testo/texture) → `popCamera()`
3. Disegno HUD in coordinate schermo (fuori dal blocco camera)
4. `Renderer2D.end()` — assert push/pop bilanciati

Il vecchio pipeline BSP (`Renderer3D`, `world/duke/**`) e il renderer raycasting tile-based
(`RendererPseudo3D`, `graphics/renderer/**`, `world/raycast/**`, `math/raycast/**`, `objects/**`)
sono stati rimossi a favore di `Renderer2D`.

## Problemi Noti (da non ignorare)

| Severità | Problema | File |
|----------|----------|------|
| MEDIA | `NarrowphaseDispatcher` referenzia `AABBVsAABB` ma la classe si chiama `AABBvsAABB` (case mismatch) — compile error se si compila tutto `src/` | `math/collision/narrowphase/NarrowphaseDispatcher.java` |
| BASSA | Variabile `mActive` shadowata nel for-each (`for (Shape mActive : mActive)`) | `math/collision/broadphase/SweepAndPruneBroadphase.java` |

Entrambi isolati nel modulo `math/physics`/`math/collision`, non referenziati dal path di
runtime di `Main` — non bloccano l'esecuzione del gioco, solo una build a tappeto di `src/`.

## Docs

```
docs/
├── sessions/   # stato sessione (riprende lavoro precedente)
├── user/       # documentazione utente in formato MD
└── specs/      # specifiche tecniche da rispettare durante sviluppo
```

## Regole di Sviluppo

- Linguaggio: **italiano** per commenti e documentazione
- Architettura: rispettare pattern esistenti (GameState, GameObject, ecc.)
- JVM: **Java 25** — usare features moderne (records, sealed, pattern matching)
- Nessuna libreria esterna oltre JavaFX — tutto custom
- Settings.java come unico punto di configurazione globale
