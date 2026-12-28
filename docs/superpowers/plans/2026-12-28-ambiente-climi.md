# Ambiente vivo: climi e vento visibile — Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** neve, sabbia, cenere, foglie, polvere e cristalli nell'aria, con quantità, velocità e folate che mostrano il vento.

**Architecture:** ogni clima è una cartella `resources/climates/<id>/` letta in un `ClimateDef`. `AmbientField` (Java puro) muove un numero fisso di
elementi in coordinate dello schermo virtuale, su due strati, e li fa rientrare dai bordi. `AmbientRenderer` li disegna in tre momenti del frame.
`MatchState` li collega a vento e camera. Niente ECS e niente `ParticleSystem`: fisica ed esplosioni non sono toccate.

**Tech Stack:** Java 25, OpenJFX 25.0.2, test headless con `main()` in `tests`.

**Spec:** `docs/superpowers/specs/2026-12-28-ambiente-climi-design.md`

## Global Constraints

- Italiano per commenti, log e documentazione; prefissi e stile di `docs/specs/CODING_STANDARDS.md`.
- Nessuna libreria nuova in questo lavoro. `Settings` unico accesso alla configurazione.
- Chiave mancante → default + WARN; valore non valido → default + ERROR.
- Disegno sempre `SRC_OVER` con sprite premoltiplicati; mai `setBlendMode` per elemento.
- Circa 60 elementi a vento 0, al massimo 300 a vento ±1 con `climate.intensity=1`; almeno 60 FPS a 300.
- Solo grafica: generatore casuale proprio, nessun effetto su proiettili, personaggi e particelle esistenti.
- Build e test: comandi di `CLAUDE.md`; ultima riga `=== TUTTI I TEST PASSATI ===`. Ogni classe di test nuova va in `tests.RunAllTests`.
- Branch `ambiente-climi`; un commit locale per task, niente push senza ok dell'utente.

## Review Focus

1. **Zoom con la rotella e zoom automatico dell'incursione**: gli elementi non saltano e non lasciano zone vuote → Task 2.
2. **Camera che salta (cambio turno, `snap`, bordo mappa)**: tutti restano nello schermo, distribuiti → Task 2.
3. **Vento che cambia verso durante una folata**: la folata in corso finisce senza invertirsi a scatto e senza restare bloccata → Task 3.
4. **F5 e cambio di tema**: clima ricreato, nessun elemento del vecchio → Task 4.
5. **Cartella del clima rotta o nome inesistente**: il gioco parte senza clima, ERROR nel log → Task 1.

---

### Task 1: Climi su file

**Files:**
- Create: `src/effects/climate/ClimateDef.java`, `resources/climates/{neve,sabbia,cenere,foglie,polvere,cristalli}/clima.properties`
- Modify: `src/core/config/TerrainMaterial.java`, `src/core/config/MapSettings.java`, `Settings` (carica il clima della mappa), `resources/config/map.properties`
- Test: `src/tests/ClimateDefTest.java`, `src/tests/ConfigTest.java`

**Interfaces:**
- Produces:
  - `record ClimateDef(String id, List<Element> elements, Gusts gusts)` con `static final ClimateDef NONE` (nessun elemento) e
    `static ClimateDef load(Path mRoot, String mId)`
  - `record Element(String id, String image, int color, int calm, int strong, double sizeMin, double sizeMax, double fall, double wind, double sway, double spin, double stretch, double opacity, boolean glow)`
  - `record Gusts(double everyMin, double everyMax, double width, double speed)`: secondi, secondi, larghezza in schermi, moltiplicatore di velocità
  - `TerrainMaterial.climate()`: ICE `neve`; SAND, SANDSTONE, CLAY `sabbia`; LAVA `cenere`; DIRT, MOSS `foglie`; ROCK `polvere`; CRYSTAL `cristalli`; PLAIN vuoto
  - `MapSettings.climate()` (vuoto = nessuno, già risolto dal tema) e `MapSettings.climateIntensity()` (0-2)
  - `Settings.climate()` → `ClimateDef`; `Settings.CLIMATES_DIR = Path.of("resources", "climates")`

Chiavi: `elements=fiocchi,...`, poi per elemento `<nome>.image`, `.color`, `.count.calm`, `.count.strong`, `.size.min`, `.size.max` (px virtuali),
`.fall` (px/s, negativa = sale), `.wind` (px/s a vento 1), `.sway` (px), `.spin` (giri/s), `.stretch` (0 = tondo; 1 = lungo il triplo alla velocità
massima), `.opacity`, `.glow`; `gust.everyMin`, `gust.everyMax`, `gust.width`, `gust.speed`. `image` vuota = sfumatura generata.

- [ ] **Step 1: test che falliscono** (`ClimateDefTest`):
  - `testShippedClimates`: tutti e 6 si caricano senza WARN né ERROR; somma di `calm` tra 40 e 80; somma di `strong` tra 200 e 300
  - `testEmbersRise`: in `cenere` un elemento ha `glow` vero e `fall < 0`
  - `testMissingFolder`: id inesistente → `NONE` e un ERROR
  - `testBadValues`: `count.strong` minore di `count.calm` → ERROR e `strong == calm`; `size.max < size.min` → ERROR e `max == min`
  - `testBadId`: `../weapons` → `NONE` e un ERROR
  - in `ConfigTest`: `climate=` vuoto con ICE → `neve`; `climate=none` → vuoto; `climate.intensity=9` → 1 e ERROR
- [ ] **Step 2:** eseguirli, vederli fallire.
- [ ] **Step 3:** implementare, con `ConfigLoader.getId` per gli id, e scrivere i 6 file.
- [ ] **Step 4:** suite completa verde.
- [ ] **Step 5:** commit `feat(climate): climi descritti da file`.

### Task 2: Elementi attorno alla camera

**Files:** Create `src/effects/climate/AmbientField.java` · Test `src/tests/AmbientFieldTest.java`

**Interfaces:**
- Consumes: `ClimateDef`, `Element`
- Produces: `AmbientField(ClimateDef d, double fViewW, double fViewH, double fIntensity, long nSeed)`;
  `void step(double fDt, double fWind, double fCamX, double fCamY, double fZoom)`; `int count()`; e per indice `Element element(int)`, `boolean front(int)`,
  `double x(int)`, `y(int)`, `size(int)`, `angle(int)`, `length(int)` (1 = tondo), `alpha(int)` (0 = non visibile); `int visible()`

Regole: `count()` = somma di `round(strong * intensità)`. Un elemento su 4 sta davanti: misura ×1,6, velocità ×1,4, parallasse 1,2; gli altri dietro con
parallasse da 0,3 a 0,7. Lo spostamento dovuto alla camera in uno step è `(posizione precedente - posizione) * zoom * parallasse`; il solo cambio di
zoom non sposta niente. Rientro con modulo su vista + margine di 40 px. Ogni elemento ha un rango fisso in [0,1): si vede se il rango è sotto la densità
`(calm + (strong - calm) * 0,7 * |vento|) / strong`, con alpha che sfuma in 0,1 di densità. Il vento effettivo insegue quello dato in circa 1 s.

- [ ] **Step 1: test che falliscono:**
  - `testVisibleFollowsWind`: a regime `visible()` a vento 0 < a 0,5 < a 1; a vento 0 circa la somma di `calm` (±25%)
  - `testMovesWithWind`: vento 1 → spostamento medio a destra; -1 → a sinistra; 0 → caduta secondo `fall`
  - `testWrapsInsideView`: 60 s a vento 1 → tutti entro vista + margine, e ogni quarto di schermo ne contiene almeno il 10%
  - `testZoomDoesNotShift`: stesso centro, zoom da 1 a 0,33 → posizioni uguali a quelle senza zoom
  - `testCameraJump`: camera spostata di 3000 px in uno step → tutti dentro, nessun NaN
  - `testParallax`: camera a destra → chi è davanti si sposta a sinistra più di chi è dietro
  - `testStretchAlongMotion`: vento 1 → `length > 1` e `angle` nel verso del moto (±5°); vento 0 → `length` vicino a 1
  - `testDeterministic`: stesso seed e stessi passi → stesse posizioni
  - `testNone`: `ClimateDef.NONE` e intensità 0 → `count() == 0`, nessuna eccezione
- [ ] **Step 2:** rosso. **Step 3:** implementare con array paralleli, senza allocazioni in `step`. **Step 4:** suite verde.
- [ ] **Step 5:** commit `feat(climate): elementi attorno alla camera`.

### Task 3: Folate

**Files:** Create `src/effects/climate/Gust.java` · Modify `AmbientField.java` · Test `AmbientFieldTest.java`

**Interfaces:** Produces `Gust(ClimateDef.Gusts g, double fViewW, Random r)`; `void step(double fDt, double fWind)`; `double strengthAt(double x)` (0-1);
`boolean active()`. `AmbientField` porta la densità verso 1 e moltiplica la velocità fino a `Gusts.speed` secondo `strengthAt(x)`.

Regole: con `|vento| < 0,15` non nascono folate. Altrimenti, dopo un'attesa casuale tra `everyMin` e `everyMax`, una fascia larga `width` schermi con
bordi morbidi entra dal lato sopravento e attraversa la vista in `2,5 / |vento|` s, al massimo 6. Verso fissato alla nascita.

- [ ] **Step 1: test che falliscono:** `testNoGustWhenCalm` (vento 0,1 per 120 s: mai attiva); `testGustCrosses` (vento 1: il massimo passa da sinistra a
  destra e poi `active()` torna falso); `testGustFromRight` (vento -1); `testWindFlipsDuringGust` (il verso resta, finisce entro 6 s, la successiva è nel
  verso nuovo); `testGustAddsElements` (`visible()` durante la folata almeno +20%).
- [ ] **Step 2:** rosso. **Step 3:** implementare. **Step 4:** suite verde. **Step 5:** commit `feat(climate): folate di vento`.

### Task 4: Disegno in partita

**Files:**
- Create: `src/effects/climate/AmbientRenderer.java`, `src/effects/climate/ClimateSprites.java`
- Modify: `src/states/MatchState.java`, `src/states/MatchDebug.java` (riga nell'overlay, comando `climate <id|none>`), `docs/user/README.md`, `CLAUDE.md`
- Test: `src/tests/ClimateSpritesTest.java`

**Interfaces:**
- `ClimateSprites.load(Path mFolder, Element e)` → `Texture[]` premoltiplicate, 32 px di lato: sfumatura se `image` è vuota; dal foglio 3x3 della cartella
  altrimenti; se il file manca, sfumatura + WARN
- `AmbientRenderer(Map<Element, Texture[]> mSprites)`; `drawBack(Renderer2D, AmbientField)`; `drawFront(Renderer2D, AmbientField, boolean bGlow)`

Ordine nel frame: `drawBack` tra sfondo e `pushCamera`; `drawFront(false)` dopo `popCamera` e prima di `drawLight`; `drawFront(true)` dopo
`drawLight` e prima dell'HUD. `step` in `onUpdate` con vento, posizione e zoom della camera, anche durante il fermo immagine. `generateMap` crea un
`AmbientField` nuovo.

- [ ] **Step 1: test che falliscono:** `testGeneratedSprite` (centro pieno, bordo nullo, colore richiesto; con `glow` alpha 0 e colore non nullo);
  `testMissingImage` (WARN e sfumatura).
- [ ] **Step 2:** rosso. **Step 3:** implementare e collegare. **Step 4:** suite verde.
- [ ] **Step 5: verifica visiva** con script: i 6 climi col loro tema a vento 0, 0,5 e -1; `neve` anche a zoom minimo; `cenere` con `light.ambient=0.4`.
  Personaggi e proiettili leggibili, nessun WARN o ERROR. Correggere i valori nei file.
- [ ] **Step 6:** commit `feat(climate): neve, sabbia, cenere e foglie in partita`.

### Task 5: FPS, foglie e chiusura

**Files:** Create `resources/climates/foglie/foglie.png` · Modify i `clima.properties` da regolare, `CLAUDE.md`, nota di sessione

- [ ] **Step 1:** misurare gli FPS dall'overlay a 100, 300, 600 e 1000 elementi (file di prova in una cartella temporanea), in finestra e a schermo intero,
  e a 300 durante un'incursione con esplosioni. Un solo `shot` per partita. Atteso: ≥ 60 a 300 (partenza 61, limite dello schermo).
- [ ] **Step 2:** se a 300 scendono sotto 60, ridurre `count.strong` e rimisurare; riportare tutti i numeri nella nota di sessione.
- [ ] **Step 3:** disegno delle foglie, foglio 3x3; controllo dell'aspetto in partita.
- [ ] **Step 4:** suite verde, documenti aggiornati, commit `feat(climate): foglie disegnate e misure FPS`.
- [ ] **Step 5:** prova dell'utente; poi merge solo col suo ok.
