# M2c — Luce ambiente: piano di implementazione

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** buio regolabile per mappa (`light.ambient`), che esplosioni, braci e lava rischiarano.

**Architecture:** `LightMap` è un'immagine di circa 320×180 ricalcolata a ogni frame (alpha = buio,
colore = luce) e stesa una volta in `SRC_OVER` sulla scena, sotto l'overlay. `LightSources` la riempie
leggendo particelle, superficie del liquido e camera. Con `light.ambient=1` non si calcola e non si disegna nulla.

**Tech Stack:** Java 25, OpenJFX 25.0.2 (solo rendering), nessuna libreria esterna, test da `main()`.

**Spec:** `docs/superpowers/specs/2026-12-14-artillery-engine-design.md` — sez. 5.14 e milestone M2c.

## Misura del costo (2026-12-15, prova usa-e-getta, codice non nel repo)

Iris Xe, 60 Hz, seed 42, 20 corpi, 10 esplosioni in un secondo, `light.ambient=0.5`, luce spenta e accesa
alternate. FPS medi sui 2 s dall'inizio della raffica; mediana (minimo) di 5 avvii, 3 raffiche per avvio.

| Scena | 1ª raffica, spenta | accesa | 2ª raffica, spenta | accesa | 3ª raffica, spenta | accesa |
|---|---|---|---|---|---|---|
| Finestra 1280×720 | 58.1 (55.7) | 56.7 (54.7) | 60.0 (60.0) | 60.0 (59.5) | 60.0 (60.0) | 60.0 (58.5) |
| Schermo intero 1920×1080 | 55.7 (53.4) | 55.6 (52.2) | 60.0 (59.0) | 59.0 (58.5) | 60.0 (59.5) | 60.0 (59.5) |

- Costo CPU della luce: 0.9–1.6 ms per frame in questa serie. Il costo GPU non è stato isolato.
- **Esito: adottata.** Le mediane restano sopra 55 FPS. Il margine è scarso solo nella prima raffica dopo
  l'avvio, che va sotto 55 in alcuni avvii **anche a luce spenta**; dalla seconda in poi il calo sparisce.
  Causa probabile, non verificata: riscaldamento della JVM. Fuori da questo piano.
- "Finestra accesa" conta 4 avvii: uno è escluso perché girava a 86–127 FPS, cioè senza sincronia a 60 Hz.
- Una serie precedente, più breve, era più rumorosa: un avvio a 36 FPS con la luce, ma anche 47 senza.
- La tabella misura la prima formula provata (tre canali di colore). Quella adottata qui ha un solo canale, quindi
  meno calcolo per frame, ma i suoi FPS si verificano nel Task 3.

## Global Constraints

- Java 25, OpenJFX 25.0.2, nessuna libreria esterna; test = classi con `main()` e `runAllTests()` in `tests`,
  registrate in `tests.RunAllTests`.
- Commenti, log e documentazione in italiano; standard `docs/specs/CODING_STANDARDS.md`.
- Solo `SRC_OVER`: mai `setBlendMode`. Un solo disegno a schermo per frame per la luce.
- Nessuna ombra proiettata. Nessun import `javafx` in `effects`.
- `light.ambient=1` → immagine identica a M2b. È il default, anche in `map.properties`.
- Chiave mancante → default + WARN, non valida → default + ERROR (già in `ConfigLoader`).
- Nessuna allocazione per frame in `LightMap` (array e texture creati una volta).
- Build+test (Git Bash, dalla radice), indicato sotto come **BUILD+TEST**:
  `JFX="C:/Program Files/Java/OpenJFX/javafx-sdk-25.0.2/lib"; rm -rf out/build && javac -encoding UTF-8 -d out/build -cp "$JFX/*" $(find src -name "*.java") && java -ea -cp "out/build;$JFX/*" tests.RunAllTests`
  → atteso `=== TUTTI I TEST PASSATI ===`.

## Review Focus

1. Zoom e camera spostata → la luce resta sull'esplosione e scala con lo zoom (Task 2, `testFollowsCamera`).
2. Molte luci sovrapposte → si arriva al massimo alla scena a luce piena più la tinta, mai al bianco (Task 1, `testOverlapIsBounded`).
3. Risoluzione virtuale non 16:9 → la mappa di luce copre tutta l'area, senza strisce chiare (Task 1, `testCoversOtherAspectRatios`).
4. Sorgente fuori schermo, enorme o con valori NaN → nessuna eccezione, nessun pixel sporco (Task 1, `testInvalidAndOffscreenLights`).
5. Luci spente o mappa rigenerata (F5) → nessun residuo del frame precedente (Task 1, `testClearRemovesOldLight`).

## File

| File | Responsabilità |
|---|---|
| `src/effects/LightMap.java` (nuovo) | buffer del buio, formula, texture; non conosce il gioco |
| `src/effects/LightSources.java` (nuovo) | da particelle, liquido e camera alle luci |
| `src/core/config/MapSettings.java` | `ambientLight` |
| `src/core/config/LiquidType.java`, `WaterSettings.java` | `lightReach` (solo la lava fa luce) |
| `src/states/MatchState.java` | stesura, riga dell'overlay |
| `src/tests/LightMapTest.java`, `LightSourcesTest.java` (nuovi), `ConfigTest.java` | test |

---

### Task 1: `LightMap`

**Files:** Create `src/effects/LightMap.java`, `src/tests/LightMapTest.java`; Modify `src/tests/RunAllTests.java`

**Interfaces:**
- Consumes: `graphics.Texture` (`getPixels()`, ARGB premoltiplicato come in `ParticleSprites`).
- Produces (coordinate e raggi in pixel **virtuali** dello schermo):
  - `LightMap(int nVirtualW, int nVirtualH, double fAmbient)`
  - `void clear()` — tutto al buio di base
  - `void addLight(double fX, double fY, double fRadius, double fIntensity)`
  - `void addGlowBelow(DoubleUnaryOperator fSurfaceY, double fReach)` — luce piena sotto la superficie, sfumata per `fReach` px sopra
  - `void bake()` — scrive la texture
  - `Texture texture()`, `double drawWidth()`, `double drawHeight()` — misure in pixel virtuali a cui stendere la texture

**Formula** (provata, valori da rispettare):
- Scala `s = min(1, min(320 / W, 180 / H))`; lati della texture `ceil(W·s − 1e-6)` e `ceil(H·s − 1e-6)`;
  `drawWidth = latoTexture / s`, lo stesso per l'altezza. Il centro del texel `i` sta in `(i + 0.5) / s`.
- Un solo `float[]` di **buio residuo** `d`: `clear()` lo porta a 1, ogni luce fa `d *= 1 − min(1, L)`.
- Luce puntiforme: `z = 1 − dist² / raggio²`; se `z > 0`, `L = z² · intensità`. Visitare solo il rettangolo del cerchio.
- Superficie: sotto `L = 1`; sopra `z = 1 − (ySuperficie − y) / reach`, `L = z²` se `z > 0`. Con `reach <= 0` non fa nulla.
- `bake()`, con `D = 1 − ambient`: `alpha = D · d`; colore `= D · (1 − d) · TINT`, `TINT = 0x503010`;
  arrotondamento `(int) (v · 255 + 0.5f)` (per il colore, `v` è già moltiplicato per il canale di `TINT` diviso 255).
- Valori non finiti, raggio o intensità ≤ 0 → sorgente (o colonna) ignorata.

- [ ] **Step 1: test che falliscono** in `LightMapTest`, registrato in `RunAllTests` dopo `SmolderTest`.
  Mappa `new LightMap(1280, 720, 0.5)` = 320×180, scala 0.25; `(402, 202)` è il centro del texel (100, 50).

```java
testUniformDarkness:  clear, bake                       -> ogni pixel == 0x80000000
testLightCenter:      addLight(402, 202, 40, 1)         -> (100,50) == 0x00281808; alpha di (105,50) == 0x38; (111,50) == 0x80000000
testOverlapIsBounded: 10 volte addLight(402, 202, 40, 1) -> (100,50) == 0x00281808
testFullDark:         ambient 0, addLight(402, 202, 40, 1) -> (100,50) == 0x00503010; (0,0) == 0xFF000000
testGlowBelow:        addGlowBelow(x -> 400, 160)       -> (10,100) e (10,179) == 0x00281808; (10,59) == 0x80000000;
                                                           alpha di (10,99) < alpha di (10,79) < 0x80
testClearRemovesOldLight: addLight, bake, clear, bake   -> ogni pixel == 0x80000000
testInvalidAndOffscreenLights:
    x NaN, raggio NaN, raggio 0, raggio -5, intensita' NaN, addGlowBelow(x -> NaN, 160) -> ogni pixel == 0x80000000
    addLight(-20, 202, 100, 1)  -> nessuna eccezione, alpha di (0,50) < 0x80
    addLight(402, 202, 1e9, 1)  -> nessuna eccezione, alpha di (0,0) == 0
testCoversOtherAspectRatios: per 1024x768, 1920x1080, 320x180, 1280x1024, 7680x4320:
    texture larga <= 320 e alta <= 180; drawWidth() >= W - 0.01; drawHeight() >= H - 0.01
    1024x768 -> texture 240x180; 1920x1080 -> 320x180
```

- [ ] **Step 2:** compilare → errore atteso `cannot find symbol: class LightMap`.
- [ ] **Step 3:** implementare `LightMap` con le firme e la formula sopra.
- [ ] **Step 4:** BUILD+TEST → tutto verde.
- [ ] **Step 5:** commit `feat(effects): mappa di buio e luci a bassa risoluzione`.

---

### Task 2: configurazione e sorgenti

**Files:** Modify `MapSettings.java`, `LiquidType.java`, `WaterSettings.java` (in `src/core/config/`),
`resources/config/map.properties`, `src/tests/ConfigTest.java`, `src/tests/RunAllTests.java`;
Create `src/effects/LightSources.java`, `src/tests/LightSourcesTest.java`

**Interfaces:**
- Consumes: `LightMap` (Task 1); `ParticleSystem.count/kind/x/y/radius/lifeFraction`;
  `WaterSurface.surfaceY(x)`, `.settings()`; `Camera2D.worldToScreen/screenToWorld/getZoom`.
- Produces:
  - `MapSettings.ambientLight()` — ultimo componente, `c.getDouble("light.ambient", 1.0, 0.0, 1.0)`
  - `WaterSettings.lightReach()` — ultimo componente, `c.getDoubleOrAuto("water.lightReach", t.fLightReach, 0.0, 2000.0)`;
    nuovo campo `fLightReach` in `LiquidType`: WATER 0, LAVA 160, ACID 0
  - `LightSources.collect(LightMap l, ParticleSystem p, WaterSurface w, Camera2D c, double fViewW, double fViewH)`,
    statico: solo `add*`, senza `clear` né `bake`

**Sorgenti** (`f` = `lifeFraction`, `R` = `radius`; il raggio si moltiplica per lo zoom):

| Tipo | Raggio | Intensità |
|---|---|---|
| `GLOW` (esplosioni e braci) | 1.6 · R | 1 − f |
| `FLASH` | 2.5 · R | 1 − f |
| `FIRE` | 3.0 · R | 0.35 · (1 − f²) |
| altri | nessuna luce | |

Liquido: `addGlowBelow` solo se `lightReach > 0`, con portata `lightReach · zoom`; la x di schermo va riportata al
mondo, e la superficie allo schermo. La camera del gioco non ruota: l'angolo si ignora per la superficie.
`Smolder` non si modifica: le sue braci emettono già `GLOW`.

- [ ] **Step 1: test che falliscono.**
  `ConfigTest`: aggiungere a `testMapDefaults` `ambientLight() == 1.0` e `water().lightReach() == 0.0`; a `testLiquidType`,
  con `water.type=lava`, `lightReach() == 160.0`; nuovo `testAmbientLight`: `light.ambient=0.3` → 0.3,
  `light.ambient=2` → 1.0, `light.ambient=buio` → 1.0, `water.type=lava` con `water.lightReach=0` → 0.0.
  `LightSourcesTest` (registrato dopo `LightMapTest`): vista 1280×720, ambient 0.5, camera in (640, 360),
  acqua a y = 5000 con `WaterSurfaceTest.settings(...)`.

```java
testGlowLights:    GLOW in (640,360) raggio 40, zoom 1 -> alpha di (160,90) < 10; (185,90) == 0x80000000
testFollowsCamera: stessa GLOW, zoom 2                 -> alpha di (185,90) < 0x80
                   camera in (740,360), zoom 1         -> alpha di (135,90) < 10; (160,90) == 0x80000000
testFades:         GLOW di vita 0.5 s dopo 0.4 s       -> alpha di (160,90) maggiore che a vita 0
testDarkKinds:     SMOKE, DUST, SPARK, DROP in (640,360) -> ogni pixel == 0x80000000
testLavaGlows:     liquido a y = 500, water.type=lava, water.ambientAmplitude=0
                                                       -> alpha di (10,170) == 0; alpha di (10,120) < 0x80; (10,20) == 0x80000000
                   stesso caso con water.type=water    -> ogni pixel == 0x80000000
```

- [ ] **Step 2:** compilare → errore atteso su `ambientLight`, `lightReach` e `LightSources`.
- [ ] **Step 3:** implementare la configurazione; aggiornare i `@param` di `WaterSettings`. In `map.properties`, dopo `map.colorSky`:

```properties
# Luce ambiente: 1 = giorno pieno, 0 = buio totale (0-1). Sotto 1 esplosioni, braci e lava fanno luce.
light.ambient=1.0
```

  e, dopo `water.bubblesOnTop`:

```properties
# Portata della luce del liquido sopra la superficie (0-2000 px; 0 = non fa luce). Vuoto = 160 per la lava, 0 per gli altri.
water.lightReach=
```

- [ ] **Step 4:** implementare `LightSources.collect`.
- [ ] **Step 5:** BUILD+TEST → tutto verde.
- [ ] **Step 6:** commit `feat(effects): sorgenti di luce e chiavi light.ambient e water.lightReach`.

---

### Task 3: stesura in partita, verifica e documentazione

**Files:** Modify `src/states/MatchState.java` (`onLoading`, `onRender`, `debugLines`), `CLAUDE.md`,
`docs/user/README.md`, design sez. 5.14 e milestone M2c, `docs/sessions/SESSION_<data del giorno>.md`

**Interfaces:**
- Consumes: `LightMap`, `LightSources.collect`, `Settings.map().ambientLight()`;
  `Renderer2D.updateTextureRegion/setImageSmoothing/drawTexture`.
- Produces: `private void drawLight()` in `MatchState`; campo `mLightMap`, `null` se `ambientLight() >= 1`.

- [ ] **Step 1:** creare `mLightMap` in `onLoading`, dopo `mRenderer`, con le misure virtuali del `Viewport`.
  Vale per tutta la sessione: F5 non la ricrea.
- [ ] **Step 2:** `drawLight()`: se `mLightMap` è `null` esce; altrimenti `clear`, `collect`, `bake`, `updateTextureRegion` su tutta
  la texture, smoothing acceso, un `drawTexture(t, 0, 0, drawWidth, drawHeight)`, smoothing spento.
  Chiamarla in `onRender` subito dopo `popCamera()` e prima dell'overlay, **dentro** il `try`: la camera deve avere
  ancora il tremolio, altrimenti le luci si staccano dalle esplosioni.
- [ ] **Step 3:** in `debugLines` aggiungere la riga `luce ambiente  0.50` (stessa colonna delle altre, `%.2f`).
- [ ] **Step 4:** BUILD+TEST → tutto verde.
- [ ] **Step 5: verifica visiva** con `-Dengine.configDir` su copie della configurazione (fuori dal repo, `map.seed=42`) e questo script:

```
1 spawn 20
5 shot prima
6.0 explode 1700 660 40
6.1 explode 1900 660 40
6.2 explode 2100 660 40
6.28 shot esplosioni
8 shot braci
9 quit
```

  Leggere i PNG in `logs/shots/`:
  - `light.ambient=1`: come M2b (confronto con gli stessi scatti fatti dal commit prima del Task 1; onde e
    particelle possono differire di un frame);
  - `0.5`: scena a metà luminosità, terreno e corpi vicini alle esplosioni rischiarati, bordi dello schermo
    uniformi, braci con un alone piccolo;
  - `0`: nero tranne le sorgenti; overlay (comando `overlay`) leggibile;
  - `0.3` con `terrain.material=LAVA` e `water.type=LAVA`: lava a colore pieno, roccia rischiarata appena sopra;
  - `0.5` con `zoom 2` e poi `zoom 0.5`: luci centrate sulle esplosioni.
- [ ] **Step 6: verifica delle prestazioni.** Script con tre raffiche da 10 esplosioni (a 6, 11 e 16 s, una ogni 0.1 s, y diverse
  per raffica) e FPS letti dall'overlay a 7.5, 12.5 e 17.5 s; `light.ambient` 1 e 0.5 alternati, almeno 3 avvii
  ciascuno, in finestra e a schermo intero, PC senza altri carichi.
  *Accettazione:* mediana ≥ 55 FPS con 0.5 e non più di 3 FPS sotto quella con 1.
  Se non passa, fermarsi e riparlarne con l'utente: non ridurre la risoluzione di propria iniziativa.
- [ ] **Step 7: documentazione.** README utente: `light.ambient` e `water.lightReach` nelle tabelle. `CLAUDE.md`: `LightMap` e
  `LightSources` nel package `effects`, stato → M2c completata, prossima M3. Design 5.14: "Costo da misurare prima
  di adottarla" → costo misurato e formula del buio residuo; correggere "colore = luce" in "colore = tinta
  calda della luce". Sessione: FPS misurati.
- [ ] **Step 8:** commit `feat(match): luce ambiente regolabile per mappa`. Il tag `m2c` si mette dopo la prova dell'utente.
