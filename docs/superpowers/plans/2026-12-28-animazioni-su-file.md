# Animazioni su file, tre modi di rialzarsi, fucile e camera — Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** animazioni in file JSON modificabili senza toccare il codice, tre modi di rialzarsi con prese vere sul terreno, effetto del fucile sui personaggi, camera graduale nell'incursione.

**Architecture:** il package nuovo `animation` (Java puro) legge i file e calcola gli angoli in un istante; `PuppetPose` li usa al posto delle formule. Il
rialzarsi è calcolato da `RiseLayout`, senza stato: pose chiave, punti di presa fissi sul terreno, braccia e gambe piegate per raggiungerli. Fucile e
camera sono indipendenti e vengono per primi.

**Tech Stack:** Java 25, OpenJFX 25.0.2, Jackson 3.3.1 (solo lettura dei file), test headless con `main()` in `tests`.

**Spec:** `docs/superpowers/specs/2026-12-28-animazioni-su-file-design.md` (approvata)

## Global Constraints

- Italiano per commenti, log e documentazione; prefissi e stile di `docs/specs/CODING_STANDARDS.md`.
- Unica libreria nuova: Jackson (`tools.jackson` core e databind 3.3.1, `jackson-annotations` 2.23) in `lib/`. La importa solo `animation.AnimationReader`.
- Il package `animation` non dipende da `graphics`.
- Traiettorie, urti e mira non cambiano. Nessun file letto durante la partita, salvo la ricarica in debug. Almeno 60 FPS.
- Fermo, cammino, abbassato, salto, volo e disteso restano identici a oggi (1e-9).
- Un file sbagliato non impedisce mai l'avvio: ERROR nel log e riserva.
- Unità dello scheletro: figura alta 1043; a grandezza di gioco (80 px) 1 px = 13 unità.
- Ogni classe di test nuova va in `tests.RunAllTests`; ultima riga attesa `=== TUTTI I TEST PASSATI ===`.
- Branch `animazioni-su-file`; un commit per task, niente push senza ok dell'utente. `AGENTS.md` resta fuori dai commit finché l'utente non decide.

**Build e test** (Git Bash; "suite" nei passi seguenti). Prima del Task 3 si omette `lib/*`:
```bash
JFX="C:/Program Files/Java/OpenJFX/javafx-sdk-25.0.2/lib"
rm -rf out/build && javac -d out/build -cp "$JFX/*;lib/*" $(find src -name "*.java") && java -ea -cp "out/build;$JFX/*;lib/*" tests.RunAllTests
```

## Precisazioni alla spec (decise qui)

- `punti` è ammesso solo con `avanza: stato`, e `durata` c'è se e solo se l'appoggio è `punti`. Altro = file non valido.
- Con `avanza: strada` conta la parte frazionaria del ciclo per scegliere la posa, e dopo l'ultima si torna alla prima; le onde usano i cicli interi.
- Le onde avanzano coi cicli se `avanza` è `strada`, coi secondi dall'inizio dell'animazione se è `punti`, col tempo di gioco negli altri casi.

## Review Focus

1. **Personaggio sotto un soffitto basso o in una grotta che si rialza**: trova il pavimento, non il soffitto → Task 7.
2. **Colpo che arriva mentre ci si rialza**: il volo riparte dall'inclinazione attuale, senza scatti → Task 8.
3. **Tre bombe che spingono lo stesso personaggio nello stesso step, o fucilata seguita da bomba**: vale l'ultima spinta che fa volare → Task 8.
4. **Bersaglio dell'incursione vicino al bordo alto della mappa**: nessuna divisione per zero, la camera arriva comunque → Task 2.
5. **Ricarica con F10 di un file salvato a metà dall'editor**: resta la versione precedente, il gioco continua → Task 5.

## File

| File | Responsabilità |
|---|---|
| `src/effects/HitEffects.java` | particelle del colpo su un personaggio |
| `src/graphics/renderer2d/StrikeCamera.java` | tre fasi della camera nell'incursione |
| `src/animation/{Face,Channel,Quantity,Support,Contact,Easing,Advance}.java` | enum; ognuno con `key()` = nome nel file |
| `src/animation/{Moment,Value,Key,Animation,Frame}.java` | dati e calcolo |
| `src/animation/AnimationReader.java` | JSON → record, controlli |
| `src/animation/{Cast,AnimationLibrary}.java` | `personaggio.json`; raccolta, riserve, ricarica |
| `src/graphics/puppet/RiseLayout.java`, `LimbSolver.java` | prese sul terreno; piega di braccia e gambe |
| `src/game/character/{RiseChoice,RiseRules}.java` | scelta dello stile |
| `src/ecs/components/HitKind.java` | mischia, diretto, esplosione |

---

# Fase 1 — Fucile e camera

### Task 1: Effetto del fucile sul personaggio

**Files:**
- Create: `src/effects/HitEffects.java`, `src/tests/HitEffectsTest.java`
- Modify: `src/ecs/systems/PhysicsEvents.java`, `src/game/weapon/DirectBehavior.java:30-40`, `src/states/MatchState.java` (`onUpdate`, dopo `mWorld.update`)
- Test: `src/tests/WeaponSystemTest.java`

**Interfaces:**
- Produces: `record PhysicsEvents.Struck(Entity entity, double x, double y, double dirX, double dirY) implements Event`;
  `void PhysicsEvents.struck(Entity e, double x, double y, double dirX, double dirY)`; `static void HitEffects.emit(ParticleSystem p, WaterSurface w, double x, double y, double dirX, double dirY)`

- [ ] **Step 0:** `git switch -c animazioni-su-file`; commit di spec, requisiti, nota di sessione e questo piano: `docs: design e piano delle animazioni su file`.
- [ ] **Step 1: test che falliscono**
  - `WeaponSystemTest.testDirectHitIsSignalled`: arma diretta contro un personaggio a destra e poi a sinistra → un solo `Struck` in `ev.all()`, `entity` = colpito,
    `Math.signum(dirX)` = verso del colpo, `x` entro 1 px dal bordo della figura. Contro il terreno: nessuno `Struck`.
  - `HitEffectsTest.testParticles`: `emit(p, w, 300, 100, 1, 0)` → `count(FLASH) == 1`, `count(GLOW) == 1`, `count(SPARK) == 10`, `count(HAZE)` 4 o 5; nessuna `FIRE`, `SMOKE`, `DUST`.
  - `HitEffectsTest.testUnderwater`: punto sotto la superficie → solo `BUBBLE`.
  - `HitEffectsTest.testInvalid`: coordinate `NaN` → zero particelle.
- [ ] **Step 2:** suite → non compila (`struck` e `HitEffects` mancanti).
- [ ] **Step 3: implementazione.** `DirectBehavior.fire` chiama `struck` prima di `push`. `HitEffects` usa `emitEffect`: `FLASH` raggio 16, 0,08 s; `GLOW` raggio 40, 0,2 s; `SPARK` in un ventaglio di ±50°
  attorno a (−dirX, −dirY), 120–380 px/s, 0,2–0,45 s; `HAZE` nel verso del colpo, 20–70 px/s, raggio 7–12, 0,35–0,55 s. `MatchState` emette per ogni `Struck` in `mEvents.all()` dopo `mWorld.update`.
- [ ] **Step 4:** suite verde.
- [ ] **Step 5: a occhio.** Script con `aim`, `fire` e due `shot` (0,03 s e 0,2 s dopo lo sparo) contro un personaggio vicino: l'effetto si vede ed è sul punto colpito.
- [ ] **Step 6:** commit `feat(weapons): effetto del colpo diretto sul personaggio`.

### Task 2: Camera graduale nell'incursione

**Files:**
- Modify: `src/graphics/renderer2d/StrikeCamera.java`, `src/game/weapon/WeaponSystem.java`, `src/states/MatchState.java` (`onUpdate`, `afterStrikeChoice`), `src/states/MatchDebug.java:150-172`
- Test: `src/tests/CameraControllerTest.java`, `src/tests/AirStrikeTest.java`

**Interfaces:**
- Produces:
  - `static List<Vector2D> WeaponSystem.strikeBombs(World w)`: posizioni dei proiettili vivi di armi `AIR_STRIKE`
  - `StrikeCamera(CameraController c, double fViewW, double fViewH)`
  - `boolean StrikeCamera.update(boolean bChoosing, Supplier<Vector2D> mTarget, List<Vector2D> lBombs, double fDt)`: `mTarget` è chiesto una volta alla fine
    della scelta; se dà `null` (arma cambiata) torna lo zoom di prima e il metodo ritorna `true`, altrimenti sempre `false`
  - `void StrikeCamera.release()`: attivo solo durante la caduta

- [ ] **Step 1: test che falliscono** (`CameraControllerTest`, mappa 3840x1080, vista 1280x720, `DT` 1/120; bombe simulate: y = 20 + 450·t², x = 920…1080 a passi di 40, sganci ogni 40/600 s, bersaglio (1000, 650)):
  - `testStrikeCamera` adattato: scelta → `minZoom`; bersaglio `null` → `true` una volta e zoom 1,5.
  - `testStrikeFallIsGradual`, da zoom 1,0 e 2,0, facendo girare anche `CameraController.update`: zoom della `Camera2D` mai decrescente; `z[i+1]/z[i] <= 1.05`; ogni bomba viva e il bersaglio dentro la
    vista; a metà caduta (y = 335) zoom < 90% di quello finale; 1,5 s dopo l'ultimo impatto zoom e posizione uguali all'inquadratura finale di oggi (tolleranza 1e-2 e 1 px).
  - `testStrikeReleased`: `release()` a metà caduta, poi `moveTo(2000, 500)` → gli update seguenti non cambiano più obiettivo né zoom; all'incursione dopo funziona di nuovo.
  - `testStrikeTargetAtTop`: bersaglio con y ≤ quota di sgancio → valori finiti e camera sul bersaglio entro 1 s.
  - `AirStrikeTest.testFiveBombsOnTarget`: `strikeBombs` arriva a 5 elementi e torna vuota.
- [ ] **Step 2:** suite → non compila.
- [ ] **Step 3: implementazione.** Fasi: ferma, scelta, caduta. In caduta, a ogni step:
  ```
  u = max(u, clamp((y della bomba più bassa − yPartenza) / (yBersaglio − yPartenza), 0, 1))   // yPartenza = y della prima bomba vista; bersaglio non più in basso: u = 1
  senza bombe: u = min(1, u + dt / 0.3)
  k = smoothstep(u);  zoom = zMin · (zPrima / zMin)^k;  centro = lerp(centroMappa, bersaglio, k)
  box = bombe vive ∪ bersaglio, allargato di 60 px virtuali
  zoom = min(zoom, zoom che contiene box);  centro = il più vicino che contiene box
  ```
  Con `u = 1` e nessuna bomba la fase finisce. `MatchState` calcola il bersaglio come fa oggi `afterStrikeChoice`; con `true` chiama `centerOnActive()`. `MatchDebug` chiama
  `mStrikeCamera.release()` dove oggi rilascia `mShotCamera`, e anche allo zoom con Ctrl + rotella.
- [ ] **Step 4:** suite verde. **Step 5:** a occhio, script con `strike` e 5 `shot` tra lo sgancio e l'impatto: zoom progressivo.
- [ ] **Step 6:** commit `feat(camera): zoom graduale sulle bombe dell'incursione`.

---

# Fase 2 — Sistema su file

### Task 3: Modello e calcolo delle animazioni

**Files:**
- Create: gli enum, `Moment`, `Value`, `Key`, `Animation`, `Frame` in `src/animation/`; `src/tests/AnimationTest.java`
- Modify: `Face` passa da `PuppetParts.Face` a `animation.Face` (import in `Gaze`, `PuppetPose`, `PuppetParts`, `GazeTest`, `PartSheetTest`, `PuppetTest`)

**Interfaces:**
- Produces:
  - `enum Channel`: `busto, testa, braccio_vicino, gomito_vicino, braccio_lontano, gomito_lontano, coscia_vicina, ginocchio_vicino, coscia_lontana, ginocchio_lontano, respiro`
  - `enum Contact`: `mano_vicina, mano_lontana, ginocchio_vicino, ginocchio_lontano, piede_vicino, piede_lontano, sedere, pancia`
  - `enum Advance`: `tempo, strada, velocita_verticale, stato` · `Support`: `piedi, passo, nessuno, punti` · `Easing`: `lineare, morbida, seno`, con `double apply(double u)` (u; u²(3−2u); sin(uπ/2)) ·
    `Quantity`: `velocita, velocita_verticale, rotazione, pendenza`
  - `record Moment(double time, double cycles, double progress, double speed, double verticalSpeed, double spin, double slope)`
  - `record Value(double base, List<Wave> waves, List<Follow> follows)` con `double at(double fPhase, Moment m)`;
    `record Wave(double amplitude, double rate, double phaseDeg, boolean half, Scale scale)` (`scale` null = 1);
    `record Scale(Quantity q, double from, double to, double low, double high)`; `record Follow(Quantity q, double factor, double min, double max)`
  - `record Key(double at, Easing easing, Map<Channel, Value> angles, String like, Face face, Set<Contact> contacts, double turn, double slope, double shift, double height, boolean mirrorHead, boolean turnAround)`
    (`like` null se ci sono gli angoli)
  - `record Frame(double[] angles, Face face, boolean mirrorHead)` con `double get(Channel c)`
  - `record Animation(String id, Advance advance, Support support, double duration, List<Key> keys)` con `Frame sample(Moment m, Function<String, Animation> mOthers)`, `double turnAt(double u)`,
    `double turnAroundAt()` (1 se nessuna posa ha `turnAround`)

`Scale` = `low + (high − low)·smoothstep((q − from)/(to − from))`; `Follow` = `clamp(q·factor, min, max)`; `Wave` = `scale · ampiezza · s`, `s = sin(rate·fase + phaseDeg)`, con `half` `max(0, s)`; con `strada` la fase è `2π·cicli`.
Faccia e `mirrorHead` di un istante sono quelli della posa verso cui si va (come `PuppetPose.mix` oggi).

- [ ] **Step 1: test che falliscono** (`AnimationTest`):
  - `testKeys`: due pose 0→10 e 1→20 in `stato`: 0,25 → 12,5 lineare, 11,5625 morbida, 13,8268 (±1e-4) seno; prima della prima e dopo l'ultima resta la più vicina.
  - `testWaves`: 1,5·sin(2,4·t) a t = 0,7; mezza onda con fase 90° = `max(0, cos)`.
  - `testScaleAndFollow`: scala 0–220 → 0,25–1 a 0, 110, 220, 500 = 0,25, 0,625, 1, 1; `Follow` 0,06 ±35 a 1000 = 35.
  - `testLike`: posa `like` = posa dell'altra animazione nello stesso `Moment`.
  - `testRoadWraps`: `strada`, pose a 0 e 0,5: a 1,25 cicli vale come a 0,25; a 0,75 è a metà tra la seconda e la prima.
- [ ] **Step 2:** non compila. **Step 3:** implementazione. **Step 4:** suite verde. **Step 5:** commit `feat(animation): modello e calcolo delle animazioni`.

### Task 4: Lettura dei file

**Files:**
- Create: `src/animation/AnimationReader.java`, `src/tests/AnimationReaderTest.java`, `lib/` (3 jar)
- Modify: `.idea/libraries/lib.xml`, `CLAUDE.md` (comandi, regola sulle librerie, struttura), `docs/specs/CODING_STANDARDS.md` (regola sulle librerie, sezione Test)

**Interfaces:**
- Produces: `static Animation AnimationReader.read(Path mFile) throws AnimationException`; `static Cast AnimationReader.readCast(Path mFile) throws AnimationException`; `AnimationException extends Exception`, messaggio con file, percorso
  nel JSON e riga se nota; `record Cast(Map<String, String> animations, double fallTime, double jumpPushTime, double landingTime, double landingAmount, double stepCycle)` con `static final Cast DEFAULT`

- [ ] **Step 1:** scarica da Maven Central con `Invoke-WebRequest` (`curl` può fallire sulla revoca del certificato) `tools/jackson/core/jackson-core/3.3.1`, `tools/jackson/core/jackson-databind/3.3.1`,
  `com/fasterxml/jackson/core/jackson-annotations/2.23`; confronta lo SHA-1 con il file `.sha1` accanto. Aggiungi `lib/` a `lib.xml`.
- [ ] **Step 2: test che falliscono** (`AnimationReaderTest`, file scritti in una cartella temporanea):
  - `testFull`: esempio della spec (sez. 7) completato, coi commenti `//` → stessi valori nel record; `respiro` assente = 0; `arrivo` assente = `lineare`.
  - `testRejected`, ognuno lancia `AnimationException` il cui messaggio contiene il nome del file: chiave ignota; angolo mancante; `NaN`; `a` non crescente; `pose` vuoto; né `angoli` né `come`; entrambi; `appoggio` sconosciuto;
    `punti` senza `durata`; `durata` senza `punti`; `punti` con `avanza` diverso da `stato`; `voltati` in una posa con appoggi diversi dai due piedi, o seguita da una che li ha; `altezza` insieme ad `appoggi`; JSON troncato.
  - `testLineInMessage`: JSON troncato → il messaggio contiene il numero di riga.
- [ ] **Step 3:** non compila. **Step 4: implementazione.** `JsonMapper` con `FAIL_ON_UNKNOWN_PROPERTIES`, `FAIL_ON_MISSING_CREATOR_PROPERTIES`, `ALLOW_JAVA_COMMENTS`; record privati che rispecchiano il file, poi conversione in `Animation`.
  Un valore è un numero o un oggetto: serve un deserializzatore dedicato. Chiavi facoltative dichiarate come tali, così le altre restano obbligatorie.
- [ ] **Step 5:** suite verde coi comandi nuovi. **Step 6:** commit `feat(animation): lettura dei file con Jackson`.

### Task 5: Raccolta, riserve, ricarica e file di oggi

**Files:**
- Create: `src/animation/AnimationLibrary.java`, `resources/animations/{fermo,cammino,abbassato,carica_salto,salto,volo,disteso,personaggio}.json`, `src/tests/AnimationLibraryTest.java`
- Modify: `src/core/Settings.java`, `src/states/MatchDebug.java`

**Interfaces:**
- Produces: `Settings.ANIMATIONS_DIR = Path.of("resources", "animations")`; `AnimationLibrary Settings.animations()`; `static AnimationLibrary AnimationLibrary.load(Path mDir)`; `void reload()`; `Animation get(String mId)` (mai null);
  `boolean has(String mId)`; `Cast cast()`; `Frame sample(String mId, Moment m)`

- [ ] **Step 1: test che falliscono** (`AnimationLibraryTest`):
  - `testShipped`: i file del repository si caricano senza WARN né ERROR.
  - `testBrokenFile`: un file con una chiave ignota → un ERROR col nome del file; `has` falso; `get` ritorna la posa ferma di riserva; gli altri file funzionano.
  - `testCircular`: `a` come `b` e `b` come `a` → ERROR, entrambe in riserva; riferimento inesistente → ERROR.
  - `testReloadKeepsPrevious`: file valido, poi troncato, `reload()` → stessa `Animation` di prima e un ERROR; corretto, `reload()` → valori nuovi.
  - `testMissingCast`: `personaggio.json` assente → `Cast.DEFAULT` e ERROR. `testMissingFolder`: cartella assente → ERROR, nessuna eccezione.
- [ ] **Step 2:** non compila. **Step 3: implementazione.** Nel caricamento e in `reload` si costruisce una mappa nuova e la si sostituisce solo alla fine. `Settings.load` la crea dopo `Log.configure`.
- [ ] **Step 4: i file.** Valori copiati da `PuppetPose`. Traduzioni non ovvie:
  - `salto`: pose a −300 (`PUSH`), 0 (`TUCK`), 260 (`REACH`), `arrivo: morbida`.
  - `carica_salto`: posa a 0 `come: fermo`, a 1 `GATHER` con `arrivo: seno`.
  - `cammino`: ginocchia 8 + `mezza_onda` da 46, fase 90° (vicino) e 270° (lontano); `respiro` pulsazione 2.
  - `volo`: `scala` su `velocita` 0–220 → 0,25–1; braccia `segue` `rotazione` 0,06 ±35, cosce 0,036 ±21.
  - `personaggio.json`: `animazioni` (situazione → id), `stacco_caduta` 0.15, `stacco_salto` 0.08, `atterraggio` {`durata` 0.24, `intensita` 0.7}, `ciclo_passo` 0.9444444444444444.
- [ ] **Step 5:** F10 (solo `debug=true`) e comando di script `animations` chiamano `reload()`. Suite verde.
- [ ] **Step 6:** commit `feat(animation): animazioni di oggi in resources/animations`.

### Task 6: Le pose vengono dai file

**Files:**
- Create: `src/tests/LegacyPose.java` (copia di `PuppetPose` com'è ora, mai più modificata), `src/tests/PoseIdentityTest.java`
- Modify: `src/graphics/puppet/PuppetPose.java`, `src/graphics/puppet/CharacterRenderSystem.java:130`

**Interfaces:**
- Consumes: `Settings.animations()`, `Animation.sample`
- Produces: `PuppetPose.of(...)` con la stessa firma; `static PuppetPose PuppetPose.from(Frame f)`; `static Support PuppetPose.supportOf(CharacterComponent c)`

- [ ] **Step 1: test.** `PoseIdentityTest.testSameAsLegacy`: tutti i campi di `PuppetPose.of` e `LegacyPose.of` uguali entro 1e-9 (e stessa faccia) per: fermo, abbassato, cammino (`fWalked` 0–80 a passi di 0,7), caricamento (`fWindup` 0,05–1), aria per salto e
  per caduta (`vy` −400…400, `fStateTime` 0–0,3), atterraggio (0–0,3 s), sbalzato (`fTilt` −180…180, `fTiltSpeed` ±900, `fLying` 0, 0,5, 1, `bTouched` sì e no, velocità 0–500), rialzo (`fRise` 0–1); attivo e non; verso ±1; tempi 0–3 s.
- [ ] **Step 2:** il test passa con le formule attuali (è la rete di sicurezza).
- [ ] **Step 3: implementazione.** Togli `idle`, `walk`, `crouch`, `GATHER`, `PUSH`, `TUCK`, `REACH`, `LYING` e le costanti finite nei file; restano mira, sguardo, miscela con l'inclinazione e il rialzarsi di oggi, che prende le pose dai file. Il renderer
  piega i piedi se `supportOf(c) == Support.piedi` (e a terra); durante il vecchio rialzo resta vero come oggi.
- [ ] **Step 4:** suite verde, `PuppetTest` senza modifiche alle attese. Prova: cambia un angolo in `fermo.json` → `PoseIdentityTest` fallisce; ripristina.
- [ ] **Step 5:** FPS con tutti i personaggi in scena, prima e dopo, un `shot` con overlay per partita: ≥ 59 (limite dello schermo 60).
- [ ] **Step 6:** commit `feat(animation): le pose dei personaggi vengono dai file`. **Fine fase 2: prova a mano dell'utente** (deve sembrare tutto uguale).

---

# Fase 3 — Appoggi e tre modi di rialzarsi

### Task 7: Prese sul terreno

**Files:**
- Create: `src/graphics/puppet/LimbSolver.java`, `src/graphics/puppet/RiseLayout.java`, `src/tests/RiseLayoutTest.java`
- Modify: `src/graphics/puppet/Puppet.java` (`Joint`, `pieces`, `blend`, `gap` visibili nel package), `src/graphics/puppet/CharacterRenderSystem.java`

**Interfaces:**
- Produces:
  - `record LimbSolver.Bend(double upper, double lower)`; `static Bend LimbSolver.arm(double dx, double dy)` (dalla spalla al pugno) e `static Bend LimbSolver.leg(double dx, double dy, double fBuild)` (dall'anca alla suola): angoli nelle convenzioni
    di `PuppetPose`, gomito e ginocchio ≥ 0; bersaglio troppo lontano = arto teso verso di esso
  - `static List<Placed> RiseLayout.layout(Animation a, double u, Function<String, Animation> mOthers, double fBuild, Ground g)`
  - `static double CharacterRenderSystem.groundOffsetFar(TerrainMask m, double x, double fFeet, double fReach)`

**Algoritmo di `RiseLayout`** (non deducibile dai test):
```
pendenza terreno = atan((g(300) − g(−300)) / 600), ±60°, 0 se manca
figura(k)  = pose della chiave k, corpo girato di turn + slope·pendenza, bacino a x = shift·1043,
             y tale che il più basso dei suoi appoggi tocchi terra (senza appoggi: height·1043 sopra il terreno a x)
presa(c,k) = x dell'appoggio c in figura(k0), con k0 prima chiave della serie continua che contiene k; y = terreno a quella x
u tra le chiavi i e i+1, e = arrivo(u): angoli, rotazione e bacino interpolati con e
per ogni appoggio di arto c: peso w = lerp(c in i, c in i+1, e); arto = lerp(angoli scritti, LimbSolver verso presa(c), w)
ginocchio a terra: coscia che porta il ginocchio alla quota; lo stinco resta come scritto, salvo un piede in presa
fino a 3 volte: se una presa è fuori portata abbassa il bacino (al massimo di 0,1 figure); se testa, mani o bacino sono sotto terra alza il bacino; ricalcola gli arti
terreno NaN: quota sotto il bacino; se manca anche quella, 0
```
`groundOffsetFar`: parte dalla quota dei piedi; se lì è pieno sale fino alla prima aria, se è vuoto scende fino al primo pieno, entro `fReach`; altrimenti `NaN`. Media su `GROUND_SPAN` come `groundOffset`.

- [ ] **Step 1: test che falliscono** (`RiseLayoutTest`, animazione di prova scritta nel test: prono con pancia → mani → mani e ginocchia → piedi):
  - `testLimbSolver`: punto raggiunto entro 1e-6 per bersagli in portata; gomito e ginocchio ≥ 0; fuori portata: arto teso, angoli finiti.
  - `testHoldsDoNotSlide`: pendenze −0,8, −0,4, 0, 0,4, 0,8, corporature 0,8, 1, 1,25, 200 valori di `u`: mani e piedi in presa si spostano ≤ 26 unità, ginocchia ≤ 52.
  - `testNothingBelowGround`: stessi casi: nessun pezzo oltre 60 unità sotto terra; con appoggi, nemmeno oltre 60 sospeso.
  - `testMissingGround`: terreno `NaN` da x > 100 e ovunque → valori finiti.
  - `testGroundOffsetFar`: pendio a 45° a 70 px dai piedi → quota giusta (±1,5 px); **grotta con soffitto 40 px sopra i piedi → il pavimento, non il soffitto**; vuoto oltre `fReach` → `NaN`.
- [ ] **Step 2:** non compila. **Step 3:** implementazione. **Step 4:** suite verde. **Step 5:** commit `feat(puppet): prese di mani, ginocchia e piedi sul terreno`.

### Task 8: Rialzarsi dai file e scelta dello stile

**Files:**
- Create: `src/ecs/components/HitKind.java`, `src/game/character/RiseChoice.java`, `src/game/character/RiseRules.java`, `resources/animations/{rialzo_fatica,rialzo_scattante,rialzo_comico,raddrizzarsi}.json`, `src/tests/RiseRulesTest.java`
- Modify: `PhysicsEvents`, `ExplosionSystem:127`, `DirectBehavior`, `Tumble`, `CharacterStateSystem`, `CharacterComponent`, `CharacterSheet`, `CharacterSettings` e `game.properties` (via `character.riseTime`), `Cast`, `AnimationReader`, `personaggio.json`,
  `AnimationLibrary`, `PuppetPose`, `CharacterRenderSystem`, `Settings`, schede `mainframe_1`, `mainframe_2`, `consulente_2`, `MatchState`, `MatchDebug`
- Test: `PuppetTest`, `CharacterSystemTest`, `CharacterConfigTest`, `ConfigTest`

**Interfaces:**
- Produces:
  - `enum HitKind { MISCHIA, DIRETTO, ESPLOSIONE }` con `key()` minuscolo; `Pushed(..., HitKind kind)`; `push(..., double fMaxSpeed, HitKind kind)`
  - `record RiseChoice(String all, Map<HitKind, String> byHit)` con `NONE`; campo in coda a `CharacterSheet`, che conserva il costruttore a 14 argomenti; `Cast.rises()`: `Map<HitKind, String>`
  - `RiseRules(AnimationLibrary mLibrary)`: `Animation choose(CharacterComponent c)`; `void force(String mId)` (null = regola); `static void check(List<TeamSettings> l, AnimationLibrary a)`
  - `CharacterComponent.hitKind`, `CharacterComponent.mRise` (l'`Animation` in corso: una ricarica non la cambia)
  - `Tumble.update(c, vx, vy, bContact, nx, ny, Function<CharacterComponent, Animation> mRise, fDt)`; spariscono `tuck`, `roll`, `stand`
  - `RiseLayout.layout(CharacterComponent c, List<Placed> lStart, List<Placed> lStanding, Function<String, Animation> mOthers, double fBuild, Ground g)`: ingresso e arrivo graduali attorno al metodo del Task 7

- [ ] **Step 1: i quattro file**, pose e appoggi dalle tabelle della spec (sez. 12). Durate 1,2, 0,5, 2,0 e 0,42 s. `voltati` sulla prima posa coi soli piedi. Nella Comica la testa: tre scosse con pose che alternano `testa_specchiata`. Faccia `SHOCKED` nella prima metà,
  poi `NORMAL`.
- [ ] **Step 2: test che falliscono**
  - `PuppetTest.testRiseIsGrounded` e `testShortRiseWhenUpright` riscritti, guidati da `Tumble` a 1/120: per ognuno dei tre stili, pendenze −0,8…0,8, corporature 0,8, 1, 1,25, verso ±1: busto < 40 unità tra due step (**ingresso e arrivo in piedi compresi**), niente oltre 60 unità sotto
    terra né sospeso (escluso il tratto senza appoggi della Scattante), prese ferme come nel Task 7 (escluso lo step in cui si volta), durata del file ±2 step, alla fine `!bRising && fTilt == 0`. `raddrizzarsi` da `fTilt = 20`: 0,42 s ±2 step.
  - `RiseRulesTest`: per ogni `HitKind` le tre precedenze (scheda per tipo, scheda per tutto, regola); senza essersi disteso sempre `raddrizzarsi`; nome inesistente o non `punti` → voce successiva, e un solo ERROR da `check`; `force`.
  - `RiseRulesTest.testShippedSheets`: Marax sempre `rialzo_fatica`; Sinergia e Luigy sempre `rialzo_scattante`; Fabry per esplosione `rialzo_comico`.
  - `CharacterSystemTest.testLastPushDecides`: colpo diretto e poi esplosione, anche nello stesso step → `ESPLOSIONE`; una spinta sotto `blownSpeed` non cambia il tipo.
  - `CharacterSystemTest.testHitWhileRising`: esplosione a metà rialzo → `BLOWN`, `bRising` falso, `fTilt` cambia di meno di 15° nel primo step.
  - `CharacterSystemTest.testGroundLostWhileRising`: terreno tolto → cade, nessuna eccezione, finisce in piedi. `testTumble`: l'attesa finale passa da 2,0 a 2,5 s.
  - `CharacterConfigTest`: chiavi `rise` assenti → `RiseChoice.NONE` senza WARN; `rise.esplosione=../x` → ERROR.
- [ ] **Step 3:** suite → non compila. **Step 4: implementazione.**
  - `Tumble` sceglie l'animazione quando il rialzo comincia; durante il rialzo `fTilt = mRise.turnAt(fRise)`, così un nuovo colpo riparte da lì.
  - `lookBack` gira il personaggio quando `fRise >= mRise.turnAroundAt()`, o a rialzo finito.
  - Ingresso: `blend` da `lStart` (posa e inclinazione in cui si era fermato, col calcolo di oggi) in 0,15 s. Arrivo: `blend` verso `lStanding` (`Puppet.layout` con `piedi`) nell'ultimo tratto.
  - A terra il renderer usa `RiseLayout` e `groundOffsetFar` con portata = altezza della figura; in aria `Puppet.layout` senza terreno.
  - Riserve: uno dei tre rialzi rotto → `raddrizzarsi`; `raddrizzarsi` rotto → posa in piedi `punti`, 0,42 s, scritta nel codice. `check` è chiamato da `Settings.load` e dopo ogni ricarica.
  - Comando di script `rise <id>` / `rise auto`.
- [ ] **Step 5:** suite verde; `grep -rn "riseTime" src resources` non trova niente.
- [ ] **Step 6:** commit `feat(characters): tre modi di rialzarsi scelti dal colpo e dal personaggio`.

### Task 9: Il turno aspetta chi si rialza

**Files:** Modify `src/game/team/TurnFlow.java:115`, `src/game/character/Tumble.java`; Test `src/tests/TurnFlowTest.java`

**Interfaces:** Produces `static boolean Tumble.anyRising(World w)`

- [ ] **Step 1: test che fallisce.** `testWaitsForRising`: mondo fermo, un personaggio con `bRising = true`, dopo lo sparo `advance` ritorna falso per 2 s; `bRising = false` → vero allo step dopo. `bRising` mai falso → passa comunque a `turn.settleTimeout`.
- [ ] **Step 2:** fallisce. **Step 3:** `bSettled = PhysicsQueries.isSettled(w) && !Tumble.anyRising(w)`. **Step 4:** suite verde. **Step 5:** commit `feat(match): il turno aspetta che tutti si siano rialzati`.

### Task 10: Regolazione a occhio, misure, documentazione

**Files:** Modify `resources/animations/*.json`, `CLAUDE.md`, `docs/sessions/SESSION_2026-12-28.md`; Create `docs/assets/GUIDA_ANIMAZIONI.md`

- [ ] **Step 1:** per ogni stile (`rise <id>`), in piano e in pendio, 8 `shot` da disteso a in piedi, a zoom 2. Guarda le immagini e correggi gli angoli: niente arti attraverso il corpo, gomiti e ginocchia dal lato giusto, si riconosce ogni fase della tabella. Dopo ogni ritocco suite verde.
- [ ] **Step 2:** partita con script, seed `941208307311989972`, le 4 armi: nessun WARN o ERROR; Marax, Sinergia e Luigy col loro stile.
- [ ] **Step 3:** FPS come nel Task 6, con 5 bombe e più personaggi che si rialzano: ≥ 59.
- [ ] **Step 4:** `GUIDA_ANIMAZIONI.md`: chiavi del file, appoggi, come aggiungere un'animazione, come assegnare un rialzo, F10. In `CLAUDE.md`: struttura, sezione Animazioni, tasto e comandi di script, stato. Nota di sessione aggiornata.
- [ ] **Step 5:** commit `docs: guida alle animazioni e stato del lavoro`. **Prova a mano dell'utente** prima di merge e push.
