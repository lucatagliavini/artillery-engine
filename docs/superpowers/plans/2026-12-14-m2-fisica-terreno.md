# M2 — Fisica contro il terreno: piano di implementazione

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** corpi circolari (sfere, detriti) che cadono, rimbalzano, scivolano e si addormentano
sulla maschera del terreno senza attraversarla né tremare, entrano in acqua con splash e
affondano; `isSettled()` dice quando tutto è fermo.

**Architecture:** componenti ECS a dati puri in `ecs/components`; logica nei sistemi in
`ecs/systems` (stage PHYSICS: `MotionSystem` → `TerrainCollisionSystem` → `WaterSystem`;
POST_UPDATE: `LifetimeSystem`). Le query geometriche sulla maschera (raggio, ventaglio di
raggi) stanno in `terrain/TerrainQuery`, puro Java e testabile senza ECS. Le risorse uniche
(maschera, acqua, particelle, vento) arrivano ai sistemi **per costruttore**; il vento come
`DoubleSupplier`. Alla rigenerazione della mappa `MatchState` ricostruisce il `World`.

**Tech Stack:** Java 25, OpenJFX 25.0.2 (solo rendering), nessuna libreria esterna, test da `main()`.

**Spec:** `docs/superpowers/specs/2026-12-14-artillery-engine-design.md` — sez. 5.3, 5.4,
5.5, 5.10, 5.11 ("Chi la usa"), 5.12, 6, 9 (M2).

## Global Constraints

- Java 25, OpenJFX 25.0.2, nessuna libreria esterna; niente JUnit: test = classi con `main()`
  nel package `tests`, registrate in `tests.RunAllTests`.
- Commenti, log e documentazione in italiano; standard `docs/specs/CODING_STANDARDS.md`
  (prefissi `m`/`f`/`n`/`b`/`v`/`i` come nel codice esistente).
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

Test che li fissano: Task 4 (`testSpawnInsideSolidGetsOut`, `testNonFiniteBodyRemoved`,
`testSubstepCap`, `testFallsOutOfMapRemoved`), Task 7 (`testManyBodiesPerformance`).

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
  `LifetimeComponent`, `DebrisComponent`, `WaterBodyComponent`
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
  - `WaterBodyComponent { final double fMass; boolean bSubmerged; double fTimeUnderwater; double fBubbleAccumulator; }` — costruttore `(mass)`.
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
spost = v·dt; n = max(1, ceil(|spost| / r)); se n > maxSubsteps → n = maxSubsteps (+ DEBUG)
passo = spost / n; contatto = false
ripeti n volte:
    dir = v normalizzata (se |v| < 1e-9: (0,1))
    c = fan(mask, pos, r, dir, π, rayCount, extra = |passo|)
    se c == null: pos += passo; continua
    pos += dir · clamp(c.minDist - r, 0, |passo|)          // avanza fino al contatto
    vn = v·n
    se vn < 0:                                             // va verso il solido
        vt = v - vn·n
        v = vt·(1 - attrito) - n·vn·bounciness
        se -vn > bounceMinSpeed: nBounces++ (DEBUG "rimbalzo")
    espelli(pos): fino a 4 volte: e = fan(mask, pos, r, n, 2π, 2·rayCount, 0);
        se e == null o e.minDist >= r - 0.01: stop; pos += e.n · (r - e.minDist + 0.01)
    contatto = true; interrompi (i sotto-passi restanti di questo step si perdono)
Sleep.bContact = contatto
se nMaxBounces >= 0 e nBounces >= nMaxBounces → rimuovi (DEBUG)
```

Il corpo addormentato è gestito dal Task 5 (qui: saltato se `bAsleep`).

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
       `vy > 0` → `Splashes.splash(water, particles, x, vy, fMass, r)` + DEBUG WATER "corpo in acqua".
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
  `src/states/MatchState.java`, `docs/user/README.md`, `CLAUDE.md`, `docs/sessions/SESSION_2026-12-14.md`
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
    CircleCollider(r), Gravity(1), Bounce(0.35, 0.25, −1), Sleep, WaterBody(1.0), ShapeRender(cerchio pieno, layer PROJECTILE);
    `static Entity debris(World w, double x, double y, double vx, double vy, double r, double lifetime)` →
    come sopra ma Bounce(0.5, 0.3, 3), WindAffected(0.5), Lifetime(lifetime), Debris, WaterBody(0.3),
    colore terra `MapSettings.colorDirt`, layer DEBRIS.
  - `MatchState`:
    - `buildWorld()` chiamato da `generateMap`: nuovo `World`; registra `MotionSystem(physics, () -> fWind)`,
      `TerrainCollisionSystem(mask, physics)`, `WaterSystem(water, particles, mask, water(), physics)`,
      `LifetimeSystem`, `RenderSystem(renderer)`. Rimuovere da `onUpdate` le chiamate dirette
      `mWater.step`/`mParticles.step` (ora nel `WaterSystem`).
    - Debug F6: `debug.spawnCount` sfere con x casuale nella vista corrente, y = bordo alto della
      vista + 20, raggio 4–10, colore da una palette fissa di 6 colori; Shift+F6: 12 detriti dal
      punto del mouse con velocità a ventaglio verso l'alto (300–600 px/s), r 2–3, vita 6 s.
      `Random` dedicato con seed = seed della mappa.
    - Comandi di script: `spawn [n]`, `debris x y [n]`.
    - Log INFO PHYSICS quando `isSettled` passa da falso a vero dopo uno spawn:
      `"Assestamento completato in %.2f s (%d corpi)"`.
    - Overlay F3: riga `corpi           %d (svegli %d)  splash %d`.
  - Tasti README: F6 / Shift+F6.

- [ ] **Step 1: test che falliscono** (`BodiesTest`):
  - `testSphereComponents`: `Bodies.sphere` crea un'entity con tutti i componenti elencati e layer PROJECTILE.
  - `testDebrisComponents`: `nMaxBounces == 3`, `LifetimeComponent` presente, layer DEBRIS.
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
  `physics.*` e `water.sinkTime/drag/buoyancy/sinkBubblesPerSecond`), CLAUDE.md (stato "M2 completata →
  prossima M3", package `game/`, `Settings.physics()`; corregge la frase "Accesso solo via
  `Settings.get()`" → `Settings.get()/map()/camera()/water()/physics()`), sessione.
- [ ] **Step 7:** commit `feat(match): corpi fisici in scena, debug F6 e assestamento` + tag `m2`
  (dopo la review finale del branch).
