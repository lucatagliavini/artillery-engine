# Standard di Codice

## Linguaggio e JDK

- **Java 25** — usare features moderne dove appropriato
  - Records per DTO immutabili
  - Sealed classes per gerarchie chiuse
  - Pattern matching (`instanceof`, `switch`)
  - Text blocks per stringhe multiriga
- **Librerie esterne** oltre JavaFX 25: solo per leggere i dati (Jackson in `lib/`); grafica, fisica e audio nativi

## Naming

| Tipo | Convenzione | Esempio |
|------|-------------|---------|
| Classi | PascalCase | `GameContainer`, `RigidBody` |
| Metodi | camelCase prefisso azione | `onUpdate()`, `getCamera()`, `addComponent()` |
| Campi/variabili oggetto | prefisso `m` | `mGameLoop`, `mWorld` |
| Campi/variabili `double`/`float` | prefisso `f` | `fDeltaTime`, `fAlpha` |
| Vettori | prefisso `v` | `vGravity` |
| Costanti static | UPPER_SNAKE | `WINDOW_WIDTH`, `UPS` |
| Pacchetti | lowercase | `math.physics.world` |

## Commenti

- **Italiano** per commenti e documentazione
- Javadoc su metodi pubblici non ovvi
- Nessun commento per codice auto-esplicativo
- TODO marcati esplicitamente: `// TODO: [descrizione]`

## Struttura Metodi (GameState)

- `onInitialize()` — setup iniziale (chiamato una volta)
- `onLoading()` — caricamento risorse
- `onHandleInputs(double fDeltaTime)` — lettura input
- `onUpdate(double fDeltaTime)` — logica/fisica, dt in secondi
- `onRender(double fAlpha)` — rendering, alpha ∈ [0,1] per interpolazione
- `get*()` / `set*()` — accessori

## Geometria

- Coordinate mondo: **Y positivo verso il BASSO** (come lo schermo; la gravità è `+y`)
- Vettori: `Vector2D` (double) per geometria, `Vector2i` (int) per griglia

## Settings

Ogni valore configurabile va in `Settings.java` come `public static final`.
Non duplicare costanti tra classi.

## Test

- Nessun JUnit: test manuali eseguibili da `main()`
  (es. `ecs/EcsTest.java`)
- Test di rendering: visivo (non automatizzato)

## Thread Safety

- Il game loop gira sul **JavaFX Application Thread**
- Nessun multithreading introdotto senza discussione esplicita

## Risorse

- Texture/sprite in `resources/textures/`
- Mappe in `resources/maps/`
- Caricate tramite `TextureLoader.java`
- Nessun path assoluto hardcoded (usare ClassLoader o path relativo)
