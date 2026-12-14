# DukeEngine — Standard di Codice

## Linguaggio e JDK

- **Java 25** — usare features moderne dove appropriato
  - Records per DTO immutabili
  - Sealed classes per gerarchie chiuse (es. BSPNode)
  - Pattern matching (`instanceof`, `switch`)
  - Text blocks per stringhe multiriga
- **Nessuna libreria esterna** oltre JavaFX 25

## Naming

| Tipo | Convenzione | Esempio |
|------|-------------|---------|
| Classi | PascalCase | `GameContainer`, `BSPLeafNode` |
| Metodi | camelCase prefisso azione | `onUpdate()`, `getCamera()`, `addWall()` |
| Campi istanza | `mNomeCampo` (prefisso `m`) | `mGameLoop`, `mTopClip` |
| Costanti static | UPPER_SNAKE | `WINDOW_WIDTH`, `NEAR_PLANE` |
| Pacchetti | lowercase | `world.duke.bsp` |

## Commenti

- **Italiano** per commenti e documentazione
- Javadoc su metodi pubblici non ovvi
- Nessun commento per codice auto-esplicativo
- TODO marcati esplicitamente: `// TODO: [descrizione]`

## Struttura Metodi

- `onUpdate(double dt)` — logica/fisica, dt in secondi
- `onRender(double alpha)` — rendering, alpha ∈ [0,1] per interpolazione
- `onInitialize()` — setup iniziale (chiamato una volta)
- `get*()` / `set*()` — accessori

## GameState Pattern

Ogni stato di gioco implementa `GameState`:
```java
public abstract class GameState {
    public abstract void onUpdate(double dt);
    public abstract void onRender(double alpha);
    public abstract void onEnter();
    public abstract void onExit();
}
```

## Geometria

- Coordinate mondo: Y positivo verso SU (sistema matematico standard)
- Vertici settori: **obbligatoriamente CCW**
- Unità: pixel arbitrari (nessuna scala fisica definita)
- Vettori: `Vector2D` (double) per geometria, `Vector2i` (int) per griglia

## Settings

Ogni valore configurabile va in `Settings.java` come `public static final`.
Non duplicare costanti tra classi.

## Test

- `BSPTest.runAllTests()` deve passare dopo ogni modifica al BSP
- Test di rendering: visivo (non automatizzato)
- Aggiungere test unitari in `BSPTest.java` per nuove feature BSP

## Thread Safety

- Il game loop gira sul **JavaFX Application Thread**
- Nessun multithreading introdotto senza discussione esplicita
- `GameCanvas` aggiornato solo in `onRender()`

## Risorse

- Texture in `resources/textures/`
- Mappe in `resources/maps/`
- Caricate tramite `TextureLoader.java`
- Nessun path assoluto hardcoded (usare ClassLoader o path relativo)

## Errori Noti — Non Rompere

1. `MathUtils.initMath(GameContainer)` deve essere chiamato **prima** del loop
2. `BSPTest.runAllTests()` deve essere chiamato **prima** di `Application.launch()`
3. Portali devono essere creati **bidirezionali** (Room1→Room2 E Room2→Room1)
4. Vertici portale devono essere **geometricamente allineati** tra i due settori
