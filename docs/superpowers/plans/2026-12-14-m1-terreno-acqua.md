# M1 — Terreno (M1a) e acqua dinamica (M1b): Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** Mappa procedurale Perlin a maschera di pixel, distruttibile, disegnata con
aggiornamento parziale e navigabile con una camera smooth (M1a); acqua dinamica a molle con
splash, gocce, bolle e anelli, disegnata a due strati (M1b).

**Architecture:** Tutto ciò che è simulazione è puro Java e testabile headless:
`math.noise.PerlinNoise`, `terrain.TerrainMask`/`TerrainGenerator`, `water.WaterSurface`,
`effects.ParticleSystem`, `graphics.renderer2d.CameraController`. Il rendering
(`TerrainRenderer`, `WaterRenderer`, `ParticleRenderer`) legge quello stato e disegna con
`Renderer2D`. Terreno, acqua e particelle sono **risorse** possedute da `MatchState` (non
entity ECS); i sistemi ECS arrivano da M2. La configurazione di mappa vive in
`resources/config/map.properties`, letta da `Settings` come le altre.

**Tech Stack:** Java 25, OpenJFX 25.0.2, nessuna libreria esterna. Test = classi con `main()`.

**Spec:** `docs/superpowers/specs/2026-12-14-artillery-engine-design.md` (sez. 5.1, 5.2,
5.10, 5.11, 5.12, 6, 9.M1a, 9.M1b). Riferimento visivo dell'acqua: prototipo approvato
(parametri di default riportati nella sez. 5.11).

## Global Constraints

- Java 25; solo JDK + JavaFX 25.0.2; **nessuna libreria esterna, niente JUnit**.
- Commenti e messaggi di log in **italiano**; naming da `docs/specs/CODING_STANDARDS.md`
  (prefissi `m` oggetti, `f` double, `v` vettori, `n`/`i` int, `b`/`is` boolean).
- Asse Y verso il basso; unità pixel di mondo; tempo in secondi; passo fisso `1/ups`.
- `Settings` è l'unico punto d'accesso alla configurazione; nessun valore di gioco cablato
  (default nel codice solo come fallback di `ConfigLoader`).
- **Non rimuovere né modificare** `src/math/physics/**`, `src/math/collision/**`.
- Package `math`, `terrain`, `water`, `effects` **senza import JavaFX** (testabili headless);
  il disegno sta nelle classi `*Renderer`.
- Simulazioni deterministiche: stesso seed → stesso risultato (`java.util.Random`/
  `SplittableRandom` con seed esplicito, mai `Math.random()`).
- `tests.RunAllTests` (incluso `ecs.EcsTest`) verde dopo ogni task.
- Branch `m1-terreno-acqua` da `main`; commit per task in stile Conventional Commits,
  terminati da `Co-Authored-By: Claude Opus 5.5 <noreply@anthropic.com>`. Push con il git
  di WSL (credenziali `gh`), come in M0.

### Comandi comuni (Git Bash)

```bash
JFX="C:/Program Files/Java/OpenJFX/javafx-sdk-25.0.2/lib"
# build + tutti i test (headless):
rm -rf out/build && javac -d out/build -cp "$JFX/*" $(find src -name "*.java") && java -ea -cp "out/build;$JFX/*" tests.RunAllTests
# un solo test:
java -ea -cp "out/build;$JFX/*" tests.<NomeTest>
# gioco:
java -ea --enable-native-access=javafx.graphics --module-path "$JFX" --add-modules javafx.controls -cp out/build Main
```

Test nuovi in `src/tests/`, stesso schema di M0: `runAllTests()` che lancia `AssertionError`
al primo fallimento e stampa `TUTTI I TEST <NOME> PASSATI`, più `main`; aggiunti a
`RunAllTests`. Asserzioni con gli helper esistenti (`MathUtilsTest.assertNear`,
`LogTest.assertTrue`).

## Review Focus

1. **Cratere sul bordo o fuori mappa** (centro fuori, raggio ≤ 0, NaN, raggio enorme) →
   nessuna eccezione, `BEDROCK` intatto, rettangolo sporco clippato alla mappa (Task 3).
2. **Zoom out oltre la mappa** (vista più grande della mappa su un asse) → camera centrata
   su quell'asse, nessun tremolio, zoom limitato a "mappa intera visibile" (Task 6).
3. **Seed non valido in config** (`map.seed=abc`) → ERROR + seed casuale, sempre loggato
   per riprodurre la mappa (Task 1, Task 4).
4. **Parametri dell'acqua instabili** (`water.waveSpeed` enorme, `water.damping=0`, impulsi
   giganteschi) → `c` ridotto sotto il limite di stabilità con WARN, valori finiti e
   limitati, mai NaN (Task 8).
5. **Tante esplosioni d'acqua insieme** (centinaia di splash) → particelle limitate a
   `particles.max`, le eccedenze scartate e contate, nessun rallentamento né eccezione
   (Task 9).

---

## Parte M1a — Terreno

### Task 1: Configurazione di mappa e camera

**Files:**
- Create: `src/core/config/MapSettings.java`, `src/core/config/CameraSettings.java`,
  `resources/config/map.properties`
- Modify: `src/core/config/ConfigLoader.java`, `src/core/Settings.java`,
  `resources/config/game.properties`, `src/tests/ConfigTest.java`

**Interfaces:**
- Produces:
  - `ConfigLoader.getColor(String key, int defArgb)` → legge `#AARRGGBB` o `#RRGGBB`
    (alpha FF); altrimenti ERROR + default. `effectiveValues()` riporta il colore come `#AARRGGBB`.
  - `ConfigLoader.getOptionalLong(String key)` → `OptionalLong`: vuoto/assente =
    `OptionalLong.empty()` **senza WARN**; non numerico → ERROR `"Valore non valido ..."` + empty.
  - `record MapSettings(double widthScreens, double heightScreens, OptionalLong seed, int borderThickness, double groundBase, double groundAmplitude, double surfaceScale, int octaves, double persistence, double edgeFalloff, double caveScale, double caveThreshold, int caveMinDepth, int minChunkPixels, int grassThickness, int colorDirt, int colorDirtDeep, int colorGrass, int colorBedrock, int colorSky)`
    con `int mapWidth(int virtualW)` = `round(virtualW·widthScreens)` e
    `int mapHeight(int virtualH)` = `round(virtualH·heightScreens)`.
  - `record CameraSettings(double smoothing, double zoomMax, double zoomStep, double keyPanSpeed, int debugCarveRadius)`.
  - `Settings.map()`, `Settings.camera()` (stesso contratto di `get()`); `Settings.load`
    legge anche `map.properties` dalla stessa cartella e logga i valori effettivi.

`map.properties` (commentato in italiano):

| Chiave | Default | Range |
|---|---|---|
| `map.widthScreens` | 3.0 | 1–10 |
| `map.heightScreens` | 1.5 | 1–5 |
| `map.seed` | *(vuoto = casuale)* | long |
| `map.borderThickness` | 8 | 2–64 |
| `terrain.groundBase` | 0.55 | 0.1–0.9 (frazione d'altezza dall'alto della superficie media) |
| `terrain.groundAmplitude` | 0.40 | 0–0.8 |
| `terrain.surfaceScale` | 0.0025 | 0.0001–0.05 |
| `terrain.octaves` | 5 | 1–8 |
| `terrain.persistence` | 0.5 | 0.1–0.9 |
| `terrain.edgeFalloff` | 0.08 | 0–0.4 (frazione di larghezza in cui la costa scende verso il fondo) |
| `terrain.caveScale` | 0.006 | 0.0005–0.1 |
| `terrain.caveThreshold` | 0.30 | -1–1 (1 = nessuna cavità) |
| `terrain.caveMinDepth` | 40 | 0–1000 |
| `terrain.minChunkPixels` | 150 | 0–100000 |
| `terrain.grassThickness` | 4 | 0–32 |
| `terrain.colorDirt` / `colorDirtDeep` / `colorGrass` / `colorBedrock` | `#FF8A6440` / `#FF3E2A1A` / `#FF5FAE4A` / `#FF6B6B75` | colore |
| `map.colorSky` | `#FF1B2440` | colore |

`game.properties` aggiunge: `camera.smoothing=10` (1/s, 0.1–100), `camera.zoomMax=2.0`
(0.5–8), `camera.zoomStep=1.15` (1.01–2, fattore per scatto di rotella),
`camera.keyPanSpeed=900` (px schermo/s, 0–5000), `debug.carveRadius=40` (1–500).

- [ ] **Step 1: Test** in `ConfigTest`:
  - `testMapDefaults`: `Settings.load(dirVuota, null)` → `map().widthScreens()==3.0`,
    `map().seed().isEmpty()`, `map().mapWidth(1280)==3840`, `map().mapHeight(720)==1080`,
    `camera().zoomMax()==2.0`.
  - `testMapValues`: file con `map.seed=12345`, `terrain.colorGrass=#80112233`,
    `terrain.colorDirt=#445566` → `seed().getAsLong()==12345`, `colorGrass()==0x80112233`,
    `colorDirt()==0xFF445566`.
  - `testMapInvalid`: `map.seed=abc`, `terrain.colorGrass=verde`, `terrain.octaves=0` →
    seed vuoto, colore e ottave di default.
- [ ] **Step 2: Verifica** che fallisca (simboli mancanti).
- [ ] **Step 3: Implementa** come da Interfaces; crea `map.properties` con tutti i default.
- [ ] **Step 4: Verifica** suite verde.
- [ ] **Step 5: Commit** `feat(config): impostazioni di mappa e camera da map.properties`.

### Task 2: `PerlinNoise`

**Files:** Create `src/math/noise/PerlinNoise.java`, `src/tests/PerlinNoiseTest.java`

**Interfaces:**
- Produces `final class PerlinNoise`:
  - `PerlinNoise(long seed)` — permutazione di 256 elementi mescolata con `new Random(seed)`, duplicata a 512.
  - `double noise1(double x)`, `double noise2(double x, double y)` — Perlin classico
    (gradienti, fade `6t⁵−15t⁴+10t³`), valori in `[-1, 1]`, 0 sui punti interi del reticolo.
  - `double fbm1(double x, int octaves, double persistence)`, `double fbm2(double x, double y, int octaves, double persistence)`
    — somma di ottave (frequenza ×2, ampiezza ×persistence) **normalizzata** per la somma
    delle ampiezze → resta in `[-1, 1]`.

- [ ] **Step 1: Test** `PerlinNoiseTest`:
  - `testDeterministic`: due istanze con seed 42 → stessi valori su 1000 punti (1D e 2D).
  - `testSeedsDiffer`: seed 1 e 2 differiscono in almeno un punto su 100.
  - `testRange`: 100 000 campioni casuali di `noise1`, `noise2`, `fbm1(…,5,0.5)`,
    `fbm2(…,3,0.5)` in `[-1, 1]`.
  - `testLatticeZero`: `noise1(k)==0` e `noise2(k, j)==0` per interi.
  - `testContinuity`: `|noise1(x+1e-4) − noise1(x)| < 1e-2` su 1000 punti.
- [ ] **Step 2: Verifica** che fallisca.
- [ ] **Step 3: Implementa.**
- [ ] **Step 4: Verifica** suite verde.
- [ ] **Step 5: Commit** `feat(math): rumore di Perlin 1D/2D con fBm deterministico`.

### Task 3: `TerrainMask`

**Files:** Create `src/terrain/TerrainMask.java`, `src/terrain/IntRect.java`, `src/tests/TerrainMaskTest.java`

**Interfaces:**
- Produces:
  - `record IntRect(int x, int y, int w, int h)` con `IntRect union(IntRect)` e
    `IntRect clip(int width, int height)` (null se vuoto).
  - `final class TerrainMask`:
    - `static final byte EMPTY = 0, DIRT = 1, BEDROCK = 2`
    - `TerrainMask(int width, int height)` (tutto `EMPTY`), `width()`, `height()`
    - `byte get(int x, int y)` — fuori mappa: `BEDROCK` se `x<0 || x>=w || y<0`, `EMPTY` se `y>=h`
    - `void set(int x, int y, byte type)` — fuori mappa ignorato; marca sporca la cella
    - `boolean isSolid(int x, int y)` — `get(x,y) != EMPTY`
    - `int carveCircle(double cx, double cy, double r)` — `DIRT` → `EMPTY` per le celle
      il cui centro `(x+0.5, y+0.5)` dista ≤ r; `BEDROCK` intatto; ritorna le celle tolte;
      `r ≤ 0` o NaN/infinito in input → 0; marca sporco il bbox del cerchio clippato
    - `IntRect consumeDirtyRect()` — unione delle regioni sporche (null se nulla), poi azzera
    - `void markAllDirty()`
    - `long hash()` — FNV-1a 64 bit su larghezza, altezza e celle
    - `int solidCount()`

- [ ] **Step 1: Test** `TerrainMaskTest`:
  - `testOutOfBounds`: maschera 100×50 vuota → `isSolid(-1,10)`, `isSolid(100,10)`,
    `isSolid(10,-1)` veri; `isSolid(10,50)` falso.
  - `testCarveCircle`: maschera piena di `DIRT`; `carveCircle(50,25,10)` → celle con
    centro a distanza ≤ 10 vuote, `(50,36)` ancora piena (distanza 11.5); il valore di
    ritorno è uguale al numero di celle diventate `EMPTY`.
  - `testBedrockSurvives`: colonna `x=0` di `BEDROCK`; `carveCircle(0,25,20)` → colonna intatta.
  - `testDirtyRect`: dopo `consumeDirtyRect()` iniziale, `carveCircle(5,5,10)` →
    rettangolo `(0,0,16,16)` (bbox `[-5,15]` clippato); seconda chiamata → null.
  - `testDegenerateCarve`: `r=0`, `r=-3`, `cx=NaN`, centro `(-500,-500)` → ritorno 0,
    nessuna eccezione; `r=1e9` → svuota tutto il `DIRT` e solo quello.
  - `testHash`: due maschere uguali → stesso hash; una cella diversa → hash diverso.
- [ ] **Step 2: Verifica** che fallisca.
- [ ] **Step 3: Implementa** (`byte[]` riga per riga; il loop di carve scorre solo il bbox clippato).
- [ ] **Step 4: Verifica** suite verde.
- [ ] **Step 5: Commit** `feat(terrain): maschera di terreno distruttibile con crateri e regioni sporche`.

### Task 4: `TerrainGenerator`

**Files:** Create `src/terrain/TerrainGenerator.java`, `src/tests/TerrainGeneratorTest.java`

**Interfaces:**
- Consumes: `PerlinNoise` (Task 2), `TerrainMask` (Task 3), `MapSettings` (Task 1).
- Produces `final class TerrainGenerator`:
  - `static long resolveSeed(OptionalLong configured)` — presente → quel valore; vuoto →
    `System.nanoTime()` mescolato (SplitMix64)
  - `static TerrainMask generate(int width, int height, long seed, MapSettings s)`

Algoritmo (l'ordine conta per il determinismo):
1. `PerlinNoise p = new PerlinNoise(seed)`; superficie
   `sy(x) = H·groundBase + fbm1(x·surfaceScale, octaves, persistence)·H·groundAmplitude`.
2. Costa ai bordi: `t = min(x, W−1−x) / (W·edgeFalloff)`; se `t < 1`:
   `sy = lerp(H + 10, sy, smoothstep(t))` (la terra scende sotto il fondo verso i muri).
3. Cella `DIRT` se `y ≥ sy(x)`.
4. Cavità: per `y > sy(x) + caveMinDepth`, se
   `fbm2(x·caveScale + 1000, y·caveScale + 1000, 2, 0.5) > caveThreshold` → `EMPTY`.
5. Pezzi isolati: flood fill 4-connesso **iterativo** (stack `int[]`) su `DIRT`; componenti
   con meno di `minChunkPixels` celle → `EMPTY`.
6. Muri `BEDROCK` di spessore `borderThickness` a sinistra, destra e in alto, per tutta l'altezza.
7. INFO `TERRAIN`: `"Mappa generata: <W>x<H>, seed=<seed>, solido=<p>%, pezzi rimossi=<n>, <ms> ms"`.
8. `consumeDirtyRect()` prima di restituire (la maschera nuova parte pulita).

- [ ] **Step 1: Test** `TerrainGeneratorTest` (settings dai default di `MapSettings`, mappa 3840×1080):
  - `testSameSeedSameMap`: `generate(…,123,…).hash()` uguale due volte.
  - `testDifferentSeed`: seed 123 e 124 → hash diversi.
  - `testBorders`: per ogni `y`, celle `x < borderThickness` e `x ≥ W − borderThickness`
    sono `BEDROCK`; per ogni `x`, celle `y < borderThickness` sono `BEDROCK`.
  - `testHasLandAndSky`: almeno il 20% e al massimo l'80% delle celle interne è solido;
    la riga `y = borderThickness + 1` (sotto il muro alto) è `EMPTY` almeno al 90%.
  - `testNoSmallChunks`: flood fill sul risultato → nessuna componente `DIRT` sotto
    `minChunkPixels` (seed 7).
  - `testPerformance`: generazione 3840×1080 sotto i 3000 ms (il valore reale è loggato).
  - `testResolveSeed`: `resolveSeed(OptionalLong.of(5))==5`; due `resolveSeed(empty)` diversi.
- [ ] **Step 2: Verifica** che fallisca.
- [ ] **Step 3: Implementa.**
- [ ] **Step 4: Verifica** suite verde.
- [ ] **Step 5: Commit** `feat(terrain): generatore Perlin con coste, cavità e bordi indistruttibili`.

### Task 5: Aggiornamento parziale delle texture e `TerrainRenderer`

**Files:**
- Create: `src/terrain/TerrainRenderer.java`, `src/tests/TerrainRendererTest.java`
- Modify: `src/graphics/renderer2d/Renderer2D.java`, `src/tests/Renderer2DTest.java`

**Interfaces:**
- Produces:
  - `Renderer2D.updateTextureRegion(Texture tex, int x, int y, int w, int h)` — se la
    texture è in cache, riscrive nel `WritableImage` solo il rettangolo (clippato) con
    `PixelWriter.setPixels(x, y, w, h, IntArgbPre, pixels, y·W + x, W)`; se non è in cache
    non fa nulla (la creerà intera al prossimo draw).
  - `Renderer2D.getCachedImage(Texture tex)` → `WritableImage` o null (per test e debug).
  - `final class TerrainRenderer`:
    - `TerrainRenderer(TerrainMask mask, MapSettings s)` — crea la `Texture` e la riempie tutta
    - `Texture texture()`
    - `int colorAt(int x, int y)` — `EMPTY` → `0x00000000`; `BEDROCK` → `colorBedrock`;
      `DIRT` con una cella `EMPTY` entro `grassThickness` sopra → `colorGrass`; altrimenti
      `lerp(colorDirt, colorDirtDeep, y/H)` con variazione di luminosità ±8 da un hash
      intero di `(x, y)` (deterministica, "grana" del terreno). Colori opachi: già
      premoltiplicati.
    - `void sync(Renderer2D r)` — `consumeDirtyRect()`; se non null, espande di
      `grassThickness` in alto e in basso, ricalcola quei pixel e chiama `updateTextureRegion`;
      DEBUG `TERRAIN` con il rettangolo
    - `void draw(Renderer2D r)` — `sync(r)` poi `drawTexture(texture, 0, 0)` (coordinate mondo)

- [ ] **Step 1: Test**:
  - `Renderer2DTest.testUpdateTextureRegion`: texture 8×8 rossa, `drawTexture` (popola la
    cache), pixel `(2,2)` e `(6,6)` diventano blu nella `Texture`,
    `updateTextureRegion(tex,2,2,2,2)` → nell'immagine in cache `(2,2)` è blu, `(6,6)` ancora rosso.
    Regione fuori texture (`-5,-5,3,3`) → nessuna eccezione.
  - `TerrainRendererTest` (maschera 40×40: righe `y ≥ 20` `DIRT`, colonna `x=0` `BEDROCK`):
    `colorAt(10,10)==0`; `colorAt(10,20)==colorGrass`; `colorAt(10,39)` ≠ `colorGrass` e
    opaco; `colorAt(0,30)==colorBedrock`. Dopo `carveCircle(20,30,4)` e `sync` su un
    renderer headless (`Canvas`), il pixel `(20,30)` della texture è `0` e `(20,35)`
    (nuovo bordo superiore entro `grassThickness`) è `colorGrass`.
- [ ] **Step 2: Verifica** che fallisca.
- [ ] **Step 3: Implementa.**
- [ ] **Step 4: Verifica** suite verde.
- [ ] **Step 5: Commit** `feat(terrain): renderer del terreno con aggiornamento parziale della texture`.

### Task 6: `CameraController` e rifiniture del mouse

**Files:**
- Create: `src/graphics/renderer2d/CameraController.java`, `src/tests/CameraControllerTest.java`
- Modify: `src/graphics/renderer2d/Viewport.java`, `src/inputs/MouseInput.java`,
  `src/tests/ViewportTest.java`, `src/tests/MouseInputTest.java`

**Interfaces:**
- Consumes: `Camera2D`, `CameraSettings` (Task 1).
- Produces `final class CameraController`:
  - `CameraController(Camera2D camera, double viewW, double viewH, CameraSettings s)`
  - `void setWorldBounds(double w, double h)`
  - `double minZoom()` = `min(viewW/w, viewH/h)` (mappa intera visibile); `double maxZoom()` = `zoomMax`
  - `void moveTo(double x, double y)`, `void setTargetZoom(double z)` (clamp), `void snap()` (camera = obiettivo)
  - `void panByScreen(double dx, double dy)` — obiettivo `−= d / zoomObiettivo`
  - `void zoomAtScreen(double factor, double sx, double sy)` — nuovo zoom obiettivo
    clampato; posizione obiettivo corretta in modo che il punto di mondo sotto `(sx, sy)`
    resti sotto il cursore **a zoom raggiunto**
  - `void update(double dt)` — avvicinamento esponenziale (`α = 1 − e^(−smoothing·dt)`) di
    posizione e zoom; poi clamp di camera **e** obiettivo: la vista resta dentro la mappa;
    sull'asse dove la vista è più grande della mappa la camera sta al centro
  - `double targetZoom()`, `Vector2D targetPosition()`
- Modifiche M0 rimandate, necessarie qui:
  - `Viewport.windowToVirtual`: clamp a `[0, Math.nextDown(virtualW)] × [0, Math.nextDown(virtualH)]`
    (indice di cella mai uguale a larghezza/altezza).
  - `MouseInput`: il delta si **accumula** tra più eventi dello stesso tick (azzerato in `onUpdate`).

- [ ] **Step 1: Test**:
  - `ViewportTest.testClampExcludesUpperBound`: punto molto a destra/in basso →
    `x < 1280`, `y < 720`, `floor(x)==1279`.
  - `MouseInputTest.testDeltaAccumulates`: `onPointerMoved(100,100)`, `onUpdate`, poi
    `onPointerMoved(110,100)` e `onPointerMoved(130,105)` → delta `(30,5)`; dopo `onUpdate` `(0,0)`.
  - `CameraControllerTest` (vista 1280×720, mondo 3840×1080, smoothing 10):
    - `testSmoothConverges`: `moveTo(2000,500)`, 2 s di `update(1/120)` → posizione entro 0.5 px.
    - `testZoomLimits`: `minZoom()==1/1.5` (720/1080); `setTargetZoom(0.01)` → `targetZoom()==minZoom()`;
      `setTargetZoom(99)` → `2.0`.
    - `testClampInsideMap`: `moveTo(0,0)`, `snap`, `update` → centro camera = `(640,360)` a zoom 1.
    - `testCenteredWhenViewLarger`: zoom `minZoom()` → x della camera libero entro i limiti,
      y = 540 (vista alta quanto la mappa); con mondo 1000×500 a zoom 1 → camera esattamente
      al centro `(500,250)`.
    - `testZoomAtCursorKeepsPoint`: camera in `(1920,540)`, zoom 1, `snap`; punto mondo sotto
      lo schermo `(900,200)`; `zoomAtScreen(1.5, 900, 200)`, `snap` → lo stesso punto mondo
      è ancora sotto `(900,200)` entro 1e-6.
    - `testPanByScreen`: zoom 2, `panByScreen(100,0)` → obiettivo x diminuito di 50.
- [ ] **Step 2: Verifica** che fallisca.
- [ ] **Step 3: Implementa.**
- [ ] **Step 4: Verifica** suite verde.
- [ ] **Step 5: Commit** `feat(camera): controller smooth con pan, zoom sul cursore e limiti di mappa`.

### Task 7: Scena M1a in `MatchState`, documentazione, tag `m1a`

**Files:**
- Modify: `src/states/MatchState.java`, `CLAUDE.md`, `docs/user/README.md`,
  `docs/sessions/SESSION_2026-12-14.md`

**Interfaces:**
- Consumes: tutto M1a.
- Produces la scena: la griglia di prova M0 viene sostituita dalla mappa.
  - Caricamento: `W = map().mapWidth(virtualW)`, `H = map().mapHeight(virtualH)`,
    `seed = resolveSeed(map().seed())`, `TerrainGenerator.generate`, `TerrainRenderer`,
    `CameraController` con limiti `W×H`, camera al centro della mappa, zoom 1, `snap`.
  - Input (attivi sempre in M1): frecce = pan (`keyPanSpeed·dt` px schermo), trascinamento
    col **tasto centrale** = pan (delta del mouse in coordinate virtuali), **rotella** = zoom
    sul cursore (`zoomStep^(scrollDelta/40)`), F3 overlay.
  - Solo con `debug=true`: **click destro** = `carveCircle` nel punto di mondo del cursore con
    `debug.carveRadius` (INFO `TERRAIN` con centro, raggio, celle tolte); **F5** = nuova mappa
    con seed casuale (INFO col seed).
  - Disegno: sfondo `colorSky`, `pushCamera`, terreno, `popCamera`, overlay.
  - Overlay F3 (oltre alle righe M0): seed, dimensione mappa, % solido, zoom, posizione camera,
    cella sotto il cursore (`EMPTY/DIRT/BEDROCK`).

- [ ] **Step 1: Implementa** la scena come da Interfaces (nessun test headless nuovo: la
  logica è coperta dai Task 1–6).
- [ ] **Step 2: Verifica visiva** (avvio del gioco + screenshot):
  - mappa con colline, coste che scendono verso i muri, cavità, erba sui bordi superiori;
  - rotella: zoom fino alla mappa intera (bande di cielo assenti in verticale) e fino a 2×;
    trascinamento e frecce fluidi, la vista non esce mai dalla mappa;
  - click destro: cratere immediato, l'erba compare sul nuovo bordo, i muri non si scavano;
  - F5: mappa diversa; seed nel log; stessa `map.seed` fissata in config → stessa mappa al riavvio;
  - FPS ≥ 60 con overlay alla vista di default.
- [ ] **Step 3: Log**: `grep "TERRAIN\|ERROR\|WARN" logs/engine.log` → generazione con tempo,
  crateri, nessun ERROR/WARN.
- [ ] **Step 4: Documentazione**: `CLAUDE.md` (package `terrain`, `math/noise`, camera
  controller; stato "M1a completata"), `docs/user/README.md` (comandi camera e tasti di
  debug, tabella `map.properties`), sessione.
- [ ] **Step 5: Commit + tag** `feat(match): mappa procedurale navigabile e distruttibile (M1a)`,
  `git tag -a m1a -m "M1a - terreno"`.

---

## Parte M1b — Acqua dinamica e particelle

### Task 8: `WaterSettings` e `WaterSurface`

**Files:**
- Create: `src/core/config/WaterSettings.java`, `src/water/WaterSurface.java`, `src/tests/WaterSurfaceTest.java`
- Modify: `src/core/Settings.java`, `src/core/log/LogCategory.java` (aggiunge `WATER`),
  `resources/config/map.properties`, `src/tests/ConfigTest.java`

**Interfaces:**
- Produces:
  - `record WaterSettings(double level, double columnSpacing, double stiffness, double damping, double waveSpeed, double ambientAmplitude, double windAmplitudeFactor, double maxDisplacement, double splashImpulse, double ambientBubblesPerSecond, double dropGravity, int particlesMax, int colorTop, int colorBottom, int colorBack)`
    e `Settings.water()`; chiavi in `map.properties`:

    | Chiave | Default | Range |
    |---|---|---|
    | `water.level` | 140 | 0–10000 (px dal fondo della mappa) |
    | `water.columnSpacing` | 4 | 1–64 |
    | `water.stiffness` | 14 | 0–500 |
    | `water.damping` | 1.6 | 0–50 |
    | `water.waveSpeed` | 220 | 0–5000 |
    | `water.ambientAmplitude` | 4 | 0–100 |
    | `water.windAmplitudeFactor` | 1.5 | 0–10 |
    | `water.maxDisplacement` | 90 | 1–1000 |
    | `water.splashImpulse` | 0.35 | 0–10 |
    | `water.ambientBubblesPerSecond` | 1.5 | 0–100 |
    | `particles.gravity` (campo `dropGravity`) | 900 | 0–10000 |
    | `particles.max` | 2000 | 0–100000 |
    | `water.colorTop` / `colorBottom` / `colorBack` | `#B846AADC` / `#EB081E46` / `#E61E4678` | colore |

  - `final class WaterSurface` (sez. 5.11 dello spec, formula e clamp lì definiti):
    - `WaterSurface(double worldWidth, double restY, WaterSettings s, double fixedDt)` —
      colonne `floor(worldWidth/spacing)+1`; se `waveSpeed·fixedDt/spacing ≥ 1` usa
      `c = 0.9·spacing/fixedDt` e logga WARN `WATER` con valore richiesto e usato
    - `void step(double dt)` — molle + tempo interno (`t += dt`)
    - `void setWind(double wind)` (clamp `[-1,1]`), `double wind()`
    - `double springOffset(double x)` — interpolazione lineare tra colonne, x clampato alla mappa
    - `double ambientOffset(double x)` — le 3 sinusoidi del prototipo:
      `A·(0.8·sin(0.0045x + dir·0.6t) + 0.6·sin(0.012x + dir·1.3t) + 0.25·sin(0.031x − dir·1.5t))`,
      `A = ambientAmplitude·(1 + |wind|·windAmplitudeFactor)`, `dir = wind < 0 ? −1 : 1`;
      variante con fase `ambientOffset(x, phase)` per lo strato posteriore
    - `double surfaceY(double x)` = `restY + springOffset(x) + ambientOffset(x)`
    - `boolean isUnderwater(double x, double y)` = `y > surfaceY(x)`
    - `void impulse(double x, double dv, double radius)` — `v[i] += dv·(0.5 + 0.5·cos(π·u))`
      per `u = |xᵢ − x|/radius < 1`; ignora NaN/infiniti
    - `double energy()` — `½Σv² + ½kΣh² + ½(c²/dx²)Σ(h[i+1]−h[i])²`
    - `double restY()`, `void setRestY(double y)`, `int columnCount()`, `double columnSpacing()`,
      `WaterSettings settings()`
  - `MatchState` (Task 10) userà `restY = H − water.level`.

- [ ] **Step 1: Test** `WaterSurfaceTest` (larghezza 1280, restY 500, default, `dt=1/120`):
  - `testRestStaysAtRest`: 600 step senza impulsi → `springOffset` = 0 ovunque, `energy()==0`.
  - `testWaveDecays`: `impulse(640, 400, 30)`; energia dopo 1 step `E0 > 0`; dopo 10 s < `0.01·E0`.
  - `testSymmetricPropagation`: impulso centrato esattamente su una colonna; dopo 1 s
    `springOffset(x0 − k·dx) == springOffset(x0 + k·dx)` entro 1e-9 per `k = 1..20`, e
    `springOffset(x0 + 40·dx) ≠ 0` (l'onda si è propagata).
  - `testHugeImpulseFinite`: `impulse(640, 1e12, 50)` e `impulse(640, NaN, 50)`, 600 step →
    tutti i valori finiti e `|springOffset| ≤ maxDisplacement`.
  - `testUnstableWaveSpeedClamped`: `waveSpeed=5000` → nessun NaN dopo 600 step con impulso
    e la riga WARN `WATER` è stata emessa (verificata con `Log` configurato su un file temporaneo).
  - `testWindChangesAmbient`: con vento 0 e vento 1 `ambientOffset(300)` (stesso t) diverso;
    ampiezza massima osservata su 1000 x con vento 1 ≈ 2.5× quella con vento 0 (±10%).
  - `testUnderwater`: `isUnderwater(100, 900)` vero, `isUnderwater(100, 100)` falso.
  - `ConfigTest.testWaterDefaults`: `water().level()==140`, `particlesMax()==2000`.
- [ ] **Step 2: Verifica** che fallisca.
- [ ] **Step 3: Implementa.**
- [ ] **Step 4: Verifica** suite verde.
- [ ] **Step 5: Commit** `feat(water): superficie d'acqua a molle con onde di sottofondo e vento`.

### Task 9: `ParticleSystem` e splash

**Files:** Create `src/effects/ParticleSystem.java`, `src/water/Splashes.java`, `src/tests/ParticleSystemTest.java`

**Interfaces:**
- Consumes: `WaterSurface` (Task 8), `TerrainMask` (Task 3).
- Produces:
  - `final class ParticleSystem` — array paralleli (`type, x, y, vx, vy, r, phase, life`),
    rimozione per scambio con l'ultima:
    - `enum Kind { DROP, BUBBLE, RING }`
    - `ParticleSystem(int capacity, long seed)`; `Random random()` (condiviso con `Splashes`)
    - `boolean emit(Kind k, double x, double y, double vx, double vy, double r)` — false e
      `droppedCount()++` se pieno
    - `void step(double dt, WaterSurface water, TerrainMask terrain, double gravity)`:
      - DROP: `vy += gravity·dt`, `vx += wind·60·dt` (vento da `water.wind()`), moto; se
        `vy > 0` e `isUnderwater` → `water.impulse(x, 18·r, 8)` e muore; se `terrain.isSolid`
        o `x` fuori mappa → muore senza impulso.
      - BUBBLE: `phase += 6·dt`, `x += sin(phase)·18·dt`, `y += vy·dt` (`vy = −(35 + 16r)`
        fissato all'emissione); se `y − r < surfaceY(x)` → `water.impulse(x, −10·r, 6)`,
        emette un RING in `(x, surfaceY)`, muore; se nel solido → muore.
      - RING: `life += dt`; muore a 0.45 s.
      - Bolle ambientali: con probabilità `ambientBubblesPerSecond·dt` per step, x casuale;
        se il primo solido sotto la superficie in quella colonna esiste entro la mappa ed è
        sommerso di almeno 20 px → bolla di raggio 1.2–3 appena sopra.
    - `int count()`, `int count(Kind k)`, `Kind kind(int i)`, `double x(int i)`, `y`, `radius`,
      `life`, `int droppedCount()`, `void clear()`
  - `final class Splashes`:
    `static void splash(WaterSurface w, ParticleSystem p, double x, double speed, double mass, double radius)`
    — `speed ≤ 0` o non finito → nulla. Impulso `min(900, speed·splashImpulse·√mass)` con
    raggio `2.5·radius + 10`; gocce `n = clamp(round(speed·mass/45), 4, 70)` con
    `x ± radius`, `y = surfaceY − 2`, `vx = (u − 0.5)(80 + 0.35·speed)`,
    `vy = −(0.25 + 0.75u)·min(speed, 900)·0.75`, `r ∈ [1.2, 3.8]`; bolle `min(25, n/2)` tra
    8 e 38 px sotto la superficie. DEBUG `WATER` con x, velocità, massa, gocce.

- [ ] **Step 1: Test** `ParticleSystemTest` (acqua larghezza 1280 restY 500; maschera
  1280×720 con `DIRT` per `y ≥ 650`; seed 1; gravità 900; bolle ambientali 0 salvo dove indicato):
  - `testDropFallsIntoWater`: DROP in `(300, 450)` `vy=100`; step fino a 2 s → nessuna
    particella, `springOffset(300) ≠ 0`.
  - `testDropDiesOnTerrainWithoutImpulse`: acqua con `restY=700` (sotto il terreno), DROP in
    `(300, 600)` → muore entro 1 s e `energy()==0`.
  - `testBubbleRisesAndPops`: BUBBLE in `(640, 600)` r 3 → entro 3 s scompare, nel frattempo
    `count(RING)` è stato 1, `springOffset(640) < 0` subito dopo lo scoppio; il RING muore entro 0.5 s.
  - `testCapacity`: capacità 50, 55 `emit` → `count()==50`, `droppedCount()==5`; 1000
    `Splashes.splash` di fila → nessuna eccezione e `count() ≤ 50`.
  - `testSplashScalesWithMass`: due sistemi con seed uguali; stesso splash a 600 px/s con massa
    1 e massa 4 → più gocce con massa 4; `energy()` dell'acqua maggiore con massa 4.
  - `testSplashIgnoresBadInput`: velocità 0, −5, NaN → nessuna particella, `energy()==0`.
  - `testAmbientBubblesOnlyUnderwater`: maschera con fondale sommerso solo per `x < 640`
    (`DIRT` per `y ≥ 650` se `x < 640`, per `y ≥ 300` altrove), 10 s a 50 bolle/s → ogni
    bolla nata ha `x < 640`.
- [ ] **Step 2: Verifica** che fallisca.
- [ ] **Step 3: Implementa.**
- [ ] **Step 4: Verifica** suite verde.
- [ ] **Step 5: Commit** `feat(effects): particelle gocce, bolle e anelli con splash sull'acqua`.

### Task 10: Rendering dell'acqua, scena M1b, documentazione, tag `m1b`/`m1`

**Files:**
- Create: `src/water/WaterRenderer.java`, `src/effects/ParticleRenderer.java`
- Modify: `src/graphics/renderer2d/Renderer2D.java`, `src/states/MatchState.java`,
  `CLAUDE.md`, `docs/user/README.md`, `docs/sessions/SESSION_2026-12-14.md`

**Interfaces:**
- Consumes: Task 5–9.
- Produces:
  - `Renderer2D.setFillVerticalGradient(double y0, double y1, double[] stops, int[] argb)` —
    `LinearGradient` non proporzionale da `(0,y0)` a `(0,y1)`; il prossimo `setFillColor`
    torna al colore pieno.
  - `final class WaterRenderer(WaterSurface w, WaterSettings s, double mapHeight)`:
    - `drawBack(Renderer2D r, double x0, double x1)` — poligono dalla superficie
      `restY − 16 + 0.55·springOffset(x) + ambientOffset(x, 2.1)` al fondo mappa, colore
      `colorBack`, cresta 1.5 px bianco-azzurra al 25%
    - `drawFront(Renderer2D r, double x0, double x1)` — poligono da `surfaceY(x)` al fondo con
      gradiente a 3 stop: `colorTop` a 0, media ARGB di `colorTop` e `colorBottom` al 35%,
      `colorBottom` a 1 (gradiente da `restY − 20` al fondo), cresta 2 px al 80%, banda di riflesso
      5 px al 18% spostata di 6 px
    - campionamento ogni `columnSpacing` solo tra `x0` e `x1` (vista corrente ± 1 colonna)
  - `final class ParticleRenderer`: `drawBubbles(Renderer2D, ParticleSystem)` (cerchio
    tratteggiato chiaro + punto di luce), `drawSurfaceEffects(Renderer2D, ParticleSystem)`
    (RING come ellisse schiacciata che si allarga e svanisce in 0.45 s; DROP come ellisse
    verticale piena).
  - `MatchState`:
    - risorse: `WaterSurface(W, H − water.level, water(), 1/ups)`,
      `ParticleSystem(particlesMax, seed)`; in `onUpdate` a passo fisso: `water.step`,
      `particles.step(dt, water, mask, particles.gravity)`
    - ordine di disegno: cielo → `drawBack` → terreno → `drawBubbles` → `drawFront` →
      `drawSurfaceEffects` → overlay
    - debug: **click sinistro** = `Splashes.splash` nel punto x del cursore con oggetto
      "granata" (velocità 600, massa 1, raggio 6), **Shift + click sinistro** = "personaggio"
      (velocità 700, massa 4, raggio 11); **F7/F8** = vento −/+ 0.1 (INFO `WATER`)
    - overlay F3: vento, energia dell'acqua, particelle (gocce/bolle/anelli) e scartate

- [ ] **Step 1: Implementa** (logica già coperta dai test dei Task 8–9).
- [ ] **Step 2: Verifica visiva** confrontando con il prototipo approvato:
  - l'acqua si muove sempre; F7/F8 cambiano direzione e altezza delle onde;
  - click: onda che si propaga ai lati e si smorza, gocce che ricadono increspando, bolle
    che salgono oscillando e scoppiano con l'anello; Shift + click visibilmente più grande;
  - strato posteriore visibile dietro le coste, terreno sommerso tinto dallo strato anteriore;
  - 30 click rapidi: nessun rallentamento sotto 60 FPS, particelle mai oltre `particles.max`.
- [ ] **Step 3: Log**: `grep "WATER\|ERROR\|WARN" logs/engine.log` → vento e splash
  (a DEBUG con `log.level.WATER=DEBUG`), nessun ERROR/WARN con la config di default.
- [ ] **Step 4: Documentazione**: `CLAUDE.md` (package `water`, `effects`; stato "M1
  completata → prossima M2"), `docs/user/README.md` (tasti di debug dell'acqua, chiavi
  `water.*`), sessione.
- [ ] **Step 5: Commit + tag** `feat(water): acqua dinamica a due strati con splash e bolle (M1b)`,
  `git tag -a m1b -m "M1b - acqua e particelle"`. Dopo la revisione finale e il merge in
  `main`: `git tag -a m1 -m "M1 - terreno e acqua"` e push di `main` e dei tag.
