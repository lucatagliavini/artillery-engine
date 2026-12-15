# M2 — Fisica contro il terreno ed esplosioni: piano di implementazione

> Aggiornato il 2026-12-15: massa dei corpi, collisione corretta (Task 4), esplosioni, fuoco e fumo
> (Task 8–11). **M2a** = Task 1–7 (tag `m2a`), **M2b** = Task 8–11 (tag `m2b` e `m2`).

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** corpi circolari (sfere, detriti) che cadono, rimbalzano, scivolano e si addormentano
sulla maschera del terreno senza attraversarla né tremare, entrano in acqua con splash e
affondano; `isSettled()` dice quando tutto è fermo. Le esplosioni scavano, sbalzano a raggera i corpi
vicini e producono fuoco, fumo, scintille e tremolio.

**Architecture:** componenti ECS a dati puri in `ecs/components`; logica nei sistemi in
`ecs/systems` (stage PHYSICS: `MotionSystem` → `TerrainCollisionSystem` → `WaterSystem`;
POST_UPDATE: `LifetimeSystem`). Le query geometriche sulla maschera (raggio, ventaglio di
raggi) stanno in `terrain/TerrainQuery`, puro Java e testabile senza ECS. Le risorse uniche
(maschera, acqua, particelle, vento) arrivano ai sistemi **per costruttore**; il vento come
`DoubleSupplier`. Alla rigenerazione della mappa `MatchState` ricostruisce il `World`. Le esplosioni sono
richieste accodate a `ExplosionSystem` (POST_UPDATE); gli effetti visivi stanno in `effects/`, sempre
disegnati in `SRC_OVER` con sprite ad alpha premoltiplicato.

**Tech Stack:** Java 25, OpenJFX 25.0.2 (solo rendering), nessuna libreria esterna, test da `main()`.

**Spec:** `docs/superpowers/specs/2026-12-14-artillery-engine-design.md` — sez. 5.3, 5.4,
5.5, 5.10, 5.11 ("Chi la usa"), 5.12, 5.13, 5.14, 6, 9 (M2a, M2b).

## Global Constraints

- Java 25, OpenJFX 25.0.2, nessuna libreria esterna; niente JUnit: test = classi con `main()`
  nel package `tests`, registrate in `tests.RunAllTests`.
- Commenti, log e documentazione in italiano; standard `docs/specs/CODING_STANDARDS.md`
  (prefissi `m`/`f`/`n`/`b`/`v`/`i` come nel codice esistente).
- Particelle e luci: **mai** `setBlendMode` per particella (sez. 5.14), solo `SRC_OVER`.
- Nessun import `javafx` in `math`, `terrain`, `water`, `effects`, `core/config`, `ecs/components`
  e nei sistemi di fisica (`RenderSystem` escluso).
- Asse Y verso il basso; unità = pixel di mondo, tempo in secondi; passo fisso `1/loop.ups`.
- Valori di gioco nei `.properties` via `Settings` (mai cablati), chiave mancante → default +
  WARN, invalida → default + ERROR (già garantito da `ConfigLoader`).
- **Non rimuovere `math/physics/**` e `math/collision/**`** né `PhysicsSystem`/`PhysicsBodyComponent`
  esistenti (richiesta dell'utente): il nuovo motore non li usa ma restano compilati.
- Collisioni **solo corpo↔terreno** (sez. 5.5): nessun solver cerchio-cerchio.
- Determinismo: stessa sequenza di input e seed → stessa simulazione (niente `Math.random`;
  casualità solo da `Random` con seed).
- Mai distruggere entity mentre si itera uno store: raccogliere in una lista e distruggere
  dopo il ciclo.
- Comandi (Git Bash, dalla radice): build+test = `rm -rf out/build && javac -encoding UTF-8 -d out/build -cp "$JFX/*" $(find src -name "*.java") && java -ea -cp "out/build;$JFX/*" tests.RunAllTests`
  con `JFX="C:/Program Files/Java/OpenJFX/javafx-sdk-25.0.2/lib"`; atteso `=== TUTTI I TEST PASSATI ===`.
- Push su GitHub solo via WSL (vedi CLAUDE.md / sessioni precedenti), solo su richiesta.

## Review Focus

1. Corpo creato **dentro** il solido (o sepolto da un cambio di maschera) → esce in pochi step
   lungo la normale (o verso l'alto se è tutto pieno), mai ciclo infinito, mai NaN.
2. Velocità/posizione non finite (NaN, ±∞) o raggio ≤ 0 su un corpo → corpo rimosso con WARN,
   la simulazione degli altri prosegue.
3. Passo lungo (UPS bassi) o velocità enormi → sotto-passi limitati da `physics.maxSubsteps`
   (log DEBUG quando si satura), nessun blocco del frame.
4. Corpo che esce dalla mappa in basso (sotto l'acqua) o resta nel muro laterale → rimosso
   o fermato dal bordo; nessuna eccezione per indici fuori maschera.
5. Centinaia di corpi (F6 ripetuto) → tempo di update per step entro pochi ms; i corpi
   addormentati non costano raggi a parte il controllo di risveglio.

6. (M2b) Esplosione con valori non validi (NaN, raggio ≤ 0), fuori mappa o esattamente sul centro di un
   corpo → ignorata o spinta verso l'alto, mai NaN nelle velocità.
7. (M2b) Molte esplosioni nello stesso step, o una richiesta durante l'esecuzione della coda → tutte
   eseguite una volta, velocità ≤ `explosion.maxSpeed`, nessun ciclo infinito.
8. (M2b) Immagini delle particelle mancanti o di dimensione sbagliata → ERROR e sprite generati, mai crash.

Test che li fissano: Task 4 (`testSpawnInsideSolidGetsOut`, `testNonFiniteBodyRemoved`,
`testSubstepCap`, `testFallsOutOfMapRemoved`), Task 7 (`testManyBodiesPerformance`), Task 8
(`testBadExplosionIgnored`, `testBodyAtCentreGoesUp`, `testManyExplosionsClamped`), Task 9 (`testBadSheetFallsBack`).

---

### Task 1: Configurazione della fisica e dell'acqua per i corpi

**Files:**
- Create: `src/core/config/PhysicsSettings.java`
- Modify: `src/core/config/WaterSettings.java`, `src/core/Settings.java`,
  `resources/config/game.properties`, `resources/config/map.properties`
- Test: `src/tests/ConfigTest.java`

**Interfaces:**
- Produces:
  - `record PhysicsSettings(double gravity, int rayCount, int maxSubsteps, double sleepSpeed, int sleepSteps, double bounceMinSpeed, double windAcceleration, int debugSpawnCount)`
    con `static PhysicsSettings from(ConfigLoader c)` e `static PhysicsSettings defaults()`.
    Chiavi in `game.properties` (default, min, max):
    `physics.gravity` 900 (0, 10000) · `physics.rayCount` 9 (3, 33) · `physics.maxSubsteps` 256 (1, 4096) ·
    `physics.sleepSpeed` 12 (0, 500) · `physics.sleepSteps` 30 (1, 1200) ·
    `physics.bounceMinSpeed` 30 (0, 2000) · `physics.windAcceleration` 60 (0, 2000) ·
    `debug.spawnCount` 20 (1, 500).
  - `WaterSettings` + 4 campi in coda: `sinkTime` (`water.sinkTime` 3.0, 0.1–60),
    `drag` (`water.drag` 4.0, 0–50), `buoyancy` (`water.buoyancy` 0.7, 0–1.5),
    `sinkBubblesPerSecond` (`water.sinkBubblesPerSecond` 6, 0–100).
  - `Settings.physics()` (come `water()`, caricato in `load`, azzerato da `resetForTests`).

- [ ] **Step 1: test che falliscono** in `ConfigTest`: `testPhysicsDefaults` (file vuoto →
  tutti i default sopra, `PhysicsSettings.defaults()` uguale a `from` su file vuoto),
  `testPhysicsInvalid` (`physics.rayCount=2` → 9 con ERROR; `physics.gravity=abc` → 900),
  `testWaterSinkDefaults` (sinkTime 3.0, drag 4.0, buoyancy 0.7, sinkBubblesPerSecond 6).
- [ ] **Step 2:** build+test → FAIL (simboli mancanti).
- [ ] **Step 3:** implementare record, campi, `Settings.physics()`; aggiungere le chiavi
  commentate in italiano ai due `.properties` (sezione "Fisica" in `game.properties`,
  "Corpi in acqua" in `map.properties`). Il log "valori effettivi" all'avvio le include già.
- [ ] **Step 4:** build+test → `=== TUTTI I TEST PASSATI ===`.
- [ ] **Step 5:** commit `feat(config): parametri di fisica e dei corpi in acqua`.

### Task 2: `TerrainQuery` — raggio e ventaglio di raggi sulla maschera

**Files:**
- Create: `src/terrain/TerrainQuery.java`
- Test: `src/tests/TerrainQueryTest.java` (+ `RunAllTests`)

**Interfaces:**
- Consumes: `TerrainMask.isSolid(int,int)` (fuori mappa: sinistra/destra/alto solidi, sotto vuoto).
- Produces:
  - `static final double STEP = 0.5` (passo di campionamento in px).
  - `static double raycast(TerrainMask m, double x, double y, double dirX, double dirY, double maxDist)`:
    distanza del primo campione solido lungo la direzione (unitaria), campioni a `0, STEP, 2·STEP … ≤ maxDist`
    (cella = `floor`); `Double.POSITIVE_INFINITY` se nessun colpo. Direzione non unitaria → normalizzata;
    nulla o non finita → `POSITIVE_INFINITY`.
  - `record Contact(double nx, double ny, double minDist, int hits)`.
  - `static Contact fan(TerrainMask m, double x, double y, double radius, double dirX, double dirY, double arc, int rays, double extra)`:
    `rays` raggi distribuiti uniformemente su un arco di ampiezza `arc` (π = semicirconferenza,
    2π = cerchio intero) centrato su `dir`, ognuno lungo `radius + extra`. `null` se nessun
    raggio colpisce. Normale = opposto della media delle direzioni colpite, normalizzata; se la
    media è quasi nulla (|media| < 1e-6, es. corpo immerso nel pieno) → `(0, -1)`. `minDist` =
    minima distanza di colpo. Con `arc = 2π` il primo raggio è a `dir` e gli altri equispaziati
    (nessun duplicato a 2π).

- [ ] **Step 1: test che falliscono** (`TerrainQueryTest`, maschera 200×200 costruita a mano):
  - `testRaycastHitsFloor`: pavimento DIRT per y ≥ 150; `raycast(100,100, 0,1, 100)` ≈ 50 (±0.5);
    `raycast(100,100, 0,-1, 50)` = ∞ (nessun soffitto entro 50).
  - `testRaycastOutOfMap`: dal punto (5,100) verso (-1,0) colpisce il bordo sinistro entro 5.5;
    verso il basso oltre la mappa (vuota) → ∞.
  - `testRaycastBadInput`: direzione (0,0) o NaN → ∞, nessuna eccezione.
  - `testFanFloorNormal`: pavimento y ≥ 150, cerchio in (100,146) r=6, dir (0,1), arc π,
    9 raggi, extra 0 → normale ≈ (0,-1) (±0.05), minDist ≈ 4 (±0.5).
  - `testFanWallNormal`: muro DIRT per x ≥ 150, cerchio in (146,100) r=6, dir (1,0) → normale ≈ (-1,0).
  - `testFanMiss`: aria libera → `null`.
  - `testFanInsideSolid`: tutto DIRT, arc 2π → normale (0,-1), minDist 0.
- [ ] **Step 2:** build+test → FAIL.
- [ ] **Step 3:** implementare.
- [ ] **Step 4:** build+test → verde.
- [ ] **Step 5:** commit `feat(terrain): raycast e ventaglio di raggi sulla maschera`.

### Task 3: componenti fisici, `MotionSystem`, `LifetimeSystem`

**Files:**
- Create in `src/ecs/components/`: `VelocityComponent`, `CircleColliderComponent`,
  `GravityComponent`, `WindAffectedComponent`, `BounceComponent`, `SleepComponent`,
  `LifetimeComponent`, `DebrisComponent`, `MassComponent`, `WaterBodyComponent`
- Create: `src/ecs/systems/MotionSystem.java`, `src/ecs/systems/LifetimeSystem.java`
- Test: `src/tests/MotionSystemTest.java` (+ `RunAllTests`)

**Interfaces:**
- Produces (classi mutabili, campi pubblici come i componenti esistenti):
  - `VelocityComponent { final Vector2D vVelocity; }` — costruttore `(double vx, double vy)`.
  - `CircleColliderComponent { double fRadius; }`
  - `GravityComponent { double fScale; }` (1 = normale)
  - `WindAffectedComponent { double fFactor; }`
  - `BounceComponent { double fBounciness; double fFriction; int nMaxBounces; int nBounces; }` — costruttore
    `(bounciness, friction, maxBounces)`, `nMaxBounces = -1` = infiniti.
  - `SleepComponent { boolean bAsleep; int nCalmSteps; boolean bContact; }`
  - `LifetimeComponent { double fRemaining; }`
  - `DebrisComponent` (marcatore, nessun campo)
  - `MassComponent { final double fMass; }` — massa relativa (granata 1, personaggio 4, detrito 0.3);
    il costruttore rifiuta valori ≤ 0 o non finiti con `IllegalArgumentException`.
  - `WaterBodyComponent { boolean bSubmerged; double fTimeUnderwater; double fBubbleAccumulator; }` — costruttore senza
    argomenti; per lo splash il `WaterSystem` usa la massa di `MassComponent` (1 se assente).
  - `MotionSystem(PhysicsSettings s, DoubleSupplier wind)` — stage PHYSICS. Per ogni entity con
    `VelocityComponent` **non addormentata**: `vy += gravity · scala · dt` (solo con `GravityComponent`);
    `vx += wind.getAsDouble() · windAcceleration · fattore · dt` (solo con `WindAffectedComponent`).
    Non muove la posizione (lo fa `TerrainCollisionSystem`).
  - `LifetimeSystem()` — stage POST_UPDATE: `fRemaining -= dt`; a ≤ 0 distrugge l'entity.

- [ ] **Step 1: test che falliscono** (`MotionSystemTest`, `World` + sistemi, `DT = 1/120`):
  - `testGravityScale`: entity con Velocity(0,0)+Gravity(1) dopo 120 step → vy ≈ 900 (±1e-6);
    con Gravity(0.5) ≈ 450; senza GravityComponent → 0.
  - `testWindOnlyWhenAffected`: vento 0.5 costante; con WindAffected(1) dopo 120 step vx ≈ 30;
    senza → 0.
  - `testSleepingNotIntegrated`: Sleep `bAsleep = true` → velocità invariata.
  - `testLifetimeRemoves`: Lifetime(0.5) → viva a 0.4 s, distrutta entro 0.51 s (`isAlive` false).
- [ ] **Step 2:** build+test → FAIL.
- [ ] **Step 3:** implementare.
- [ ] **Step 4:** build+test → verde.
- [ ] **Step 5:** commit `feat(ecs): componenti fisici, MotionSystem e LifetimeSystem`.

### Task 4: `TerrainCollisionSystem` — sotto-passi, contatto, rimbalzo, attrito

**Files:**
- Create: `src/ecs/systems/TerrainCollisionSystem.java`
- Test: `src/tests/TerrainCollisionTest.java` (+ `RunAllTests`)

**Interfaces:**
- Consumes: `TerrainQuery.fan/Contact` (Task 2), componenti (Task 3), `PhysicsSettings` (Task 1).
- Produces: `TerrainCollisionSystem(TerrainMask mask, PhysicsSettings s)` — stage PHYSICS,
  registrato **dopo** `MotionSystem`. Agisce sulle entity con `TransformComponent` +
  `VelocityComponent` + `CircleColliderComponent`; `BounceComponent` opzionale (assente =
  bounciness 0, attrito 0, rimbalzi infiniti).

Algoritmo per corpo e step (sez. 5.5; i dettagli non fissati dalla spec sono decisi qui):

```
se pos/vel non finite o r <= 0      → rimuovi + WARN PHYSICS, continua
se y - r > altezzaMappa             → rimuovi (DEBUG "uscito dalla mappa"), continua
n = max(1, ceil(|v|·dt / (r/2))); se n > maxSubsteps → n = maxSubsteps (+ DEBUG)
h = dt / n; tempo = dt; contatto = false; attritoFatto = false
ripeti al massimo n + 4 volte, finché tempo > 1e-9:
    q = min(h, tempo); passo = v·q
    dir = v normalizzata (se |v| < 1e-9: (0,1))
    c = fan(mask, pos, r, dir, π, rayCount, extra = |passo|)
    se c == null: pos += passo; tempo -= q; continua
    contatto = true
    vn = v·n
    se vn >= -1e-6:                                        // di striscio: non frena
        pos += passo; tempo -= q; espelli(pos); continua
    avanza = clamp(c.minDist - r, 0, |passo|)              // va verso il solido
    pos += dir · avanza; tempo -= q · avanza / |passo|
    vt = v - vn·n
    se !attritoFatto: vt *= (1 - attrito); attritoFatto = true
    v = vt - n·vn·bounciness
    se -vn > bounceMinSpeed: nBounces++ (DEBUG "rimbalzo")
    espelli(pos)                                           // poi prosegue col tempo rimasto
espelli(pos): fino a 4 volte: e = fan(mask, pos, r, n, 2π, 2·rayCount, 0);
    se e == null o e.minDist >= r - 0.01: stop; pos += e.n · (r - e.minDist + 0.01)
Sleep.bContact = contatto
se nMaxBounces >= 0 e nBounces >= nMaxBounces → rimuovi (DEBUG)
```

Il corpo addormentato è gestito dal Task 5 (qui: saltato se `bAsleep`).

Perché (2026-12-15): nella prima stesura ogni contatto annullava il resto dello step e i raggi laterali che
toccano il pavimento bloccavano chi striscia. Ora il movimento residuo continua con la nuova velocità.
Il passo ≤ r/2 evita che il centro superi un muro sottile anche proseguendo dopo l'urto.

- [ ] **Step 1: test che falliscono** (`TerrainCollisionTest`, maschera 400×300 costruita a mano,
  sistemi Motion+Collision, gravità 900):
  - `testFallsAndRestsOnFloor`: pavimento y ≥ 250; sfera r=6 in (200,100), bounciness 0.3,
    attrito 0.2; dopo 5 s centro y ≈ 244 (±1.0) e |v| < 30.
  - `testNoTunnelingThinWall`: muro DIRT 2 px (x 300–301, y 0–249) + pavimento; sfera r=4 in
    (100,200) con vx = 20000, gravità 0; per 2 s a ogni step x < 300 (mai oltre il muro).
  - `testMaxBouncesRemovesDebris`: pavimento, bounciness 0.8, attrito 0, maxBounces 3, caduta da
    150 px: il massimo `nBounces` osservato da viva è 2 e l'entity è distrutta entro 5 s.
  - `testFrictionSlowsSliding`: pavimento, sfera appoggiata con vx = 200, attrito 0.5 → dopo 2 s
    |vx| < 20; con attrito 0 → |vx| > 150.
  - `testSlidesAlongFloor`: sfera r=6 appoggiata in (100,244), vx = 200, attrito 0, bounciness 0 → dopo 1 s
    x > 250 (avanza davvero) e y ≈ 244 (±1.5).
  - `testFastBounceKeepsMoving`: gravità 0, muro DIRT x ≥ 300, sfera r=6 in (280,150) con vx = 6000, bounciness 1,
    attrito 0 → dopo **un** step vx < 0 e x < 275 (il resto dello step è stato percorso all'indietro).
  - `testBordersKeepBodyInside`: maschera con soli bordi BEDROCK di 8 px a sinistra, destra e in alto e pavimento
    DIRT y ≥ 250; 100 sfere r=11 (Random seed 2) da (200,150) con velocità 1500 in direzioni casuali, bounciness 0.35 → per
    5 s a ogni step 8 ≤ x ≤ 392 e y ≥ 8 per tutte.
  - `testSpawnInsideSolidGetsOut` *(Review Focus 1)*: sfera r=6 creata in (200,253) (2 px sotto
    la superficie del pavimento y ≥ 250) → entro 30 step il centro è a y ≤ 244.5 e
    `TerrainQuery.fan(..., 2π, ...)` non trova colpi a distanza < r − 0.5.
  - `testNonFiniteBodyRemoved` *(RF 2)*: una sfera con vx = NaN e una con r = 0 → entrambe
    rimosse al primo step; una terza sfera normale cade come atteso.
  - `testSubstepCap` *(RF 3)*: `maxSubsteps = 4`, vx = 1e6, gravità 0, nessun muro vicino →
    uno step termina, posizione finita (nessuna eccezione).
  - `testFallsOutOfMapRemoved` *(RF 4)*: maschera senza pavimento → la sfera cade sotto
    `height + r` e viene rimossa entro 3 s.
- [ ] **Step 2:** build+test → FAIL.
- [ ] **Step 3:** implementare.
- [ ] **Step 4:** build+test → verde.
- [ ] **Step 5:** commit `feat(physics): collisione a ventaglio di raggi con sotto-passi e rimbalzi`.

### Task 5: sonno, risveglio e `isSettled()`

**Files:**
- Modify: `src/ecs/systems/TerrainCollisionSystem.java`
- Create: `src/ecs/systems/PhysicsQueries.java`
- Test: `src/tests/TerrainCollisionTest.java`

**Interfaces:**
- Produces:
  - Sonno in `TerrainCollisionSystem` (solo entity con `SleepComponent`): dopo il passo di
    collisione, se `bContact` e `|v| < sleepSpeed` → `nCalmSteps++`, altrimenti `nCalmSteps = 0`;
    a `nCalmSteps >= sleepSteps` → `bAsleep = true`, `v = 0`, DEBUG "addormentato".
  - Risveglio: per un corpo addormentato, ogni step `fan(mask, pos, r, (0,1), π, rayCount, extra = 1.0)`;
    se `null` (terreno sotto rimosso) → `bAsleep = false`, `nCalmSteps = 0`, DEBUG "risvegliato".
  - `static boolean PhysicsQueries.isSettled(World w)`: vero se ogni entity con `VelocityComponent` +
    `CircleColliderComponent` ha `SleepComponent` con `bAsleep`; un'entity dinamica senza
    `SleepComponent` rende falso. Mondo senza corpi → vero.
  - `static int PhysicsQueries.awakeCount(World w)` (per l'overlay).

- [ ] **Step 1: test che falliscono** (in `TerrainCollisionTest`):
  - `testSleepsWithoutJitter`: come `testFallsAndRestsOnFloor` con `SleepComponent`; dopo 5 s
    `bAsleep` vero; poi per altri 2 s la posizione non cambia (differenza 0.0 esatta).
  - `testWakesWhenGroundRemoved`: sfera addormentata sul pavimento; `mask.carveCircle(200, 255, 30)`
    → entro 2 step `bAsleep` falso e dopo 1 s y > 250.
  - `testIsSettled`: 10 sfere (Random seed 1, x 50–350, y 20–100, r 3–8) in una conca
    (pavimento y ≥ 250 + pareti DIRT x < 20 e x ≥ 380): `isSettled` falso a t=0, vero entro 15 s;
    mondo vuoto → vero; un'entity dinamica senza Sleep → falso.
- [ ] **Step 2:** build+test → FAIL.
- [ ] **Step 3:** implementare.
- [ ] **Step 4:** build+test → verde.
- [ ] **Step 5:** commit `feat(physics): sonno, risveglio e isSettled`.

### Task 6: `WaterSystem` — splash all'ingresso, galleggiamento, affondamento

**Files:**
- Create: `src/ecs/systems/WaterSystem.java`
- Test: `src/tests/WaterSystemTest.java` (+ `RunAllTests`)

**Interfaces:**
- Consumes: `WaterSurface.isUnderwater/surfaceY/step`, `ParticleSystem.step/emit/random`,
  `Splashes.splash(w, p, x, speed, mass, radius)`, `WaterSettings` (Task 1), `PhysicsSettings.gravity`.
- Produces: `WaterSystem(WaterSurface water, ParticleSystem particles, TerrainMask mask, WaterSettings ws, PhysicsSettings ps)`
  — stage PHYSICS, registrato **dopo** `TerrainCollisionSystem`. In ordine, per step:
  1. Per ogni entity con `TransformComponent` + `VelocityComponent` + `WaterBodyComponent`
     (+ `CircleColliderComponent` per il raggio, 0 se assente):
     - `sotto = water.isUnderwater(x, y)`; se `!bSubmerged && sotto` → `bSubmerged = true`, e se
       `vy > 0` → `Splashes.splash(water, particles, x, vy, massa, r)` + DEBUG WATER "corpo in acqua".
     - se `bSubmerged`: `v *= exp(-drag·dt)`; `vy -= gravity · buoyancy · dt`;
       `fTimeUnderwater += dt`; bolle: `fBubbleAccumulator += sinkBubblesPerSecond·dt`, per ogni
       unità intera emette una `BUBBLE` vicino al corpo (x ± r, raggio 1.2–3 da `particles.random()`);
       un corpo addormentato sott'acqua continua a contare il tempo.
     - `fTimeUnderwater >= sinkTime` → rimuovi + DEBUG WATER "affondato".
     - Un corpo che riemerge (`!sotto`) torna `bSubmerged = false` senza splash ulteriori finché non
       rientra scendendo.
  2. `water.step(dt)`; 3. `particles.step(dt, water, mask, ws.dropGravity())`.
  - `int splashCount()`: numero di splash generati da corpi dall'avvio (test e overlay).
  (Sposta nello stage PHYSICS ciò che `MatchState.onUpdate` fa oggi — chiude la ruling
  "ParticleSystem fuori dallo stage" di M1.)

- [ ] **Step 1: test che falliscono** (`WaterSystemTest`; acqua 1280 di larghezza a `restY = 500`,
  maschera 1280×720 con pavimento y ≥ 700, impostazioni via `WaterSurfaceTest.settings("water.ambientBubblesPerSecond=0\n")`):
  - `testSplashOnEntryOnce`: sfera che cade da y = 400 con vy = 300 → al primo step sotto la
    superficie `water.energy() > 0` e `particles.count(DROP) > 0`; dopo altri 2 s
    `splashCount() == 1`.
  - `testSinksSlowerThanFreeFall`: a parità di tempo (0.5 s dall'ingresso) la discesa in acqua è
    minore del 50% di quella in caduta libera.
  - `testRemovedAfterSinkTime`: `water.sinkTime=1.0` → entity viva a 0.9 s dall'ingresso, distrutta
    entro 1.05 s; `PhysicsQueries.isSettled` vero dopo la rimozione.
  - `testNoSplashWhenEnteringUpwards`: corpo creato sott'acqua che sale (vy = −200) → nessuna goccia.
  - `testWaterAndParticlesStepped`: senza corpi, dopo un `water.impulse` il sistema fa evolvere
    l'acqua (energia cambia tra due step).
- [ ] **Step 2:** build+test → FAIL.
- [ ] **Step 3:** implementare.
- [ ] **Step 4:** build+test → verde.
- [ ] **Step 5:** commit `feat(water): corpi in acqua con splash, galleggiamento e affondamento`.

### Task 7: integrazione in `MatchState`, layer di disegno, debug F6, verifica

**Files:**
- Create: `src/game/Bodies.java`, `src/ecs/components/RenderLayer.java`
- Modify: `src/ecs/components/ShapeRenderComponent.java`, `src/ecs/systems/RenderSystem.java`,
  `src/states/MatchState.java`, `docs/user/README.md`, `CLAUDE.md`, `docs/sessions/SESSION_2026-12-15.md` (nuovo)
- Test: `src/tests/BodiesTest.java` (+ `RunAllTests`)

**Interfaces:**
- Consumes: tutti i sistemi dei Task 3–6, `PhysicsQueries`.
- Produces:
  - `final class RenderLayer { static final int CHARACTER = 10, CHARACTER_ACTIVE = 20, PROJECTILE = 30, DEBRIS = 40; }`
    (ordine sez. 5.5: detriti in primo piano).
  - `ShapeRenderComponent` + campo `int iLayer` (costruttore esistente → layer 0; nuovo
    costruttore con layer). `RenderSystem` disegna in ordine di layer crescente (ordinamento
    stabile per frame, lista riusata).
  - `game.Bodies`:
    `static Entity sphere(World w, double x, double y, double r, int argb)` → Transform, Velocity(0,0),
    CircleCollider(r), Gravity(1), Bounce(0.35, 0.25, −1), Sleep, Mass(4·(r/11)²), WaterBody, ShapeRender(cerchio pieno, layer PROJECTILE);
    `static Entity dummy(World w, double x, double y)` → `sphere` con r = 11 (massa 4), bianca, layer CHARACTER:
    "manichino" che fa le veci di un personaggio fino a M3;
    `static Entity debris(World w, double x, double y, double vx, double vy, double r, double lifetime, int argb)` →
    come sopra ma Bounce(0.5, 0.3, 3), WindAffected(0.5), Lifetime(lifetime), Debris, Mass(0.3), WaterBody,
    layer DEBRIS. Colore del terreno: nuovo `int TerrainRenderer.dustColor()` = `TerrainTile.toneColor(tile, 0.5)`,
    senza tile `MapSettings.colorDirt()`.
  - `MatchState`:
    - `buildWorld()` chiamato da `generateMap`: nuovo `World`; registra `MotionSystem(physics, () -> fWind)`,
      `TerrainCollisionSystem(mask, physics)`, `WaterSystem(water, particles, mask, water(), physics)`,
      `LifetimeSystem`, `RenderSystem(renderer)`. Rimuovere da `onUpdate` le chiamate dirette
      `mWater.step`/`mParticles.step` (ora nel `WaterSystem`).
    - Debug F6: `debug.spawnCount` sfere con x casuale nella vista corrente, y = bordo alto della
      vista + 20, raggio 4–10, colore da una palette fissa di 6 colori; una ogni 5 è un `dummy`; Shift+F6: 12 detriti dal
      punto del mouse con velocità a ventaglio verso l'alto (300–600 px/s), r 2–3, vita 6 s.
      `Random` dedicato con seed = seed della mappa.
    - Comandi di script: `spawn [n]`, `debris x y [n]`, `dummy x y`.
    - Log INFO PHYSICS quando `isSettled` passa da falso a vero dopo uno spawn:
      `"Assestamento completato in %.2f s (%d corpi)"`.
    - Overlay F3: riga `corpi           %d (svegli %d)  splash %d`.
  - Tasti README: F6 / Shift+F6.

- [ ] **Step 1: test che falliscono** (`BodiesTest`):
  - `testSphereComponents`: `Bodies.sphere` crea un'entity con tutti i componenti elencati e layer PROJECTILE.
  - `testDebrisComponents`: `nMaxBounces == 3`, `LifetimeComponent` presente, massa 0.3, layer DEBRIS.
  - `testDummyMass`: `Bodies.dummy` → raggio 11, massa 4.0.
  - `testRenderOrderByLayer`: funzione di ordinamento usata da `RenderSystem`
    (`static void sortByLayer(List<...>)` package-visible o equivalente esposto per test) ordina
    DEBRIS dopo PROJECTILE e mantiene l'ordine a parità di layer.
  - `testManyBodiesPerformance` *(RF 5)*: 500 sfere in caduta su un pavimento (mondo headless con
    Motion+Collision+Lifetime): il tempo medio per step nei primi 2 s < 4 ms; dopo l'assestamento
    (≤ 20 s) `isSettled` vero e tempo medio per step < 1 ms.
- [ ] **Step 2:** build+test → FAIL.
- [ ] **Step 3:** implementare `RenderLayer`, layer in `ShapeRenderComponent`/`RenderSystem`, `Bodies`, poi
  l'integrazione in `MatchState`.
- [ ] **Step 4:** build+test → verde.
- [ ] **Step 5: verifica visiva** con script di debug (`-Dengine.debugScript`): `regen 12345`, `overlay`,
  `spawn 40`, screenshot a 1 s (in caduta) e a 6 s (ferme: nessuna oscillazione tra due screenshot
  a 6 s e 7 s), `debris 640 500 12` con screenshot a 0.3 s, uno spawn sopra l'acqua con screenshot
  dello splash e dopo `sinkTime`. Atteso nel log: `Assestamento completato`, zero ERROR/WARN.
- [ ] **Step 6:** documentazione: README (tasti F6/Shift+F6, comandi `spawn`/`debris`, tabella chiavi
  `physics.*` e `water.sinkTime/drag/buoyancy/sinkBubblesPerSecond`), CLAUDE.md (stato "M2a completata →
  prossima M2b", package `game/`, `Settings.physics()`; corregge la frase "Accesso solo via
  `Settings.get()`" → `Settings.get()/map()/camera()/water()/physics()`), sessione.
- [ ] **Step 7:** commit `feat(match): corpi fisici in scena, debug F6 e assestamento` + tag `m2a`.

### Task 8: `ExplosionSystem` — cratere, spinta a raggera, detriti

**Files:**
- Create: `src/core/config/ExplosionSettings.java`, `src/ecs/systems/ExplosionSystem.java`
- Modify: `src/core/Settings.java`, `resources/config/game.properties`
- Test: `src/tests/ExplosionSystemTest.java` (+ `RunAllTests`), `src/tests/ConfigTest.java`

**Interfaces:**
- Consumes: `MassComponent`, `VelocityComponent`, `SleepComponent`, `CircleColliderComponent` (Task 3), `Bodies.debris` (Task 7),
  `TerrainMask.carveCircle`.
- Produces:
  - `record ExplosionSettings(double push, double blastFactor, double lift, double maxSpeed, int debrisCount, double shake, double hitStop, int smolderPoints, double smolderTime)`
    con `from(ConfigLoader)` e `defaults()`; `Settings.explosion()`. Chiavi in `game.properties` (default, min, max):
    `explosion.push` 2800 (0, 100000) · `explosion.blastFactor` 2.5 (1, 10) · `explosion.lift` 0.35 (0, 3) ·
    `explosion.maxSpeed` 1500 (100, 10000) · `explosion.debrisCount` 14 (0, 200) · `explosion.shake` 12 (0, 100) ·
    `explosion.hitStop` 0.05 (0, 0.5) · `explosion.smolderPoints` 2 (0, 8; massimo per cratere) · `explosion.smolderTime` 5 (0, 60).
  - `record Explosion(double x, double y, double radius, double push)` (annidato in `ExplosionSystem`).
  - `ExplosionSystem(TerrainMask mask, ExplosionSettings s, Random random, IntSupplier debrisColor, Consumer<Explosion> onExplosion)` —
    stage POST_UPDATE, registrato **prima** di `LifetimeSystem`.
    - `boolean explode(double x, double y, double radius, double push)`: accoda; `false` + WARN PHYSICS se un valore non è finito,
      `radius <= 0` o `push < 0`.
    - `update`: esegue solo le richieste presenti all'inizio dello step; quelle accodate durante l'esecuzione
      (da `onExplosion`) vanno allo step dopo.
    - `static double speedFor(double distance, double blastRadius, double push, double mass)` =
      `push · max(0, 1 − distance/blastRadius) / mass`.
  - Ordine per esplosione: `carveCircle` → spinta → detriti (solo se celle rimosse > 0) → `onExplosion.accept(e)` → log INFO
    PHYSICS `"Esplosione in (%.0f, %.0f) raggio %.0f: %d celle, %d corpi spinti, velocita' massima %.0f"`.
  - Spinta (sez. 5.13): entity con Transform + Velocity + Mass; `d = max(0, distanza centri − raggio corpo)`;
    `dir = normalizza(normalizza(corpo − centro) + (0, −lift))`; distanza centri < 1e-6, o somma nulla → `(0, −1)`;
    `v += dir · speedFor(...)`, poi `|v| ≤ maxSpeed`. Se Δv > 0: `bAsleep = false`, `nCalmSteps = 0`.
  - Detriti: `debrisCount` da punti casuali nel raggio / 2, direzione nel semicerchio superiore, velocità 200–600 px/s,
    raggio 2–3, vita 4–6 s, tutto da `random`.

- [ ] **Step 1: test che falliscono** (`ExplosionSystemTest`; maschera 800×400, pavimento y ≥ 300, mondo con Motion, Collision
  ed Explosion, impostazioni di default, `debrisCount = 0` salvo dove indicato):
  - `testSpeedFalloff`: `speedFor(0, 100, 2800, 4) == 700`; `speedFor(50, …) == 350`; `speedFor(100, …) == 0`; `speedFor(150, …) == 0`;
    massa doppia → metà.
  - `testRadialPush`: gravità 0, lift 0, quattro corpi r=1 a 50 px a destra, sinistra, sopra, sotto → velocità
    allontana ciascuno dal centro, moduli uguali (±1e-6).
  - `testGroundedBodyIsLifted`: `dummy` addormentato in (440,289), esplosione (400,295) raggio 40 → subito `bAsleep` falso,
    vx > 0, vy < 0; entro 0.3 s y < 270.
  - `testOutsideBlastUntouched`: corpo con bordo a 101 px, raggio 40 → velocità invariata e resta addormentato.
  - `testBodyAtCentreGoesUp` *(RF 6)*: corpo nel centro esatto → vx = 0, vy < 0, finita.
  - `testBadExplosionIgnored` *(RF 6)*: NaN, raggio 0, raggio −5, push −1 → `false`, maschera invariata (`hash`); centro fuori mappa
    `(-50, -50)` → nessuna eccezione.
  - `testManyExplosionsClamped` *(RF 7)*: 50 esplosioni nello stesso step accanto a un corpo → `|v| ≤ 1500`; un
    `onExplosion` che ne accoda una nuova → eseguita una sola volta per step (contatore).
  - `testDebrisOnlyWhenCarved`: `debrisCount = 14` → 14 `DebrisComponent` sul terreno, 0 in aria libera.
  - `testThrownDummyStaysInMapAndSettles`: bordi BEDROCK di 8 px, `dummy` in (40,289), esplosione (60,295) raggio 40 → per 20 s x ≥ 8,
    e alla fine `PhysicsQueries.isSettled` vero.
  - `testDeterministic`: due mondi con lo stesso seed e la stessa sequenza → posizioni finali identiche.
  - In `ConfigTest`, `testExplosionDefaults`: file vuoto → tutti i default sopra.
- [ ] **Step 2:** build+test → FAIL.
- [ ] **Step 3:** implementare record, `Settings.explosion()`, chiavi commentate in `game.properties`, sistema. La spinta raccoglie e
  modifica solo componenti (nessuna creazione di entity mentre si itera).
- [ ] **Step 4:** build+test → verde.
- [ ] **Step 5:** commit `feat(physics): esplosioni con cratere, spinta a raggera e detriti`.

### Task 9: fuoco, fumo, scintille e lampo

**Files:**
- Create: `src/effects/ParticleSprites.java`, `src/effects/ExplosionEffects.java`
- Modify: `src/effects/ParticleSystem.java`, `src/effects/ParticleRenderer.java`, `src/graphics/renderer2d/Renderer2D.java`,
  `src/graphics/renderer2d/ParallaxBackground.java`
- Add: `resources/textures/particles/fire.png`, `resources/textures/particles/smoke.png` (già nella cartella)
- Test: `src/tests/ParticleSpritesTest.java` (+ `RunAllTests`), `src/tests/ParticleSystemTest.java`

**Interfaces:**
- Produces:
  - `ParticleSprites` (puro, senza `javafx`): `static final int SIZE = 128`, `GRID = 3`.
    - `static Texture[] fromSheet(Texture sheet, Integer tint, double opacity)`: 9 sprite premoltiplicati, media dei pixel della cella;
      `m` = massimo dei canali (0 se < 4); colore = quello dell'immagine, oppure `tint · m/255`; alpha = `m · opacity`
      (`opacity` 1 = opaco, 0 = luce additiva). `sheet` null o lato < 48 → ERROR RENDER e 9 copie di `radial`.
    - `static Texture radial(int argb, double opacity)`: sfumatura radiale, peso `(1−d)²·(1+2d)`, zero al bordo.
  - `ParticleSystem.Kind` + `SMOKE, DUST, FIRE, SPARK, FLASH, GLOW`; nuovo `boolean emitEffect(Kind k, double x, double y, double vx, double vy, double radius, double life)`
    che assegna anche rotazione, verso di rotazione (±1.5 rad/s) e variante 0–8 da `random()`; accessori
    `lifeFraction(i)` (0–1), `rotation(i)`, `variant(i)`. Passo per tipo (nessuna collisione tranne SPARK):
    - FIRE: velocità × `exp(−4·dt)`. SMOKE e DUST: velocità × `exp(−2·dt)`, salita 40 px/s, vento 60 px/s².
    - SPARK: gravità delle gocce × 0.6; muore su terreno o nel liquido, senza impulso. FLASH e GLOW: ferme.
    - Tutte muoiono a `lifeFraction ≥ 1`.
  - `ExplosionEffects.emit(ParticleSystem p, WaterSurface w, double x, double y, double radius, boolean dust)`. Con `s = radius / 40`:
    - fuori dal liquido: 1 FLASH (raggio `2.2·radius`, vita 0.12); 1 GLOW (raggio `5·radius`, vita 0.5); 16 FIRE (entro `0.6·radius`, raggio 22–34 · s, vita 0.35–0.6, verso
      l'esterno 40–160 px/s); 18 SMOKE (entro `0.8·radius`, raggio 26–42 · s, vita 1.2–2.2); 22 SPARK (200–700 px/s, raggio 1.5–3,
      vita 0.4–0.9); se `dust` 8 DUST ai lati.
    - nel liquido (`w.isUnderwater(x, y)`): `Splashes.splash(w, p, x, 700, 4, radius)` e 20 BUBBLE entro il raggio; niente fuoco.
  - `ParticleRenderer(WaterSettings ws, Texture[] smoke, Texture[] dust, Texture[] fire, Texture spark, Texture flash)`;
    nuovo `drawExplosions(Renderer2D r, ParticleSystem p)`: ordine SMOKE e DUST → FIRE → SPARK → GLOW → FLASH (GLOW usa lo sprite `flash`). Raggio disegnato
    `radius · (1 + 0.9·f)` con `f = lifeFraction`. Opacità: FIRE `1 − f²`; SMOKE e DUST `0.75 · min(1, f/0.15) · (1 − f)`; SPARK `1 − f`; FLASH `1 − f`; GLOW `0.35 · (1 − f)`.
  - `Renderer2D.setImageSmoothing(boolean)`; attivo solo dentro `ParallaxBackground.draw` e `drawExplosions`, poi di nuovo spento.
    Alla fine di `drawExplosions` l'alpha globale torna a 1.

- [ ] **Step 1: test che falliscono**:
  - `ParticleSpritesTest.testLuminanceToAlpha`: foglio 384×384 nero con cella 4 a tinta `0xFFFF8000` → sprite 4 al centro
    `0xFFFF8000` con opacity 1 e `0x00FF8000` con opacity 0; sprite 0 tutto `0x00000000`.
  - `testTint`: foglio grigio 128 (`0xFF808080`), tint `0x201818`, opacity 1 → alpha 128, canali = tint · 128/255 (±1).
  - `testRadial`: centro alpha > 240, angoli 0, ogni canale ≤ alpha con opacity 1.
  - `testBadSheetFallsBack` *(RF 8)*: `null` e 9×9 → 9 sprite non nulli, nessuna eccezione.
  - `testRealSheets`: `fire.png` e `smoke.png` (lette con `TextureLoader`) → bordo di ogni sprite con alpha ≤ 8 e centro > 100.
  - `ParticleSystemTest.testEffectsExpire`: `ExplosionEffects.emit` fuori dal liquido → FIRE, SMOKE, SPARK, FLASH presenti; dopo 3 s nessuno.
  - `testUnderwaterExplosionHasNoFire`: centro sott'acqua → FIRE = SMOKE = 0, BUBBLE > 0, `w.energy() > 0`.
  - `testEffectsRespectCapacity`: capacità 10 → `count() ≤ 10`, nessuna eccezione.
- [ ] **Step 2:** build+test → FAIL.
- [ ] **Step 3:** implementare.
- [ ] **Step 4:** build+test → verde.
- [ ] **Step 5:** commit `feat(effects): fuoco, fumo, scintille e lampo delle esplosioni`.

### Task 10: bruciatura, braci nel cratere e tremolio della camera

**Files:**
- Create: `src/graphics/renderer2d/CameraShake.java`, `src/effects/Smolder.java`
- Modify: `src/terrain/TerrainRenderer.java`, `src/core/config/MapSettings.java`, `resources/config/map.properties`
- Test: `src/tests/TerrainRendererTest.java`, `src/tests/CameraShakeTest.java`, `src/tests/SmolderTest.java` (+ `RunAllTests`)

**Interfaces:**
- Produces:
  - `MapSettings.scorchWidth` (`terrain.scorchWidth` 12, 0–100 px).
  - `void TerrainRenderer.scorch(double cx, double cy, double radius)`: per le celle DIRT a distanza `d` in `(radius, radius + scorchWidth]`
    memorizza il massimo tra il valore presente e `0.8 · (1 − (d − radius)/scorchWidth)` in un `byte[]` grande quanto la
    mappa; ridisegna la regione (nuovo `TerrainMask.markDirty(IntRect)` pubblico, clippato). `colorAt` scurisce verso il nero
    di quel valore, bordo compreso; BEDROCK escluso.
  - `CameraShake(double maxOffset, Random random)`: `add(double strength)` (0–1, somma limitata a 1), `update(double dt)` (decadimento
    lineare, da 1 a 0 in 0.5 s), `double offsetX()`, `double offsetY()` = `maxOffset · forza² · casuale in [−1, 1]`, ricalcolati a ogni `update`.
  - `Smolder(int maxPerCrater, double duration, Random random)`:
    - `int ignite(TerrainMask m, WaterSurface w, double cx, double cy, double radius)`: numero di punti accesi. 0 se `radius < 25`. Sceglie
      da 1 a `maxPerCrater` direzioni casuali tra 30° e 150° (verso il basso), distanti almeno 25° tra loro; il punto è la prima cella DIRT
      tra `radius − 2` e `radius + 4` lungo la direzione; scartato se non c'è o se è nel liquido. Al massimo 24 punti vivi:
      oltre, si toglie il più vecchio.
    - `void step(double dt, ParticleSystem p, TerrainMask m, WaterSurface w)`: con `k` = vita residua / durata, emette SMOKE a `9·k` al secondo
      (raggio 5–9, vita 1.4–2.4, vy −30) e, finché `k > 0.5`, FIRE a 10 al secondo (raggio 4–7, vita 0.25–0.4, vy −25) e GLOW a 5 al secondo (raggio 35, vita 0.4). Punto rimosso a
      fine durata, se la sua cella non è più DIRT o se è nel liquido.
    - `int count()`.
- [ ] **Step 1: test che falliscono**:
  - `SmolderTest.testIgniteOnCraterFloor`: pavimento y ≥ 300, `carveCircle(400,300,40)` + `ignite` → 1 o 2 punti; dopo 1 s SMOKE > 0.
  - `testNoIgnition`: raggio 8, esplosione in aria libera, cratere sotto il liquido → 0.
  - `testExtinguish`: dopo `duration` → `count() == 0`; anche subito dopo aver scavato con `carveCircle(400,300,80)`.
  - `testScorch`: terreno pieno 100×100 senza tile, `carveCircle(50,50,10)` + `scorch(50,50,10)` con larghezza 12 → il pixel (50,64) è più
    scuro di prima, (50,80) identico a prima, (50,50) trasparente; un secondo `scorch` uguale non cambia nulla.
  - `testScorchOutOfMap`: centro (−5, −5) e NaN → nessuna eccezione.
  - `CameraShakeTest.testBoundsAndDecay`: dopo `add(1)` e 20 update `|offset| ≤ maxOffset`; dopo 0.6 s offset esattamente 0;
    `maxOffset = 0` → sempre 0; `add(5)` equivale a `add(1)`.
- [ ] **Step 2:** build+test → FAIL.
- [ ] **Step 3:** implementare.
- [ ] **Step 4:** build+test → verde.
- [ ] **Step 5:** commit `feat(match): bruciatura, braci nei crateri e tremolio della camera`.

### Task 11: esplosioni in `MatchState`, verifica visiva e prestazioni

**Files:**
- Modify: `src/states/MatchState.java`, `docs/user/README.md`, `CLAUDE.md`, `docs/sessions/SESSION_2026-12-15.md`

**Interfaces:**
- Consumes: tutto quanto prodotto dai Task 7–10.
- Produces (in `MatchState`):
  - Sprite caricati una volta in `onLoading`: fumo `tint 0x1A1818`, fuoco senza tinta (opacity 1), lampo `radial(0xFFFFE0A0, 0)`,
    scintilla `radial(0xFFFFB040, 0)`; polvere con `TerrainRenderer.dustColor()`, ricalcolata in `generateMap`.
  - `onExplosion`: `TerrainRenderer.scorch`, `ExplosionEffects.emit`, `Smolder.ignite`, `CameraShake.add(min(1, raggio/80))`, fermo immagine di
    `round(hitStop · ups)` step (non si somma: vale il massimo).
  - Fermo immagine: `onUpdate` salta `mWorld.update`; input, camera e tremolio continuano.
  - Tremolio: in `onRender` la camera viene spostata dell'offset e riportata indietro nel `finally`.
  - Click destro di debug e nuovo comando `explode x y [raggio]` → `ExplosionSystem.explode(x, y, raggio, explosion.push · raggio/40)`;
    raggio di default `debug.carveRadius`. Il comando `carve` resta solo cratere.
  - `drawExplosions` dopo `drawSurfaceEffects`. Overlay: riga particelle con fuoco, fumo e scintille.
- [ ] **Step 1:** implementare; build+test → verde.
- [ ] **Step 2: verifica visiva** con script, sui temi SAND, ICE e LAVA (`regen 12345`): 3 `dummy` attorno a un punto a terra,
  `explode` al centro, screenshot a +0.08, +0.3, +0.8 e +4 s. Atteso: lampo, poi fuoco, poi fumo scuro leggibile su ogni sfondo;
  a +4 s solo fili di fumo da 1–2 punti del cratere;
  manichini lanciati in direzioni opposte e poi fermi dentro la mappa; bordo annerito. Una `explode` nel liquido: splash senza fuoco.
- [ ] **Step 3: prestazioni**: 10 `explode` in un secondo con overlay → FPS ≥ 55 e `particelle scartate 0` a sessione
  sbloccata; se è bloccata, annotarlo e chiedere la verifica all'utente.
- [ ] **Step 4:** log senza ERROR/WARN; `Assestamento completato` presente dopo le esplosioni.
- [ ] **Step 5:** documentazione: README (click destro = esplosione, comandi `explode`/`dummy`, chiavi `explosion.*` e `terrain.scorchWidth`),
  CLAUDE.md (stato "M2 completata → prossima M3", `Settings.explosion()`, nuovi file), sessione.
- [ ] **Step 6:** commit `feat(match): esplosioni giocabili in debug` + tag `m2b` e `m2` (dopo la review finale del branch).
