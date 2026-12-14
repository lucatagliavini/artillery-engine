# M0 — Fondamenta pulite: Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** Ripulire il codice ereditato, correggere i 3 difetti noti e mettere le fondamenta
del nuovo motore: logger su file, configurazione da `.properties`, risoluzione virtuale con
scaling FIT, mouse in coordinate virtuali/mondo, stato `MatchState` vuoto con overlay F3.

**Architecture:** `math` torna puro Java (niente JavaFX). `core.log.Log` e
`core.config.ConfigLoader` sono statici/semplici e senza dipendenze. `Settings` carica
`resources/config/game.properties` in un record `GameSettings` prima di
`Application.launch`. Un `Viewport` (pura matematica) calcola scala+offset FIT; `Renderer2D`
lo applica a ogni frame; `MouseInput` lo usa per convertire finestra → virtuale e
`Camera2D` converte virtuale → mondo.

**Tech Stack:** Java 25, OpenJFX 25.0.2, nessuna libreria esterna. Test = classi con `main()`.

**Spec:** `docs/superpowers/specs/2026-12-14-artillery-engine-design.md` (sez. 4, 5.0, 5.10, 6, 9.M0)

## Global Constraints

- Java 25; solo JDK + JavaFX 25.0.2; **nessuna libreria esterna, niente JUnit**.
- Commenti e messaggi di log in **italiano**; naming da `docs/specs/CODING_STANDARDS.md`
  (prefissi `m` oggetti, `f` double, `v` vettori, `n`/`i` int, `b`/`is` boolean).
- Asse Y verso il basso; unità pixel; tempo in secondi.
- `Settings` è l'unico punto d'accesso alla configurazione.
- **Non rimuovere né modificare** `src/math/physics/**`, `src/math/collision/**`,
  `ecs/components/PhysicsBodyComponent`, `ecs/systems/PhysicsSystem` (solo `MathUtils` cambia).
- `ecs.EcsTest` deve restare verde dopo ogni task.
- Commit per task, identità git già configurata nel repo; messaggi in stile Conventional
  Commits, terminati da `Co-Authored-By: Claude Opus 5.5 <noreply@anthropic.com>`.

### Comandi comuni (Git Bash)

```bash
JFX="C:/Program Files/Java/OpenJFX/javafx-sdk-25.0.2/lib"
# build completa:
rm -rf out/build && javac -d out/build -cp "$JFX/*" $(find src -name "*.java")
# eseguire un test (headless, nessuna finestra):
java -ea -cp "out/build;$JFX/*" tests.<NomeTest>
# avviare il gioco:
java -ea --module-path "$JFX" --add-modules javafx.controls -cp out/build Main
```

Test nuovi: package `tests` in `src/tests/`. Ogni test ha `public static void runAllTests()`
che lancia `AssertionError` al primo fallimento e stampa `TUTTI I TEST <NOME> PASSATI`,
più un `main` che lo chiama. `tests.RunAllTests` li chiama tutti (incluso `ecs.EcsTest`).

## Review Focus

1. **Finestra minimizzata / dimensione 0** → `Viewport.resize` ignora larghezze o altezze ≤ 0
   (mantiene l'ultima scala valida): nessuna divisione per zero (test in Task 4).
2. **Mouse nelle bande nere** → coordinate virtuali clampate ai bordi dell'area di gioco,
   nessuna eccezione (test in Task 4).
3. **`game.properties` o cartella config assente** → tutti i default + WARN, il gioco parte
   (test in Task 3).
4. **Cartella `logs/` assente o non scrivibile** → creata; se non si può, ERROR su console e
   si continua senza file (test in Task 2).
5. **Valori numerici fuori range o non numerici** (`render.virtualWidth=0`, `loop.ups=abc`)
   → default + ERROR con chiave e valore (test in Task 3).

---

### Task 1: Rimozione codice morto e `math` puro

**Files:**
- Delete: `src/graphics/Pixel.java`, `src/graphics/ScreenPoint.java`, `src/inputs/ActionState.java`,
  `resources/textures/**`, `resources/maps/**`
- Modify: `src/math/MathUtils.java`, `src/core/GameCanvas.java`, `src/core/GameContainer.java`,
  `src/inputs/MouseInput.java`, `src/Main.java`
- Create: `src/tests/MathUtilsTest.java`, `src/tests/RunAllTests.java`

**Interfaces:**
- Produces: `MathUtils` senza `initMath`, senza riferimenti a `core.*`/`graphics.*`;
  `sin/cos` validi dal caricamento della classe. `tests.RunAllTests.main`.

- [ ] **Step 1: Scrivi `tests.MathUtilsTest`** con:
  - `testSinCosWithoutInit`: senza chiamare nulla, `|MathUtils.sin(PI/2) - 1| < 1e-3`,
    `|MathUtils.cos(0) - 1| < 1e-3`, `|MathUtils.sin(PI)| < 1e-3`.
  - `testVectorRotateWithoutInit`: `new Vector2D(1,0)` ruotato di `PI/2` (metodo di rotazione
    esistente di `Vector2D`) → `(≈0, ≈1)` con tolleranza 1e-3.
  - `testClampAndMap`: `clamp(5,0,3)==3`, `map(5,0,10,0,100)==50`.
  E `tests.RunAllTests` che chiama `MathUtilsTest.runAllTests()` e `ecs.EcsTest.runAllTests()`.
- [ ] **Step 2: Verifica che fallisca**
  `javac -d out/mathonly $(find src/math -name "*.java") src/tests/MathUtilsTest.java`
  (**senza** JavaFX nel classpath). Expected: errore di compilazione su `core.GameContainer`.
- [ ] **Step 3: Implementa**
  - `MathUtils`: tabelle sin/cos costruite in un blocco `static { }`; rimuovi campi statici
    `mGameContainer/mGameWindow/mGameCanvas/mCanvasTexture`, `initMath`, `BSP_EPSILON`,
    `BSP_CONVEXITY_THRESHOLD`, `isWallFacingCamera`, `sceneToTextureCoords`, gli import
    `core.*`/`graphics.*`.
  - `GameCanvas`: rimuovi `mWritableImage`, `mPixelWriter`, `mTexture`, `clearCanvas()`,
    `onRender()`, `getTexture()`; resta il canvas con `setImageSmoothing(false)` e
    `getGraphicsContext()`. Costruttore senza argomenti.
  - `GameContainer.onInitialize`: togli `MathUtils.initMath(this)`.
  - `MouseInput.onMouseMoved`: temporaneamente `mMousePosition = scene coords` (Task 5 la
    sostituisce col viewport). `onMouseScroll`: **accumula** (`mScrollDelta +=`) invece di
    sovrascrivere.
  - `Main`: rimuovi `new GameContainer()` inutilizzato.
  - Elimina i file elencati.
- [ ] **Step 4: Verifica**
  Ripeti il comando dello Step 2 → compila; `java -ea -cp out/mathonly tests.MathUtilsTest` →
  `TUTTI I TEST MATHUTILS PASSATI`. Poi build completa + `tests.RunAllTests` → entrambi i
  messaggi PASSATI. Avvio del gioco: la demo attuale parte senza eccezioni.
- [ ] **Step 5: Commit** — `refactor: rimuove codice morto e rende math indipendente da JavaFX`

---

### Task 2: Logger `core.log.Log`

**Files:**
- Create: `src/core/log/LogLevel.java`, `src/core/log/LogCategory.java`, `src/core/log/Log.java`,
  `src/tests/LogTest.java`
- Modify: `src/tests/RunAllTests.java`, `src/states/GameStateManager.java`,
  `src/resources/TextureLoader.java`, `.gitignore` (aggiungi `logs/`)

**Interfaces:**
- Produces:
  - `enum LogLevel { TRACE, DEBUG, INFO, WARN, ERROR, OFF }`
  - `enum LogCategory { CORE, CONFIG, RENDER, INPUT, TERRAIN, PHYSICS, CHAR, WEAPON, MATCH, CAMERA, HUD }`
  - `final class Log` (tutto statico):
    - `static void configure(LogLevel fDefault, Map<LogCategory, LogLevel> mOverrides, Path logDirOrNull)`
    - `static void setGameTimeSupplier(DoubleSupplier mSupplier)` (default: `() -> 0.0`)
    - `static void trace/debug/info/warn(LogCategory, String)`, `static void error(LogCategory, String)`,
      `static void error(LogCategory, String, Throwable)`
    - `static boolean isEnabled(LogCategory, LogLevel)`
    - `static String formatLine(LocalDateTime, LogLevel, LogCategory, double fGameTime, String)` (package-visible o public, per i test)
    - `static void shutdown()`

Regole:
- Formato riga, esatto: `yyyy-MM-dd'T'HH:mm:ss.SSS [LEVEL] [CATEGORY] t=<s>s <msg>` con
  livello allineato a 5 caratteri, categoria a 7, tempo `%.3f` in `Locale.ROOT`.
  Es.: `2026-12-14T10:15:02.113 [INFO ] [MATCH  ] t=12.350s Turno 3`.
- Console: WARN/ERROR su `System.err`, il resto su `System.out`.
- Prima di `configure`: livello INFO, solo console, ma le righe abilitate sono **bufferizzate**
  e scritte nel file appena `configure` lo apre (così i WARN della config finiscono nel file).
- `configure` con `logDir`: crea la cartella se manca; se esiste `engine.log` lo rinomina in
  `engine.prev.log` (sovrascrivendo); apre `engine.log` nuovo; flush a ogni riga. Se fallisce:
  ERROR su console e prosegue senza file.
- Livello effettivo di una categoria = override se presente, altrimenti default.

- [ ] **Step 1: Scrivi `tests.LogTest`**:
  - `testFormatLine`: `formatLine(LocalDateTime.of(2026,12,14,10,15,2,113_000_000), INFO, MATCH, 12.35, "Turno 3")`
    equals `"2026-12-14T10:15:02.113 [INFO ] [MATCH  ] t=12.350s Turno 3"`.
  - `testLevelFiltering`: `configure(INFO, Map.of(PHYSICS, TRACE), null)` → `isEnabled(MATCH, DEBUG)==false`,
    `isEnabled(MATCH, WARN)==true`, `isEnabled(PHYSICS, TRACE)==true`; con `OFF` default nulla è abilitato.
  - `testFileAndRotation`: dir temporanea (`Files.createTempDirectory`); prima di configure
    `Log.warn(CONFIG, "pre-configure")`; `configure(INFO, Map.of(), dir)`; `Log.info(CORE, "prima")`;
    `shutdown`; `configure` di nuovo sulla stessa dir; `Log.info(CORE, "seconda")`; `shutdown` →
    `engine.prev.log` contiene `pre-configure` e `prima`, `engine.log` contiene `seconda` e non `prima`.
  - `testUnwritableDir`: `configure` con una `logDir` che è un **file** esistente → nessuna
    eccezione, `Log.info` successivo non lancia.
- [ ] **Step 2: Verifica che fallisca** (build: `Log` non esiste).
- [ ] **Step 3: Implementa** `LogLevel`, `LogCategory`, `Log` come da Interfaces. Sostituisci i
  `System.out/err.println` in `GameStateManager` (categoria `CORE`) e `TextureLoader`
  (`RENDER`) con `Log`. Aggiungi `logs/` a `.gitignore`. Aggiungi `LogTest` a `RunAllTests`.
- [ ] **Step 4: Verifica** — build + `java -ea -cp "out/build;$JFX/*" tests.RunAllTests` → tutti PASSATI.
- [ ] **Step 5: Commit** — `feat: logger su console e file con categorie e livelli`

---

### Task 3: Configurazione (`ConfigLoader`, `GameSettings`, `Settings`)

**Files:**
- Create: `src/core/config/ConfigLoader.java`, `src/core/config/GameSettings.java`,
  `resources/config/game.properties`, `src/tests/ConfigTest.java`
- Modify: `src/core/Settings.java`, `src/core/GameLoop.java`, `src/core/GameWindow.java`,
  `src/core/GameContainer.java`, `src/Main.java`, `src/tests/RunAllTests.java`

**Interfaces:**
- Consumes: `Log`, `LogLevel`, `LogCategory` (Task 2).
- Produces:
  - `final class ConfigLoader`:
    - `static ConfigLoader load(Path file)` — file assente → WARN `CONFIG` e proprietà vuote
    - `String getString(String key, String def)`
    - `int getInt(String key, int def, int min, int max)`
    - `double getDouble(String key, double def, double min, double max)`
    - `boolean getBoolean(String key, boolean def)` — accetta solo `true`/`false` (case-insensitive)
    - `<E extends Enum<E>> E getEnum(String key, Class<E> type, E def)` — case-insensitive
    - `Map<String, String> effectiveValues()` — chiave → valore effettivamente usato (ordinata)
    - Chiave mancante → WARN `CONFIG` `"Chiave mancante '<key>', uso default <def>"`.
      Valore non parsabile o fuori `[min,max]` → ERROR `CONFIG` `"Valore non valido '<key>'='<raw>', uso default <def>"`.
  - `record GameSettings(String windowTitle, int virtualWidth, int virtualHeight, int windowWidth, int windowHeight, boolean windowResizable, boolean windowFullscreen, double ups, boolean debug, boolean debugOverlay, LogLevel logLevel, Map<LogCategory, LogLevel> logLevelOverrides, boolean logToFile)`
  - `final class Settings`:
    - `static final Path DEFAULT_CONFIG_DIR = Path.of("resources", "config")`
    - `static GameSettings load(Path configDir, Path logDirOrNull)` — legge `game.properties`,
      chiama `Log.configure(...)` (con `logDirOrNull` solo se `logToFile`), logga INFO `CONFIG`
      ogni valore effettivo, memorizza e restituisce
    - `static GameSettings get()` — `IllegalStateException` se `load` non è stato chiamato

Chiavi di `game.properties` (valore di default; range):

| Chiave | Default | Range / valori |
|---|---|---|
| `window.title` | `Artillery Engine [v1.0-alpha]` | — |
| `render.virtualWidth` | 1280 | 320–7680 |
| `render.virtualHeight` | 720 | 180–4320 |
| `window.width` | 1280 | 320–7680 |
| `window.height` | 720 | 180–4320 |
| `window.resizable` | true | |
| `window.fullscreen` | false | |
| `loop.ups` | 120 | 30–1000 |
| `debug` | true | |
| `debug.overlay` | false | |
| `log.level` | INFO | `LogLevel` |
| `log.level.<CATEGORIA>` | (assente) | `LogLevel`, una per categoria, opzionale: assente = nessun WARN |
| `log.file` | true | |

Il file `resources/config/game.properties` contiene tutte le chiavi con i default e un commento
in italiano per ognuna. (I file `map`, `team1/2`, `weapons` della sez. 5.10 vengono creati
nelle milestone che li leggono: M1, M3, M4.)

- [ ] **Step 1: Scrivi `tests.ConfigTest`** (dir temporanee, `Log.configure(INFO, Map.of(), null)`):
  - `testDefaultsWhenFileMissing`: `Settings.load(dirVuota, null)` → `virtualWidth()==1280`,
    `ups()==120.0`, `logLevel()==INFO`, `windowResizable()==true`.
  - `testValuesFromFile`: file con `render.virtualWidth=1920`, `window.fullscreen=TRUE`,
    `log.level=debug`, `log.level.PHYSICS=TRACE` → valori letti; `logLevelOverrides().get(PHYSICS)==TRACE`.
  - `testInvalidValues`: `render.virtualWidth=0`, `loop.ups=abc`, `window.resizable=forse`,
    `log.level=LOUD` → tutti default (1280, 120.0, true, INFO).
  - `testEffectiveValues`: `ConfigLoader.load(file)` con `loop.ups=60`; dopo `getInt("loop.ups",120,30,1000)`
    e `getInt("render.virtualWidth",1280,320,7680)`, `effectiveValues()` contiene `loop.ups=60` e
    `render.virtualWidth=1280`.
  - `testGetBeforeLoad`: chiamata a `get()` in un processo dove `load` non è avvenuto → testare
    via un metodo package-visible `Settings.resetForTests()` che azzera lo stato, poi `get()`
    lancia `IllegalStateException`.
- [ ] **Step 2: Verifica che fallisca** (build: classi mancanti).
- [ ] **Step 3: Implementa** come da Interfaces. Poi collega:
  - `Main.main`: `Settings.load(Path.of(System.getProperty("engine.configDir", "resources/config")), Path.of("logs"))`
    prima di `Application.launch`; log INFO `CORE` di avvio.
  - `GameLoop`: `mUpdateTime = 1.0 / Settings.get().ups()`.
  - `GameWindow`/`GameContainer`: usano `Settings.get()` per titolo e dimensioni iniziali;
    rimuovi da `Settings` le vecchie costanti `WINDOW_*`, `CANVAS_*`, `UPS`, `WINDOW_TITLE`.
  - `GameContainer.stop()` (override di `Application.stop`): `Log.shutdown()`.
- [ ] **Step 4: Verifica** — build + `tests.RunAllTests` tutti PASSATI; avvio del gioco →
  `logs/engine.log` esiste e contiene una riga `[CONFIG ]` per ogni chiave della tabella.
- [ ] **Step 5: Commit** — `feat: configurazione da game.properties con default e validazione`

---

### Task 4: `Viewport` FIT e conversioni della `Camera2D`

**Files:**
- Create: `src/graphics/renderer2d/Viewport.java`, `src/tests/ViewportTest.java`
- Modify: `src/graphics/renderer2d/Camera2D.java`, `src/tests/RunAllTests.java`

**Interfaces:**
- Produces:
  - `final class Viewport` (nessun import JavaFX):
    - `Viewport(int virtualWidth, int virtualHeight)` — finestra iniziale = virtuale (scala 1, offset 0)
    - `void resize(double windowWidth, double windowHeight)` — `scale = min(w/vw, h/vh)`,
      `offsetX = (w - vw*scale)/2`, `offsetY = (h - vh*scale)/2`; se `w <= 0 || h <= 0` non cambia nulla
    - `double getScale()`, `getOffsetX()`, `getOffsetY()`; `int getVirtualWidth()`, `getVirtualHeight()`
    - `Vector2D windowToVirtual(double wx, double wy)` — clampato a `[0,vw]×[0,vh]`
    - `Vector2D virtualToWindow(double vx, double vy)`
    - `boolean isInsideGameArea(double wx, double wy)`
  - `Camera2D` (aggiunte, con `Math.sin/cos` esatti, non le tabelle):
    - `Vector2D worldToScreen(double wx, double wy, double viewportW, double viewportH)` — stessa
      trasformazione di `applyTransform`
    - `Vector2D screenToWorld(double sx, double sy, double viewportW, double viewportH)` — inversa

- [ ] **Step 1: Scrivi `tests.ViewportTest`**:
  - `testFitWider`: `Viewport(1280,720)`, `resize(1920,1200)` → `scale==1.5`, `offsetX==0`, `offsetY==60`.
  - `testFitTaller`: `resize(1000,1000)` → `scale==0.78125`, `offsetX==0`, `offsetY==218.75`.
  - `testRoundTrip`: dopo `resize(1920,1200)`, `virtualToWindow(640,360)` == `(960,600)`;
    `windowToVirtual(960,600)` == `(640,360)`.
  - `testLetterboxClamp`: dopo `resize(1920,1200)`, `windowToVirtual(10,10)` == `(≈6.67, 0)`
    (y clampato), `isInsideGameArea(10,10)==false`, `isInsideGameArea(960,600)==true`.
  - `testZeroSizeIgnored`: `resize(1920,1200)` poi `resize(0,0)` e `resize(800,-1)` → `scale==1.5` invariata.
  - `testCameraRoundTrip`: `Camera2D(100,50,2.0)` con `setAngle(0.3)`;
    `screenToWorld(worldToScreen(321,-77,1280,720), 1280,720)` == `(321,-77)` entro 1e-6;
    camera `(640,360,1.0)` angolo 0 → `screenToWorld(0,0,1280,720)` == `(0,0)`.
  Tolleranza uguaglianze 1e-9 salvo dove indicato.
- [ ] **Step 2: Verifica che fallisca** (build: `Viewport` mancante).
- [ ] **Step 3: Implementa** `Viewport` e i due metodi di `Camera2D`.
- [ ] **Step 4: Verifica** — build + `tests.RunAllTests` tutti PASSATI.
- [ ] **Step 5: Commit** — `feat: viewport con scaling FIT e conversioni schermo-mondo della camera`

---

### Task 5: Finestra ridimensionabile, rendering FIT, mouse e fullscreen

**Files:**
- Modify: `src/core/GameWindow.java`, `src/core/GameCanvas.java`, `src/core/GameContainer.java`,
  `src/core/GameLoop.java`, `src/graphics/renderer2d/Renderer2D.java`, `src/inputs/MouseInput.java`,
  `src/inputs/InputManager.java`, `src/states/PlayState.java` (solo per adattarlo al nuovo costruttore; viene eliminato nel Task 6)

**Interfaces:**
- Consumes: `Viewport`, `Camera2D.screenToWorld` (Task 4), `Settings.get()` (Task 3), `Log`.
- Produces:
  - `GameWindow.getViewport(): Viewport`
  - `Renderer2D(GraphicsContext gc, Viewport viewport)`; `Renderer2D.getViewport()`
  - `MouseInput(Scene, Viewport)`; `getMousePosition()` = coordinate **virtuali**;
    `getWindowPosition()` = coordinate finestra; `Vector2D getWorldPosition(Camera2D)`
  - `InputManager(GameWindow)` passa il viewport al `MouseInput`
  - `GameLoop.getMeasuredFps()`, `getMeasuredUps()` (int, aggiornati ogni secondo),
    `getGameTime()` (double, `nUpdates * dt`)

Comportamento:
- `GameWindow`: root `Pane`; canvas con larghezza/altezza **legate** a quelle della scena;
  a ogni cambio → `viewport.resize(w,h)` e log DEBUG `RENDER` con scala e offset.
- `GameContainer.start`: `stage.setResizable(windowResizable)`, `stage.setFullScreen(windowFullscreen)`,
  `stage.setFullScreenExitHint("")`; binding `F11` → `TOGGLE_FULLSCREEN` letto in `onUpdate`
  (log INFO `RENDER`); `Log.setGameTimeSupplier(mGameLoop::getGameTime)`.
- `Renderer2D.begin(argb)`: clear dell'intero canvas in nero `0xFF000000` (bande), `save`,
  `translate(offsetX, offsetY)`, `scale(scale, scale)`, clip al rettangolo `0,0,vw,vh`,
  riempimento sfondo `argb` su `vw×vh`. `end()`: `restore` della trasformazione del frame
  + assert esistente. Il conteggio `nSaveDepth` resta quello di push/pop dell'utente.
- `Renderer2D.pushCamera`: usa `vw, vh` del viewport (non le dimensioni del canvas).
- `MouseInput.onMouseMoved`: posizione finestra = scene coords; posizione = `viewport.windowToVirtual`.

- [ ] **Step 1: Implementa** quanto sopra. Nessun nuovo test automatico (la matematica è già
  coperta dal Task 4); verifica visiva allo Step 2.
- [ ] **Step 2: Verifica**
  - build + `tests.RunAllTests` tutti PASSATI.
  - avvio: la demo si vede proporzionata; ridimensionando la finestra (più larga, più alta)
    compaiono bande nere e nulla si deforma; F11 alterna fullscreen; `logs/engine.log` contiene
    le righe `[RENDER ]` di resize e fullscreen, nessuna eccezione.
- [ ] **Step 3: Commit** — `feat: finestra ridimensionabile con scaling FIT, fullscreen F11 e mouse virtuale`

---

### Task 6: `MatchState` con scena di prova e overlay F3

**Files:**
- Create: `src/states/MatchState.java`, `src/core/debug/DebugOverlay.java`
- Delete: `src/states/PlayState.java`
- Modify: `src/core/GameContainer.java`

**Interfaces:**
- Consumes: `Renderer2D(gc, viewport)`, `MouseInput.getWorldPosition`, `GameLoop.getMeasuredFps/Ups`,
  `Settings.get().debugOverlay()`, `Log`.
- Produces:
  - `MatchState extends GameState`, nome `"MATCH_STATE"`, contiene un `World` ECS vuoto e una
    `Camera2D` centrata su `(vw/2, vh/2)` zoom 1 (mondo = virtuale all'avvio).
  - `DebugOverlay`: `void toggle()`, `boolean isVisible()`, `void draw(Renderer2D r, List<String> lines)`
    — riquadro semitrasparente in basso a sinistra, in coordinate virtuali, testo monospace.

Scena di prova (sostituisce la demo; serve a verificare M0 a vista):
- sfondo `0xFF1A1A2E`; griglia mondo ogni 64 px; rettangolo di bordo dell'area virtuale
  (`0,0,vw,vh`, in coordinate schermo virtuali);
- marcatore (cerchio rosso, raggio 6) sulla **posizione mondo del mouse**;
- overlay F3 (stato iniziale da `debug.overlay`) con righe: `FPS`, `UPS`, `entity`,
  `mouse finestra`, `mouse virtuale`, `mouse mondo`, `scala viewport`.
- log: INFO `MATCH` a init/loading; DEBUG `INPUT` al toggle F3.

- [ ] **Step 1: Implementa** `DebugOverlay`, `MatchState`; `GameContainer` registra
  `MatchState` al posto di `PlayState`; elimina `PlayState`.
- [ ] **Step 2: Verifica**
  - build + `tests.RunAllTests` tutti PASSATI.
  - avvio: griglia e bordo visibili; il marcatore rosso sta **esattamente** sotto il cursore in
    finestra normale, ridimensionata e in fullscreen; nelle bande nere il marcatore si ferma al
    bordo; F3 mostra/nasconde l'overlay con FPS ≈ refresh del monitor e UPS ≈ 120.
  - `logs/engine.log`: config effettiva, transizione in `MATCH_STATE`, toggle F3, zero
    `[ERROR]` e zero stack trace.
- [ ] **Step 3: Commit** — `feat: MatchState con scena di prova e overlay di debug F3`

---

### Task 7: Documentazione e chiusura M0

**Files:**
- Modify: `CLAUDE.md`, `docs/user/README.md`, `docs/superpowers/specs/2026-12-14-artillery-engine-design.md` (stato → "approvato, M0 completata")
- Create: `docs/sessions/SESSION_2026-12-14.md` (dal template)

- [ ] **Step 1: Aggiorna** `CLAUDE.md` (struttura package con `core/log`, `core/config`,
  `core/debug`, `tests/`; comandi di build/test/avvio della sezione "Comandi comuni"; dove
  sono i log e come filtrarli, es. `grep "\[PHYSICS\]" logs/engine.log`), `docs/user/README.md`
  (configurazione `game.properties`, F3, F11, log), file di sessione.
- [ ] **Step 2: Verifica finale** — build pulita da zero, `tests.RunAllTests` tutti PASSATI,
  avvio senza errori nel log.
- [ ] **Step 3: Commit e tag** — `docs: chiusura milestone M0`, poi `git tag m0`.
