# Broadphase Benchmark — Design

**Stato:** proposto in brainstorming, discusso e concordato punto per punto con l'utente in
sessione 2026-07-13. **Non ancora formalmente approvato come spec finale** — da confermare a
inizio prossima sessione prima di passare a `superpowers:writing-plans`.

## Contesto

Follow-up pianificato da `docs/specs/2026-07-11-ecs-design.md` (sezione "Follow-up
pianificato"): benchmark comparativo tra le implementazioni di broadphase
(`BruteForceBroadphase`, `SpatialGridBroadphase`, `SweepAndPruneBroadphase`, tutte in
`src/math/collision/broadphase/`) usando entity gestite via ECS (`src/ecs/`), per capire
quale usare di default a scala realistica.

`BroadphaseDetector.getName()` è già documentato nel codice come "utile per il benchmark" —
l'interfaccia è stata progettata pensando a questo. `PhysicsWorld` è già pluggable
(`PhysicsWorld(BroadphaseDetector)`, `setBroadphase()`), nessuna modifica necessaria lì.

## Decisioni prese (una per una, con l'utente)

1. **Scope misura:** l'intero `PhysicsWorld.step()` end-to-end (forze + integrazione +
   broadphase + narrowphase + solver) per ogni algoritmo di broadphase — non il broadphase
   isolato. Più realistico, l'utente ha scelto questo pur sapendo che il segnale broadphase è
   diluito da costi fissi comuni a tutti e 3 gli algoritmi.
2. **Scala test:** serie crescente di body-count, distribuiti uniformemente in un'area 2D
   **fissa** (stessa area per ogni count testato) — quindi la densità **aumenta** al crescere
   del count (più corpi nella stessa area), scenario pensato per mostrare dove `BruteForce`
   degrada quadraticamente e gli altri due no.
3. **Shape/BodyType mix:** mix Circle/AABB, 80% DYNAMIC + 20% STATIC — più vicino a un livello
   di gioco reale (muri statici + nemici/oggetti dinamici).
4. **Output:** console (progress durante il run) + report Markdown persistito in
   `docs/benchmarks/` — la sessione precedente ha già notato che il risultato deve "capire
   quale usare di default", quindi va scritto da qualche parte, non solo stampato e perso.
5. **Warm-up JIT:** warm-up e misura separati — N step di warm-up scartati, poi M step
   misurati di cui si fa media/mediana. Niente JMH (nessuna libreria esterna, da CLAUDE.md).

## Architettura proposta

Nuovo package `src/benchmark/` (nessuna libreria esterna, stile manuale come `EcsTest` — niente
JUnit, eseguibile da `main()`):

- `BroadphaseBenchmark.java` — orchestratore. Per ogni body-count × ogni algoritmo di
  broadphase: costruisce uno scenario ECS (`ecs.World` con entity `PhysicsBodyComponent` +
  `TransformComponent`), collega un `PhysicsWorld` con il `BroadphaseDetector` sotto test
  (iniettato via costruttore, `PhysicsWorld(BroadphaseDetector)`), lo guida via
  `PhysicsSystem`/`World.update(dt)` per warm-up + step misurati, cronometra con
  `System.nanoTime()`, raccoglie i risultati.
- `BenchmarkReport.java` — prende i risultati grezzi, stampa tabella a console, scrive
  `docs/benchmarks/broadphase-results.md` (sovrascritto ad ogni run, con timestamp e
  raccomandazione finale generata dai dati, non hardcoded).

## Generazione scenario (per ogni body-count, riusato identico sui 3 algoritmi tramite seed RNG fisso per count — confronto equo a parità di layout iniziale)

- Count testati: 50, 200, 500, 1000, 2000, 5000, 10000
- Area del mondo fissa (es. 4000×3000, scala "livello di gioco") — stessa per ogni count
- Shape: Circle o AABB scelte a random, dimensione random (raggio/half-extent 5–25)
- 80% DYNAMIC + 20% STATIC, tutte create come entity ECS via `World.addComponent`
  (`PhysicsBodyComponent` + `TransformComponent`)

## Metodologia di misura

- `dt` fisso a 1/120 (UPS del progetto, da `Settings.java`)
- Per ogni (count, algoritmo): 100 step di warm-up scartati, poi 200 step misurati
  (`System.nanoTime()` attorno a `PhysicsWorld.step(dt)` / `World.update(dt)`), riportati
  come media/mediana/min/max in millisecondi

## Correctness cross-check

Allo step 0, per ogni count: esegue `update()+computePairs()` di tutti e 3 gli algoritmi
sulla stessa lista di Shape iniziale (istanze broadphase usa-e-getta separate da quelle
cronometrate), verifica che il conteggio delle coppie candidate coincida tra i 3 — gate di
sanità prima di fidarsi dei numeri di timing. Da loggare PASS/FAIL a console e nel report.

## Conclusione report

Raccomandazione auto-generata (non hardcoded): l'algoritmo con il tempo medio di step più
basso ai due count più alti testati (2000, 5000, 10000 — la "scala realistica" richiesta dal
follow-up dello spec ECS), riportata con i numeri reali del run.

## Aperto / da confermare a inizio prossima sessione

- Conferma finale del design sopra (l'utente ha approvato punto per punto durante il
  brainstorming ma non ha ancora dato l'ok esplicito alla sezione "Architettura" +
  "Generazione scenario" + "Metodologia" nel loro insieme prima che si scrivesse questo file)
- Dopo conferma: `superpowers:writing-plans` per produrre il piano di implementazione a task,
  poi esecuzione (probabilmente subagent-driven, come per il piano ECS — repository ancora
  non git-tracked salvo diversa decisione dell'utente)
- Non ancora deciso se aggiungere una voce `benchmark/` a CLAUDE.md (sezione Struttura
  Packages) — valutare in fase di piano
