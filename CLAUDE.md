# CLAUDE.md

Game engine 2D Java per un gioco di artiglieria a turni su terreno distruttibile (genere
"Worms-like"): fisica veloce e precisa, personaggi da sprite sheet, armi e mappe custom.
Il nome della cartella (`DukeEngine`) è storico: il vecchio motore Build-like è archiviato nel
tag git `pre-pivot-dukeengine`. **Specifiche del nuovo motore in fase di definizione**
(brainstorming) — vedi `docs/superpowers/specs/` quando presenti.

## Ambiente

| Voce | Valore |
|------|--------|
| JDK | **Java 25** |
| UI/Runtime | **OpenJFX (JavaFX) 25.0.2** — `C:\Program Files\Java\OpenJFX\javafx-sdk-25.0.2\lib` |
| IDE | IntelliJ IDEA (modulo `DukeEngine.iml`) |
| Output | `out/production/DukeEngine/` |
| Sorgenti | `src/` |
| Risorse | `resources/` (texture, mappe) |
| VCS | git locale, branch `main` (identità repo: config locale) |

## Codice esistente (riutilizzabile, da rivalutare con le nuove spec)

```
src/
├── Main.java                 # Entrypoint — Application.launch(GameContainer)
├── core/                     # GameLoop (fixed timestep 120 UPS), GameContainer, GameWindow, GameCanvas, Settings
├── states/                   # GameState, GameStateManager, PlayState (demo ECS)
├── inputs/                   # InputManager, KeyInput, MouseInput, GameAction, ActionState
├── graphics/renderer2d/      # Renderer2D immediate-mode su GraphicsContext + Camera2D
├── graphics/                 # Texture, Pixel, ScreenPoint
├── ecs/                      # ECS sparse-set: World, ComponentStore, Stage, GameSystem, View
│   ├── components/           # TransformComponent, ShapeRenderComponent, PhysicsBodyComponent
│   └── systems/              # PhysicsSystem, RenderSystem
├── math/                     # Vector2D/2i, MathUtils, shape/, collision/ (broad+narrowphase), physics/ (RigidBody, PhysicsWorld, ImpulseSolver)
└── resources/TextureLoader.java
```

Compilazione a tappeto di `src/` pulita. Qualunque file che importa `math.*` richiede JavaFX
sul classpath di compilazione (`math.Vector2D` → `MathUtils` → `core.*` → JavaFX).

## Docs

```
docs/
├── sessions/   # stato sessione (SESSION_TEMPLATE.md)
├── user/       # documentazione utente
├── specs/      # CODING_STANDARDS.md
└── superpowers/specs, plans  # design e piani di implementazione
```

## Regole di Sviluppo

- Linguaggio: **italiano** per commenti e documentazione
- Standard di codice: `docs/specs/CODING_STANDARDS.md`
- JVM: **Java 25** — usare features moderne (records, sealed, pattern matching)
- Nessuna libreria esterna oltre JavaFX — tutto custom
- Settings.java come unico punto di configurazione globale
- Asset di terze parti (es. sprite): verificarne la licenza; nomi, armi e grafica del gioco
  devono essere originali
