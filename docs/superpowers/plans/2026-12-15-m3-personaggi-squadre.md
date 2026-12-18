# M3 — Personaggi e squadre: piano di implementazione

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** due squadre da 4 marionette che cadono sulla mappa, camminano, saltano, si abbassano, mirano e volano via con le esplosioni.

**Architecture:** un personaggio fermo a terra è un corpo *addormentato*: cammina spostato da `Walker`, senza passare dalla
fisica; salto, caduta ed esplosione lo risvegliano e lo affidano ai sistemi di M2. I comandi arrivano come
`CharacterCommand`, quindi un'AI futura si aggancia lì. Il disegno (`graphics.puppet`) legge solo lo stato e non lo modifica.

**Tech Stack:** Java 25, OpenJFX 25.0.2 (solo rendering e input), nessuna libreria esterna, test da `main()`.

**Spec:** `docs/superpowers/specs/2026-12-14-artillery-engine-design.md` — sez. 5.3-5.6, 5.10, 5.15 e milestone M3.

## Global Constraints

- Java 25, nessuna libreria oltre JavaFX; niente JUnit: test = classi con `main()` e `runAllTests()` in `tests`, registrate in `tests.RunAllTests`.
- Commenti, log e documentazione in italiano; standard `docs/specs/CODING_STANDARDS.md`. Asse Y verso il basso.
- Chiave mancante → default + WARN, non valida → default + ERROR (`ConfigLoader`). Configurazione solo via `Settings`.
- Disegno solo `SRC_OVER`; le `Texture` sono in ARGB **premoltiplicato**. Nessun import `javafx` fuori da rendering e input.
- I personaggi si attraversano tra loro; nessun danno da urto o caduta. Danni, morte e armi sono di M4.
- Foto e nomi veri dei colleghi mai nel repository.
- Branch `m3-personaggi` da `main`; un commit per task. Build+test (Git Bash), sotto **BUILD+TEST**:
  `JFX="C:/Program Files/Java/OpenJFX/javafx-sdk-25.0.2/lib"; rm -rf out/build && javac -encoding UTF-8 -d out/build -cp "$JFX/*" $(find src -name "*.java") && java -ea -cp "out/build;$JFX/*" tests.RunAllTests`
  → atteso `=== TUTTI I TEST PASSATI ===`.

## Review Focus

1. Il terreno sotto un personaggio fermo viene scavato → cade e torna a terra, non resta sospeso (Task 3, `testFallsWhenGroundRemoved`).
2. Il personaggio attivo affonda o esce dalla mappa → si passa al successivo, nessuna eccezione (Task 5, `testActiveRemoved`).
3. Mappa quasi tutta acqua, poco spazio → meno distanza tra i personaggi con WARN, mai ciclo infinito (Task 4, `testCrowdedMap`).
4. Foglio mancante o senza pezzi in una cella → manichino col colore della squadra (Task 6, `testMissingSheet`, `testEmptyCell`).
5. Esplosione mentre cammina o è abbassato → vola via, e i tasti premuti non lo frenano in aria (Task 3, `testBlownWhileWalking`).

## File

| File | Responsabilità |
|---|---|
| `core/config/CharacterSettings`, `CharacterSheet`, `TeamSettings` (nuovi) | valori base, scheda, squadra |
| `resources/config/team1|team2.properties`, `kits.properties`, `characters/*.properties` (nuovi) | dati |
| `ecs/components/CharacterComponent` (nuovo) | stato di un personaggio |
| `game/character/Walker` (nuovo) | un passo sulla maschera, senza stato |
| `game/character/CharacterCommand`, `CharacterControllerSystem`, `CharacterStateSystem` (nuovi) | comandi → movimento; transizioni di stato |
| `game/character/PlayerControls` (nuovo) | tasti e mouse → `CharacterCommand` |
| `game/team/SpawnPlanner`, `Squads` (nuovi) | punti di caduta; creazione e personaggio attivo |
| `graphics/puppet/PartSheet`, `PuppetParts`, `PuppetPose`, `Puppet`, `CharacterRenderSystem` (nuovi) | ritaglio, pezzi pronti, angoli, montaggio, disegno |
| `PhysicsEvents`, `ExplosionSystem`, `Bodies`, `Settings`, `MatchState`, `MatchDebug`, `TextureLoader` (modificati) | aggancio |

---

### Task 1: Schede e squadre da configurazione

**Files:** Create `src/core/config/{CharacterSettings,CharacterSheet,TeamSettings}.java`, i file `.properties` della tabella; Modify `src/core/Settings.java`, `resources/config/game.properties`; Test `src/tests/CharacterConfigTest.java`

**Interfaces — Produces:**
- `record CharacterSettings(double height, double walkSpeed, double jumpSpeedX, double jumpSpeedY, double maxStep, double sway, double crouchSway, double swayPeriod, double blownSpeed, double health, double statStep, SpawnMode spawnMode, double spawnDistance)` con `enum SpawnMode {RANDOM, GROUPED}`, `from(ConfigLoader)`, `defaults()`.
- `record CharacterSheet(String id, String name, String head, String top, String bottom, int skin, double build, int health, int pace, int jump, int steady, int arm, int bulk)` con `from(String id, ConfigLoader)` e `double scaled(double fBase, int nStat, double fStep)` = `fBase * (1 + fStep * (nStat - 3))`.
- `record TeamSettings(String name, int color, List<CharacterSheet> members)`.
- `Settings.character()`, `Settings.teams()` (lista di 2), `Settings.kits()` → `ConfigLoader` di `kits.properties`.

Chiavi in `game.properties` (default; range):

| Chiave | Default | Range |
|---|---|---|
| `character.height` | 36 | 22-100 |
| `character.walkSpeed` | 70 | 0-500 |
| `character.jumpSpeedX` / `jumpSpeedY` | 140 / 330 | 0-2000 |
| `character.maxStep` | 10 | 0-11 |
| `character.sway` / `crouchSway` (gradi) | 4 / 1 | 0-45 |
| `character.swayPeriod` (s) | 2.5 | 0.1-60 |
| `character.blownSpeed` | 150 | 0-2000 |
| `character.health` | 100 | 1-10000 |
| `character.statStep` | 0.15 | 0-0.45 |
| `spawn.mode` / `spawn.distance` | RANDOM / 120 | 0-2000 |

Scheda: `name`, `head` (nome in `heads/`), `top` (`sistemisti.1` = foglio e riga), `bottom` (`classici.B` = foglio e completo), `skin` (#AARRGGBB, default `#FFFDB27F`),
`build` (1; 0.8-1.25), `stat.health|pace|jump|steady|arm|bulk` (3; 1-5). Squadra: `name`, `color`, `members` (id separati da virgola).
`team1` = Consulenti, `#FF3F73C4`, `consulente_1..4`; `team2` = Sistemisti, `#FF7F9C6C`, `sistemista_1..4`. Nomi inventati; `sistemista_1` è "Marko", `consulente_1` è "Fabry".
Sistemisti: sopra `sistemisti.1`/`.2` alternati, sotto `classici.B`/`.D`. Consulenti: `consulenti.1`/`.2` (foglio in arrivo), sotto `classici.A`/`.C`.

- [x] **Step 1: test** in `CharacterConfigTest` (cartella temporanea come in `ConfigTest`):
  - `testScaled`: `scaled(100, 3, .15)==100`, `scaled(100, 5, .15)==130`, `scaled(100, 1, .15)==70`.
  - `testMissingSheetFile`: id senza file → nome = id, tutte le caratteristiche 3, build 1.
  - `testInvalidStat`: `stat.pace=9` → 3.
  - `testMembers`: `members=a, b,,c` → id `a`, `b`, `c`; elenco vuoto → 4 schede di default `<squadra>_1..4` ed ERROR.
  - `testRepositoryFiles`: i file del repository danno 2 squadre da 4 con id tutti diversi.
- [x] **Step 2:** BUILD+TEST → non compila (`CharacterSettings` assente).
- [x] **Step 3:** implementa record, file e lettura in `Settings.load` (valori effettivi nel log come gli altri).
- [x] **Step 4:** BUILD+TEST → verde.
- [x] **Step 5:** commit `feat(characters): schede e squadre da configurazione`.

### Task 2: Camminata sulla maschera

**Files:** Create `src/game/character/Walker.java`; Test `src/tests/WalkerTest.java`

**Interfaces**
- Consumes: `TerrainQuery.touch(m, x, y, r, extra, nRays)`, `TerrainQuery.sweep(m, x, y, r, dx, dy, max)`; helper di test `TerrainCollisionTest.floor()/fill()`.
- Produces: `enum Walker.Result {MOVED, BLOCKED, FALLING}`; `static Result step(TerrainMask m, Vector2D vPos, double r, int nDir, double fDistance, double fMaxStep)`: sposta `vPos` solo se `MOVED` o `FALLING`.

Algoritmo (la regola vale sia per i gradini sia per le pendenze: si sale al massimo `fMaxStep` px ogni raggio di strada):
1. **Sonda**: a `x + nDir·r`, se il cerchio non trova posto alzandosi di 0…`fMaxStep` px (passi da 1) → `BLOCKED`.
2. **Passo**: a `x + nDir·fDistance` alza il cerchio quanto basta, stesso limite; se non basta → `BLOCKED`.
3. **Appoggio**: `sweep` verso il basso per al massimo `2·fDistance + 1` px; trovato → ci si ferma a 0.01 px dal terreno (`MOVED`), altrimenti `FALLING`.

- [x] **Step 1: test** (r = 11, passo 0.6, `fMaxStep` 10, ripetuto finché serve):
  - `testFlat`: 100 passi → +60 px, `y` invariata entro 0.05.
  - `testGentleSlope`: rampa di 25° lunga 200 px → arriva in cima, sempre appoggiato (`TerrainQuery.supported` con extra 1).
  - `testSteepSlopeBlocks`: rampa di 60° → `BLOCKED`, salita totale < 11 px.
  - `testStep`: gradino di 8 px superato; gradino di 14 px → `BLOCKED` con `x` ferma.
  - `testTallWall`: muro di 100 px → `BLOCKED`.
  - `testLowCeiling`: soffitto a 18 px dal suolo davanti → `BLOCKED`.
  - `testCliff`: bordo di un precipizio → `FALLING`, mai prima che il centro superi il bordo.
  - `testDownhill`: discesa di 30° → sempre `MOVED`.
  - `testNeverInside`: 2000 passi a destra e sinistra su mappa generata (seed 1-10) → `touch(..., 0)` sempre null.
- [x] **Step 2:** BUILD+TEST → non compila. **Step 3:** implementa. **Step 4:** BUILD+TEST → verde.
- [x] **Step 5:** commit `feat(characters): camminata con gradini e pendenze`.

### Task 3: Stato, salto, mira, volo

**Files:** Create `src/ecs/components/CharacterComponent.java`, `src/game/character/{CharacterCommand,CharacterControllerSystem,CharacterStateSystem}.java`; Modify `src/ecs/systems/{PhysicsEvents,ExplosionSystem}.java`, `src/game/Bodies.java`, `src/states/MatchState.java:181` e `src/tests/ExplosionSystemTest.java:70` (nuovo parametro); Test `src/tests/CharacterSystemTest.java`

**Interfaces**
- Consumes: `Walker.step`, `CharacterSettings`, `CharacterSheet.scaled`.
- Produces:
  - `CharacterComponent(CharacterSheet mSheet, int nTeam)` con campi `State state` (`GROUNDED, AIRBORNE, BLOWN`; inizia `AIRBORNE`), `boolean bCrouched`, `boolean bWalking`, `int nFacing` (±1), `double fAim` (radianti, 0 = destra, oscillazione inclusa), `double fStateTime`, `double fWalked` (px percorsi).
  - `record CharacterCommand(int walk, boolean jump, boolean crouch, double aimX, double aimY)`, costante `NONE` (`aimX` NaN = mira invariata).
  - `CharacterControllerSystem(TerrainMask, CharacterSettings, Function<Entity, CharacterCommand>)`, stage UPDATE.
  - `CharacterStateSystem(CharacterSettings, PhysicsEvents)`, stage POST_UPDATE, registrato **dopo** `ExplosionSystem` e prima di `LifetimeSystem`.
  - `PhysicsEvents.Pushed(Entity entity, double speed)`; `ExplosionSystem` riceve `PhysicsEvents` come ultimo parametro del costruttore e ne emette uno per corpo spinto.
  - `Bodies.character(World, double x, double y, CharacterSheet, int nTeam, CharacterSettings)`: come `dummy`, massa = `CHARACTER_MASS` scalata con `bulk`, rimbalzo 0.

Regole:
- `GROUNDED`: velocità 0 e `bAsleep = true`. Cammina con `walkSpeed` scalata con `pace`. `crouch` vince su `walk` e `jump`.
- Salto: velocità (`nFacing·jumpSpeedX`, `-jumpSpeedY`) scalata con `jump`, sveglio, `AIRBORNE`. `FALLING` → sveglio, velocità orizzontale di camminata, `AIRBORNE`.
- In aria i comandi muovono solo la mira. Direzione: `walk` se diverso da 0, altrimenti il lato del cursore.
- Mira: angolo dal centro del corpo, 10 px più in alto, al cursore, più `ampiezza·sin(2π·t/swayPeriod)`; ampiezza `sway` o `crouchSway`, × `1 − statStep·(steady − 3)`.
- Stato: `Pushed` con velocità ≥ `blownSpeed` → `BLOWN` e rimbalzo 0.35; sotto → `AIRBORNE`. `GROUNDED` ma sveglio senza spinta → `AIRBORNE`.
  `AIRBORNE` con `Impact` di normale `ny < -0.7` → `GROUNDED` subito. Qualunque stato con `bAsleep` → `GROUNDED`, rimbalzo 0.
- Log INFO `CHAR` per salto, volo e atterraggio dopo un volo.

- [x] **Step 1: test** (mondo con i sistemi veri, comando sostituibile dal test):
  - `testLandsAndStands`: cade da 100 px → `GROUNDED` entro 1 s, poi per 2 s posizione identica; `PhysicsQueries.isSettled` vero.
  - `testWalkSpeed`: 1 s a destra in piano → +70 px ± 2; con `pace` 5 → +91 ± 2.
  - `testJumpOverWall`: muro alto 40 px e largo 10, a 40 px di distanza: camminando resta bloccato; saltando da lì lo supera e torna `GROUNDED`.
  - `testCrouch`: abbassato non cammina e non salta; ampiezza della mira misurata su un periodo 1° ± 0.05, in piedi 4° ± 0.05.
  - `testFacing`: fermo con cursore a sinistra → `nFacing == -1`; cammina a destra con cursore a sinistra → `+1`.
  - `testFallsWhenGroundRemoved`: `carveCircle` sotto i piedi → `AIRBORNE`, poi `GROUNDED` più in basso.
  - `testBlownWhileWalking`: esplosione a ridosso con `walk=1` premuto → `BLOWN`, velocità non modificata dai comandi, alla fine `GROUNDED`.
  - `testBulk`: stessa esplosione, `bulk` 5 parte più lento di `bulk` 1 nel rapporto 0.7/1.3 ± 1%.
  - `testWeakPush`: spinta da 50 px/s → `AIRBORNE`, non `BLOWN`.
- [x] **Step 2:** BUILD+TEST → non compila. **Step 3:** implementa. **Step 4:** BUILD+TEST → verde, test di M2 compresi.
- [x] **Step 5:** commit `feat(characters): salto, mira, volo e atterraggio`.

### Task 4: Punti di caduta

**Files:** Create `src/game/team/SpawnPlanner.java`; Test `src/tests/SpawnPlannerTest.java`

**Interfaces — Produces:** `record Spot(int team, double x, double y)`; `static List<Spot> plan(TerrainMask m, double fWaterY, SpawnMode mMode, int nPerTeam, double fDistance, double r, Random mRandom)`.

Colonna valida: sotto il bordo alto, la prima cella solida è ad almeno 30 px sopra `fWaterY` su tutta la larghezza `x ± 2r`, e a `x ± r` la superficie
differisce al massimo di `r` (così all'atterraggio non scivola). Spazio libero di almeno 3r sopra. `y` = superficie − 250, mai a meno di `2r` dal bordo alto.
`RANDOM`: colonne mescolate, squadre alternate. `GROUPED`: squadra 0 nella metà sinistra delle colonne valide, squadra 1 nella destra.
Non bastano → distanza dimezzata con WARN fino a 2r; ancora insufficienti → i posti trovati, squadre alternate, ed ERROR.

- [x] **Step 1: test**:
  - `testHundredSeeds`: seed 1-100, mappa 3840×1080 con i default → 8 posti, distanza orizzontale ≥ 120, superficie sopra l'acqua di almeno 30 px.
  - `testDropsStayDry`: seed 1-10, caduta simulata con i sistemi di M2 e Task 3 → 8 personaggi `GROUNDED`, nessuno sott'acqua.
  - `testGrouped`: massimo `x` della squadra 0 < minimo `x` della squadra 1.
  - `testCrowdedMap`: un'isola larga 200 px → 8 posti più vicini tra loro; isola larga 30 px → meno di 8, ritorna in meno di 1 s.
  - `testNoLand`: tutta acqua → lista vuota.
  - `testSameSeed`: stesso `Random` → stessi posti.
- [x] **Step 2:** BUILD+TEST → non compila. **Step 3:** implementa. **Step 4:** BUILD+TEST → verde.
- [x] **Step 5:** commit `feat(teams): punti di caduta delle squadre`.

### Task 5: Squadre in partita e comandi

**Files:** Create `src/game/team/Squads.java`, `src/game/character/PlayerControls.java`; Modify `src/states/{MatchState,MatchDebug}.java`, `docs/user/README.md`; Test `src/tests/SquadsTest.java`

**Interfaces**
- Produces: `Squads(World, List<TeamSettings>, List<Spot>, CharacterSettings)`; `Entity active()` (null se non resta nessuno); `void next()` (prossimo vivo, alternando le squadre); `void onRemoved(List<PhysicsEvents.Event>)`; `List<Entity> alive(int nTeam)`.
- `PlayerControls(KeyInput, MouseInput, Camera2D)`; `CharacterCommand read()`. Tasti: A/← , D/→, W/↑ salto (solo `isJustPressed`), S/↓ abbassato.
- I comandi vanno solo a `active()`; agli altri `CharacterCommand.NONE`.

- [x] **Step 1: test** `testRotation` (8 vivi: squadre alternate, dopo 8 `next()` si torna al primo), `testSkipsRemoved`, `testActiveRemoved` (attivo rimosso → `active()` è un altro vivo), `testNobodyLeft` (`active()` null, `next()` non lancia).
- [x] **Step 2:** BUILD+TEST → non compila.
- [x] **Step 3:** implementa e collega: `buildWorld` crea le squadre e registra i due sistemi; `read()` va chiamato in `onHandleInputs` e conservato fino all'update.
  Fino al Task 8 i personaggi si vedono come cerchi del colore della squadra (layer `CHARACTER`, attivo `CHARACTER_ACTIVE`) con la linea del mirino.
  La camera segue l'attivo solo mentre si muove, così IJKL resta usabile.
  Debug: **Tab** = `next()`; comandi dello script `walk <-1|0|1> <secondi>`, `jump`, `crouch <secondi>`, `aim <x> <y>`, `next`. Overlay: nome, squadra e stato dell'attivo.
- [x] **Step 4:** BUILD+TEST → verde; script di debug con `walk`, `jump`, `explode`, tre `shot` → controllare i PNG in `logs/shots/` e l'assenza di WARN/ERROR inattesi nel log.
- [x] **Step 5:** commit `feat(teams): squadre in partita e comandi del giocatore`.

### Task 6: Ritaglio dei fogli

**Files:** Create `src/graphics/puppet/{PartSheet,PuppetParts}.java`; Modify `src/resources/TextureLoader.java` (`loadCharacterSheet(String)` da `resources/characters/`, con cache); Test `src/tests/PartSheetTest.java`

**Interfaces**
- Consumes: `CharacterSheet`, `Settings.kits()`.
- Produces:
  - `enum Part {HEAD, TORSO, UPPER_ARM, FOREARM, THIGH, SHIN}`; `enum Face {NORMAL, SHOCKED, AIMING, PAIN, JOY, KO}`, nell'ordine delle celle.
  - `record Sprite(Texture texture, double pivotX, double pivotY, double scale)`: `scale` = unità dello scheletro per pixel della texture.
  - `PartSheet.cut(Texture mSheet, int nCols, int nRows, int nCol, int nRow)` → `Texture` del pezzo, premoltiplicata e ritagliata, null se la cella è vuota.
  - `PuppetParts.build(CharacterSheet, int iTeamColor)`; `Sprite get(Part, boolean bFar, int nLevel)`; `Sprite head(Face, int nLevel)`; `int levelFor(double fPixelHeight)`.

Decisioni:
- Alpha dal magenta e pulizia dell'alone: porta `key()` di `docs/prototypes/Puppet.java`, poi premoltiplica.
- **Misura**: ogni pezzo (per le teste vedi sotto) si scala perché la sua altezza sia quella del pezzo del manichino; il perno è quello del manichino, orizzontalmente rispetto al centro del pezzo. Perni e scale: costruttore di `Puppet.java`.
- Griglie: manichino 3×2; `tops` 3×2, riga = completo; `bottoms` 4×2, A-D = coppie di celle; `heads` 2×1 (normale, spaventata) oppure 3×2 (le sei di `Face`).
- **Pelle**: solo nei pezzi elencati in `kits.properties`, dove si colorano i pixel neutri (max − min < 22, verde > 110) in proporzione a 203. Valori iniziali: `top.sistemisti.1=upper,fore`, `top.sistemisti.2=upper,fore`. Altrove bianchi e grigi restano com'erano.
- Pugno tondo aggiunto all'avambraccio. Pezzi dietro = scuriti (0.74, 0.74, 0.78).
- **Livelli**: figura alta 48, 96 e 192 px, ridotti con media d'area, 1 px trasparente attorno. Si usa il più piccolo non inferiore all'altezza a schermo: ridurre al volo da 400 px sfarfalla.
- Foglio assente o cella vuota → pezzo del manichino tinto: vestiti col colore della squadra, testa col colore della pelle.
- **Teste**: perno orizzontale al centro del collo (media delle colonne piene nelle ultime righe), non del pezzo: barba e capelli
  lunghi sposterebbero il centro. Tutte le espressioni usano la scala di quella normale, così la testa non cambia misura.
- **Espressioni** (2026-12-16): il formato si riconosce dal foglio: righe centrali (508-515) tutte vuote → 3×2, altrimenti 2×1.
  Espressione mancante → normale, senza avvisi: i fogli a due teste restano validi.
- **Scala delle teste**: altezza della testa del manichino × **0.82** (`HEAD_SCALE`, uguale per tutte; deciso con l'utente il
  2026-12-16). A 1.0 il collo è largo quanto il colletto o di più e sporge davanti e dietro. La testa del manichino, usata come
  ripiego, resta a 1.0: il suo collo è già giusto. `character.height` si riferisce alla figura con la testa a 0.82.

- **Dall'esecuzione** (2026-12-17): `Part`, `Face` e `Sprite` stanno dentro `PuppetParts`; la corporatura è già nella larghezza dei
  pezzi, quindi `Puppet.layout` la usa solo per le posizioni. L'altezza della figura è `PuppetParts.FIGURE_HEIGHT` (1043): il Task 7 usa
  questa al posto di `Puppet.HEIGHT`. Un pixel diventa semitrasparente solo entro 4 px dallo sfondo (la scarpa cremisi di `classici.D`
  si anneriva) e le macchie sotto 64 px si scartano (un pixel sporco staccava dal collo la testa di Fabry con dolore).

- [x] **Step 1: test** (fogli finti costruiti in memoria, più i file veri):
  - `testKey`: magenta → alpha 0, colore pieno → alpha 255; nessun pixel con più colore che alpha.
  - `testEmptyCell` e `testMissingSheet`: `build` riesce, i pezzi mancanti hanno il colore della squadra.
  - `testScaledToMold`: un pezzo disegnato più grande del 16% dà la stessa altezza in unità dello scheletro (± 1%).
  - `testHeadScale`: testa di un foglio alta 0.82 volte quella del manichino (± 1%), stessa scala per tutte le espressioni; testa di ripiego a 1.0.
  - `testFaces`: foglio 3×2 → sei teste diverse nell'ordine di `Face`; foglio 2×1 → `SHOCKED` propria, le altre uguali a `NORMAL`.
  - `testSkinOnlyWhereListed`: avambraccio elencato → colore della pelle; scarpa bianca di `classici.B` → ancora bianca.
  - `testLevels`: 36 → 48 px, 72 → 96, 108 → 192, 400 → 192.
  - `testRepositorySheets`: `sistemisti.1/.2` e `classici.A-D`, `consulenti.1/.2` e le teste `sistemista_1` (2×1), `sistemista_1_6` e `consulente_1_6` (3×2) danno tutti i pezzi senza ripiego.
- [x] **Step 2:** BUILD+TEST → non compila. **Step 3:** implementa. **Step 4:** BUILD+TEST → verde.
- [x] **Step 5:** commit `feat(puppet): pezzi dei personaggi dai fogli`.

### Task 7: Scheletro e pose

**Files:** Create `src/graphics/puppet/{PuppetPose,Puppet}.java`; Test `src/tests/PuppetTest.java`

**Interfaces**
- Consumes: `CharacterComponent`, `Part`.
- Produces: `record PuppetPose(...)` con gli angoli di `Pose` nel prototipo, senza `gun`; `static PuppetPose of(CharacterComponent c, double vx, double vy, double fTime)`; `Puppet.layout(PuppetPose, double fBuild)` → `List<Placed>` in ordine di disegno, `record Placed(Part part, boolean far, double x, double y, double angle)`, origine ai piedi, unità dello scheletro; costante `Puppet.HEIGHT`.

Porta da `docs/prototypes/Puppet.java` scheletro (`draw`, `leg`, `ground`) e pose `idle, walk, crouch, aim, jump, blown`; lancio ed esultanza arrivano con M4 e M6. Cambiamenti rispetto al prototipo:
- la fase del passo viene da `fWalked` (un ciclo ogni 34 px a figura di 36 px), non dal tempo: i piedi non pattinano;
- `ground` si calcola sui punti più bassi di tacco e punta di entrambe le scarpe: da abbassato nessun piede entra nel terreno;
- il braccio vicino segue `fAim` in ogni posa a terra del personaggio attivo; la faccia è parte di `PuppetPose`.

Faccia, vince la prima che vale: `KO` (vita a zero, M4), `SHOCKED` (`BLOWN`), `PAIN` (1 s dopo un danno, M4), `JOY` (1.5 s dopo un
colpo a segno, M4; vittoria, M6), `AIMING` (attivo, a terra e fermo), `NORMAL`. In M3 si usano solo `SHOCKED`, `AIMING` e `NORMAL`.

- **Dall'esecuzione** (2026-12-17): `PuppetPose.of(c, bActive, vx, vy, fTime)`: serve sapere chi è di turno. `Placed.angle` è in radianti,
  orario come `Renderer2D.rotate`. Piedi a terra entro 6 unità (0.2 px), misurati sui pixel delle scarpe: la suola è curva e i livelli
  hanno quella risoluzione. In aria la posa di salto entra in 0.15 s, così i gradini in discesa non fanno scattare le braccia; le gambe
  si distendono cadendo. Sbalzato: vedi le note del Task 8 (la rotazione a velocità costante attorno a `Puppet.CENTER` è stata
  sostituita da `Tumble`).

- [x] **Step 1: test**:
  - `testFeetOnGround`: per fermo, abbassato e 20 fasi del passo, il punto più basso delle scarpe è a 0 ± 1 unità.
  - `testJointsConnected`: in ogni posa gomito e ginocchio coincidono tra i due pezzi (± 0.01).
  - `testWalkCycle`: `fWalked` 0 e 34 → stessa posa; a 17 le gambe sono scambiate.
  - `testArmFollowsAim`: `fAim` 0, +45°, −45° → direzione spalla-pugno entro 15°.
  - `testStatePoses`: `GROUNDED`, `AIRBORNE`, `BLOWN` danno pose diverse; solo `BLOWN` usa `SHOCKED`; attivo e fermo → `AIMING`, in cammino o non attivo → `NORMAL`.
- [x] **Step 2:** BUILD+TEST → non compila. **Step 3:** implementa. **Step 4:** BUILD+TEST → verde.
- [x] **Step 5:** commit `feat(puppet): scheletro e pose`.

- **Vestiti e contorni** (2026-12-17, deciso con l'utente): squadra = colore della maglia (Consulenti blu, Sistemisti arancioni), dato
  dal codice sul ciano chiave dei fogli. Contorno solo attorno alla figura: `Puppet.layout` dà 19 pezzi con `Layer` (`FULL`, `CORE`,
  `OPEN`); il disegno usa `PuppetParts.get(part, layer, far, level)`.

### Task 8: Marionette in partita e chiusura

**Caricamento** (misure del 2026-12-17, 8 personaggi): lettura dei fogli circa 0.7 s, pezzi circa 0.9 s in fila o 0.5 s in parallelo; i
fogli letti occupano circa 100 MB. In questo task: pezzi in parallelo, una volta sola dopo la scelta delle squadre, poi fogli tolti dalla
memoria. Niente cache su disco per ora.

**Agganci già verificati (2026-12-17):**
- Pezzi: `PuppetParts.build(sheet, team.color())` per scheda; livello `levelFor(altezza in pixel a schermo)`.
- Posa: `PuppetPose.of(c, bActive, vx, vy, fTime)` → `Puppet.layout(posa, sheet.build())` → 19 `Placed(part, layer, far, x, y, angle)`, già in
  ordine. Per ognuno: `HEAD` → `head(posa.face(), livello)`, altrimenti `get(part, layer, far, livello)`.
- Trasformazioni: trasla ai piedi, scala `k = character.height / PuppetParts.FIGURE_HEIGHT` (x per `nFacing`), poi per pezzo trasla `(x, y)`,
  ruota `angle` (radianti, come `Renderer2D.rotate`), scala `sprite.scale()`, disegna a `(-pivotX, -pivotY)`.
  Esempio completo in `docs/prototypes/Team.java` (Java2D, senza finestra): usarlo anche per controllare le figure.
- Da togliere: cerchio dei personaggi (`ShapeRenderComponent` messo da `Bodies.character`; proiettili e detriti lo tengono) e
  `MatchState.drawAim` (linea, diventa il puntino). `MatchState` registra `RenderSystem` in `generateMap`, richiamata a ogni mappa: i pezzi vanno
  tenuti fuori da lì.
- `TextureLoader` usa una `HashMap` non sincronizzata. Fatto (2026-12-18): `PuppetCast` legge i fogli con
  `TextureLoader.readCharacterSheet`, senza cache globale, tramite una cache locale concorrente; ogni foglio si legge una volta.
- Script di debug: `walk`, `jump`, `crouch`, `aim`, `next`, `explode`, `zoom`, `move`, `snap`, `shot`, `regen`, `quit`.

**Da guardare nelle prove:**
- `BLOWN` (esito delle prove, 2026-12-17/18): la rotazione costante e poi le capriole agli urti sono state scartate dall'utente. Ora
  `Tumble`: inclinato nel primo volo, disteso lungo il pendio a contatto, rialzo in `character.riseTime` (raccolto, dritto, in piedi)
  sempre appoggiato al terreno, poi si gira verso chi ha sparato.
- Salto: il braccio vicino copre parte del viso; se disturba, aprirlo.
- `light.ambient=0.5`: personaggi scuri, soprattutto i jeans neri di Mary.
- 19 disegni per figura invece di 10: FPS allo Step 3.

**Files:** Create `src/graphics/puppet/CharacterRenderSystem.java`; Modify `src/states/MatchState.java`, `CLAUDE.md`, `docs/user/README.md`, design (stato M3); Test: visivo

**Interfaces:** Consumes tutto quanto sopra. Produces `CharacterRenderSystem(Renderer2D, Camera2D, Supplier<Entity> mActive, CharacterSettings)`, stage RENDER, registrato **prima** di `RenderSystem` (proiettili e detriti davanti).

Piedi a `y + r`; specchiato se `nFacing == -1`; `BLOWN` ruota attorno al centro. Ordine: fermi, in movimento, attivo. Livello scelto da altezza × zoom × scala della finestra.
Smoothing già attivo su tutto il canvas. Pezzi costruiti una volta per scheda e riusati tra le mappe. Mirino: puntino a 60 px lungo `fAim`, solo per l'attivo. Rimossi i cerchi del Task 5.

- [x] **Step 1:** implementa; BUILD+TEST → verde.
- [x] **Step 2:** script di debug a zoom 1 e 2, `light.ambient` 1 e 0.5: fermo, cammina, salta, abbassato, esplosione accanto a tre personaggi, uno in acqua. Controllare ogni PNG: piedi a terra, nessun alone viola, squadre distinguibili.
- [x] **Step 3:** FPS nel log con 8 personaggi e 10 esplosioni in un secondo: entro 2 FPS dalla stessa scena su `main`, altrimenti fermarsi e misurare.
- [x] **Step 4:** prova dell'utente con mouse e tastiera: passo, salto, attrito dopo un volo (l'utente lo trovava "un po' artificioso"), direzione da fermo.
- [ ] **Step 5:** aggiorna `CLAUDE.md` (stato, package, fogli), `docs/user/README.md` (tasti, schede) e il design; commit `feat(puppet): marionette in partita`. Merge e tag `m3` solo dopo l'ok dell'utente.
