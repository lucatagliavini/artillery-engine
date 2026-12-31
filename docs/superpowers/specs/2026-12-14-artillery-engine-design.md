# Motore di artiglieria a turni su terreno distruttibile — Design v1.0-alpha

**Data:** 2026-12-14 · **Stato:** approvato, M0 completata; acqua dinamica aggiunta e M1 divisa in M1a/M1b (2026-12-14); temi, sfondi e liquidi, esplosioni e particelle di fuoco/fumo aggiunti (2026-12-15) · **Progetto:** `DukeEngine` (nome cartella storico)

## 1. Intento

Un motore 2D Java/JavaFX per un gioco di artiglieria a turni su terreno distruttibile, nel
genere "Worms-like": due squadre di personaggi su una mappa generata proceduralmente, che a
turno si muovono, mirano e sparano; le esplosioni scavano il terreno. Il cuore del progetto è
una **fisica veloce e precisa contro un terreno a maschera di pixel**.

La **v1.0-alpha** serve a dimostrare che il motore funziona: niente sprite, solo geometria
placeholder (cerchi, rettangoli, linee) per personaggi, proiettili e detriti. Fanno eccezione, per
scelta dell'utente (2026-12-15), terreno, sfondi e particelle di fuoco e fumo, che usano immagini.
I personaggi sono **marionette** (deciso il 2026-12-15): pezzi ritagliati da immagini originali generate dall'utente,
montati e animati dal codice, senza fogli di animazione (sez. 5.15).

Il lavoro è diviso in **milestone** (sez. 9), ognuna testabile da sola, con log leggibili sia
dall'utente sia da Claude per il debug.

## 2. Obiettivi, non-obiettivi, anti-obiettivi

**Obiettivi v1.0-alpha**
- Terreno Perlin diverso a ogni partita (seed configurabile), distruttibile al pixel.
- Acqua **dinamica** (sez. 5.11): superficie che si increspa, splash con gocce, bolle che
  salgono e scoppiano; grafica curata anche con sola geometria.
- Fisica a cerchi contro la maschera: rimbalzi, attrito, sotto-passi anti-tunneling, sonno.
- Esplosioni che si **sentono** (sez. 5.13): chi è vicino viene sbalzato a raggera, anche con violenza.
- Personaggi che camminano su pendenze, saltano, si abbassano, mirano col mouse.
- 3 armi: granata (balistica a impatto), fucile (diretto), incursione aerea (dall'alto).
- Macchina a stati della partita completa, timer 30 s, camera smooth con zoom.
- HUD layout "A", vento visualizzato a particelle.
- Tutto configurabile da file `.properties`; log su file.

**Non-obiettivi v1.0-alpha** (dopo, ma l'architettura deve lasciare posto)
- Volti nell'HUD (in alpha: quadrati colorati).
- AI avversaria (in alpha: hotseat, entrambe le squadre umane) e robot AI come squadra nemica.
- Capitani con abilità uniche e reclutamento del capitano sconfitto al posto di un componente.
- Inventario con raccolta armi/bonus (in alpha: lista fissa per squadra).
- Acqua che sale (sudden death), suoni, menu principale, rete.

**Anti-obiettivi** (sarebbe un fallimento anche se "funziona")
- Proiettili che attraversano muri sottili, personaggi che tremano a terra, turni che non
  finiscono mai.
- Valori di gioco cablati nel codice invece che nei file di configurazione.
- Librerie esterne oltre JavaFX (vincolo di progetto).
- Nomi, armi o grafica copiati da giochi esistenti: tutto originale.

## 3. Vincoli

- Java 25, OpenJFX 25.0.2, nessuna libreria esterna (solo JDK + JavaFX). No JUnit: test
  manuali eseguibili da `main()` (stile `ecs/EcsTest.java`).
- Architettura a **composizione via ECS** esistente (`src/ecs/`): stato nei componenti,
  logica nei sistemi.
- Commenti/documentazione in italiano; standard in `docs/specs/CODING_STANDARDS.md`.
- Asse Y verso il **basso** (come lo schermo); unità = pixel di mondo, tempo in secondi.
- `Settings.java` resta l'unico punto d'accesso alla configurazione (legge i file).
- Repo git locale, branch `main`, commit per task.
- **Il codice di fisica/collisioni esistente (`src/math/**`) va mantenuto tutto**, anche se
  non usato dal nuovo gioco (richiesta esplicita: non si vuole riscriverlo in futuro).

## 4. Revisione del codice esistente (decisa)

Ricognizione fatta il 2026-12-14. Compilazione a tappeto pulita.

**Da tenere e riusare:** `core/GameLoop` (fixed timestep 120 UPS), `GameContainer`,
`GameWindow`, `states/*` (GameStateManager per stati applicativi), `ecs/**` (World,
ComponentStore, Stage, View, EcsTest), `graphics/renderer2d/*` (Renderer2D, Camera2D),
`graphics/Texture`, `inputs/*` (da estendere), `resources/TextureLoader`, `math/**` intero.

**Da tenere ma non usati dal gioco:** `math/physics/**` (RigidBody, PhysicsWorld,
ImpulseSolver, forze), `math/collision/**` (broadphase, narrowphase), `ecs/components/PhysicsBodyComponent`,
`ecs/systems/PhysicsSystem`. Restano compilabili e coperti da `EcsTest`. Le query
`RaycastUtils`/`OverlapUtils` e `SpatialGridBroadphase` potranno servire (es. fucile vs
personaggi, broadphase tra cerchi).

**Codice morto da rimuovere (M0):**
- `graphics/Pixel.java`, `graphics/ScreenPoint.java`, `inputs/ActionState.java` — eredità del
  raycaster, non referenziati.
- `GameCanvas`: pixel buffer (`WritableImage`, `PixelWriter`, `Texture` del canvas,
  `clearCanvas()`, `onRender()` vuoto). Resta solo il canvas + `GraphicsContext`.
- `Settings.CANVAS_WIDTH/HEIGHT` e `WINDOW_*` attuali (sostituiti dalle chiavi di sez. 5.0/5.10).
- `MathUtils`: costanti `BSP_*`, `isWallFacingCamera`, riferimenti statici a
  `GameContainer/GameWindow/GameCanvas/Texture` e `initMath(GameContainer)`.
- `Main.java`: istanza `new GameContainer()` inutilizzata.
- `resources/textures/**` (atlas Wolfenstein — asset di terzi —, floor, crate),
  `resources/maps/tiled-map-test.txt` (mappa del raycaster).
- `PlayState` attuale (demo ECS) → sostituito dal nuovo stato di gioco.

**Difetti da correggere (M0):**
1. **Tabelle sin/cos a zero senza `initMath()`**: `Vector2D.rotate`, `Circle`, `Polygon`
   restituiscono 0 nei test headless. Fix: costruire le tabelle in un inizializzatore
   statico di `MathUtils`.
2. **Dipendenza `math` → JavaFX**: `math.Vector2D` → `MathUtils` → `core.*`. Rimuovendo i
   riferimenti statici a core il package `math` torna puro Java (test headless senza JavaFX).
3. **Coordinate mouse sbagliate**: `MouseInput` converte in coordinate "texture" 800×600, ma
   il canvas disegna a dimensione finestra. Va sostituita dalla catena finestra → virtuale →
   mondo (sez. 5.0).
4. **Ridimensionamento finestra**: il canvas viene ridotto per mantenere l'aspect ratio ma non
   centrato né scalato. Sostituito dalla risoluzione virtuale con scaling FIT (sez. 5.0).

## 5. Architettura

### 5.0 Risoluzione e finestra (deciso dall'utente)

- **Risoluzione virtuale fissa** (default 1280×720, 16:9, da config). Camera, HUD, zoom e
  dimensioni della mappa ragionano solo in coordinate virtuali; il gioco ignora la
  dimensione reale della finestra.
- **Finestra ridimensionabile** + **fullscreen con F11**. Dimensione iniziale da config.
- **Scaling FIT**: a ogni frame `Renderer2D.begin()` applica un'unica trasformazione
  `scala uniforme = min(larghezzaReale/virtW, altezzaReale/virtH)` (anche non intera) +
  offset di centratura. Aree fuori dal 16:9 → **bande nere** (letterbox): nessuna
  deformazione, nessun giocatore vede "più mappa". Image smoothing attivo (rivisto il 2026-12-15).
- Il canvas occupa l'intera scena; la trasformazione virtuale è gestita dal renderer (scelta
  del builder se calcolarla in `GameWindow` o in un piccolo oggetto `Viewport`).
- **Mouse**: catena unica finestra → virtuale (inversa di scala+offset; fuori dall'area di
  gioco = clamp ai bordi) → mondo (inversa della `Camera2D`). L'HUD usa le coordinate
  virtuali.
- Futuro (non in alpha): modalità `INTEGER` (solo multipli interi) per pixel art nitida con
  le sprite; l'architettura deve permettere di aggiungerla come semplice opzione.

### 5.1 Package (nuovi in **grassetto**)

```
src/
├── Main.java
├── core/            GameLoop, GameContainer, GameWindow, GameCanvas, Settings
│   ├── **config/**  ConfigLoader (Properties + default), GameConfig, MapConfig, TeamConfig, WeaponConfig (records)
│   └── **log/**     Log (logger custom), LogCategory
├── ecs/             World, ComponentStore, ... (invariato)
│   ├── components/  + nuovi componenti (5.3)
│   └── systems/     + nuovi sistemi (5.4)
├── graphics/renderer2d/  Renderer2D (+ aggiornamento parziale texture), Camera2D
├── inputs/          InputManager, KeyInput, MouseInput (+ rotella, posizione mondo), **ActionMap**
├── math/            invariato (+ **math/noise/PerlinNoise**)
├── **terrain/**     TerrainMask, TerrainGenerator, TerrainRenderer, TerrainQuery (raycast su maschera)
├── **water/**       WaterSurface (simulazione a molle), WaterRenderer
├── **effects/**     ParticleSystem (gocce, bolle, anelli; poi vento ed esplosioni), ParticleRenderer
├── **game/**        logica specifica del gioco
│   ├── match/       MatchStateMachine, stati della partita, TurnTimer
│   ├── weapons/     WeaponType (sealed), Grenade, Rifle, AirStrike
│   ├── team/        Team, spawn
│   └── hud/         HudRenderer, WindParticles
├── states/          GameState, GameStateManager, **MatchState** (sostituisce PlayState)
└── resources/       TextureLoader
```

### 5.2 Terreno

- **`TerrainMask`**: griglia `width × height` di celle solido/vuoto (es. `byte[]` o
  `long[]` a bit; scelta del builder), più un **tipo** per cella per i bordi indistruttibili.
- **Generazione (`TerrainGenerator`)**: profilo di superficie da Perlin 1D (ottave
  configurabili) + eventuali cavità con Perlin 2D sopra soglia; seed da config (vuoto =
  casuale, sempre loggato per riprodurre la mappa). Livello dell'acqua da config (sez. 5.11).
- **Dimensioni**: default `3 × larghezza virtuale` per `1.5 × altezza virtuale` → 3840×1080.
- **Bordi**: sinistra, destra e alto chiusi da muri indistruttibili; il cielo sotto il bordo
  alto resta ampio per salti e incursione aerea (gli aerei volano sopra/al limite del bordo
  alto e non collidono col terreno).
- **Distruzione**: `carveCircle(cx, cy, r)` svuota le celle distruttibili nel cerchio e
  marca la regione **sporca**.
- **Rendering (`TerrainRenderer`)**: texture ARGB del terreno (colore placeholder +
  eventuale bordo/strato superficiale), caricata una volta; dopo ogni cratere si aggiorna
  **solo il rettangolo sporco** (non l'intera immagine). Richiede in `Renderer2D` un'API di
  aggiornamento parziale della texture cache (oggi esiste solo `invalidateTexture` totale).

- **Temi (2026-12-15, realizzato)**: `terrain.material` sceglie una delle 9 tile dell'atlas
  (`TerrainMaterial`, resa ripetibile da `TerrainTile`) e lo sfondo in parallasse abbinato
  (`ParallaxBackground`, `map.background`); il colore del bordo esposto è calcolato dalla tile
  (`terrain.edgeTone`). Il materiale cambia solo l'aspetto, non la fisica.
- **Bruciatura (M2b)**: ogni esplosione annerisce il terreno attorno al cratere (`terrain.scorchWidth`
  px, sfumata); resta per tutta la partita e sparisce solo con le celle scavate.

### 5.3 Componenti (nuovi)

Tutti dati puri (record o classi mutabili, a scelta del builder secondo le esigenze di
aggiornamento per-frame):

| Componente | Dati principali |
|---|---|
| `TransformComponent` (esistente) | posizione, rotazione, scala |
| `VelocityComponent` | velocità |
| `CircleColliderComponent` | raggio |
| `MassComponent` | massa relativa: granata 1, personaggio 4, detrito 0.3 (spinta delle esplosioni e splash) |
| `GravityComponent` | scala gravità (1 = normale) |
| `WindAffectedComponent` | fattore di influenza del vento |
| `BounceComponent` | bounciness, attrito, rimbalzi max (−1 = infiniti) |
| `SleepComponent` | flag addormentato, contatore step sotto soglia |
| `LifetimeComponent` | durata residua (detriti, effetti) |
| `CharacterComponent` | scheda, squadra, stato (a terra/in volo/sbalzato), abbassato, direzione, angolo mirino |
| `HealthComponent` | HP correnti/massimi |
| `TeamComponent` | indice squadra |
| `ProjectileComponent` | arma di origine, esplode all'impatto, proprietario |
| `ExplosiveComponent` (M4) | raggio cratere, danno massimo, spinta |
| `DebrisComponent` | marcatore detrito |
| `ShapeRenderComponent` (esistente) | forma + colore placeholder |
| `CameraTargetComponent` | marca l'entity che la camera deve seguire |

### 5.4 Sistemi (nuovi) e stage

| Stage | Sistema | Compito |
|---|---|---|
| PRE_UPDATE | `InputSystem` | traduce input → azioni del personaggio attivo (via `ActionMap`; punto di aggancio futuro per l'AI: un "controller" per squadra) |
| UPDATE | `CharacterControllerSystem` | camminata, salto, abbassarsi, mira, oscillazione mirino |
| UPDATE | `WeaponSystem` | carica, sparo, creazione proiettili / hitscan / incursione |
| PRE_UPDATE | `PhysicsEvents` | svuota gli eventi dello step precedente |
| PHYSICS | `MotionSystem` + `TerrainCollisionSystem` | integrazione (gravità, vento), sotto-passi, contatto esatto, rimbalzi, sonno |
| PHYSICS | `WaterSurface.step` | simulazione della superficie (sez. 5.11) |
| PHYSICS | `WaterSystem` (M2) | attraversamento della superficie → splash; sott'acqua: galleggiamento parziale + attrito, affondamento, rimozione dopo `water.sinkTime` (morte per annegamento in M4) |
| PHYSICS | `ParticleSystem.step` | gocce, bolle, anelli (sez. 5.12) |
| POST_UPDATE | `ExplosionSystem` | coda di esplosioni: cratere, spinta, detriti, effetti (M2b, sez. 5.13); danno con decadimento (M4) |
| POST_UPDATE | `LifetimeSystem`, `DeathSystem` | rimozione detriti, gestione morti |
| POST_UPDATE | `CameraSystem` | inseguimento/zoom smooth secondo lo stato della partita |
| RENDER | `TerrainRenderSystem`, `RenderSystem`, `ParticleRenderSystem` | terreno, entity, particelle vento |
| (fuori camera) | `HudRenderer` | HUD in coordinate schermo |

Il **terreno**, il **vento corrente** e lo **stato della partita** sono risorse uniche
condivise (non entity): il builder decide se aggiungere al `World` un registro di risorse o
passarle ai sistemi via costruttore.

### 5.5 Fisica contro la maschera (metodo dell'utente, deciso)

Per ogni corpo dinamico (cerchio) e ogni step fisso (120 UPS):
1. Integra velocità: gravità (`gravity × scala`) + vento (solo se `WindAffected`).
2. **Sotto-passi**: numero di sotto-passi tale che lo spostamento per sotto-passo ≤ metà
   raggio del cerchio (anti-tunneling).
3. In ogni sotto-passo il corpo avanza **fino al punto esatto di contatto** col terreno, mai oltre: ogni
   cella vicina conta come un quadrato pieno, quindi il cerchio non entra mai nella roccia, nemmeno su
   punte larghe 1 px (rivisto con l'utente, 2026-12-15: i soli raggi lasciavano buchi di circa 4 px).
   La **normale di contatto** resta quella a raggi: opposta alla media delle direzioni colpite, su raggi
   fissi e simmetrici tutto attorno; una punta che nessun raggio vede usa la direzione esatta.
   Di striscio il corpo scorre attorno alle sporgenze e il dislivello si paga in velocità; incastrato tra
   due sporgenze si ferma del tutto. Il terreno non regala mai energia.
4. Risposta: componente normale riflessa × `bounciness`, componente tangenziale ridotta
   dall'attrito di Coulomb (`physics.friction` × impulso normale: indipendente da `loop.ups`; sotto
   arctan(friction) i pendii trattengono il corpo); il corpo
   **prosegue con la nuova velocità per il tempo rimasto dello step**: un urto violento
   non deve sembrare "appiccicoso". Un contatto di striscio (velocità non diretta verso il solido)
   non frena l'avanzamento.
5. Conteggio rimbalzi: al raggiungimento di `maxBounces` il detrito viene rimosso; un
   proiettile "a impatto" esplode al primo contatto (terreno o personaggio).
6. **Sonno**: se velocità < soglia per K step consecutivi a contatto → addormentato
   (velocità 0, non più simulato) finché un'esplosione vicina o il terreno sottostante
   rimosso non lo risveglia.

**Eventi (`PhysicsEvents`)**: la fisica segnala per uno step `Impact` (inizio di ogni contatto e ogni
rimbalzo: punto, normale, velocità) e `Removed` (motivo: affondato, fuori mappa, non valido). Li leggono le
regole di gioco: granata che esplode al contatto, morte in acqua. Un corpo creato oltre i bordi viene rimosso
con WARN.

**`isSettled()`**: vero quando ogni corpo dinamico è addormentato o rimosso. Usato dalla
macchina a stati (caduta iniziale, assestamento a fine turno). **Timeout di sicurezza**
configurabile (default 8 s): oltre, il turno passa comunque e viene loggato un WARN.

N raggi, soglie di sonno, K, attrito: configurabili.

**Collisioni tra corpi (deciso dall'utente): nessuna.** Personaggi, detriti e corpi
dinamici collidono **solo con il terreno**; si attraversano tra loro (niente solver
cerchio-cerchio). Unica interazione corpo-corpo: **overlap proiettile ↔ personaggio**
(granata che esplode a contatto, hitscan del fucile), più l'effetto ad area delle
esplosioni. Per l'overlap si può usare `SpatialGridBroadphase`/`OverlapUtils` esistenti o
un test diretto (pochi corpi: scelta del builder).

**Ordine di disegno (deciso dall'utente)**: terreno → personaggi fermi → personaggio in
movimento (in primo piano) → proiettili → **detriti (ultimo piano, priorità visiva massima)**
→ effetti/particelle vento → HUD. Serve un campo/ordine di layer nel rendering
(es. `layer` in `ShapeRenderComponent` o ordinamento nel `RenderSystem`).

### 5.6 Personaggi

- Corpo: cerchio di raggio 11 px per la fisica; disegno a marionetta alto `character.height` px (68, deciso
  con l'utente il 2026-12-17), coi piedi sul terreno (su un pendio una gamba si piega) e la testa che sporge sopra.
- **Fermo a terra = addormentato** per la fisica: cammina spostato dalla sua logica; lo svegliano esplosioni e
  terreno che manca.
- **Camminata** (←/→ o A/D): avanza lungo la superficie; sale gradini fino a
  `maxStepHeight` px; si ferma davanti a pendenze/muri più alti; cade se perde il terreno.
  Non usa il rimbalzo: logica a parte sulla stessa maschera.
- **Direzione** *(scelta di Claude, rivista per le marionette)*: camminando guarda dove cammina; da fermo si gira
  verso il cursore, così il braccio non mira mai all'indietro. Il salto va dove guarda.
- **Salto** (↑ o W): impulso fisso in avanti nella direzione in cui guarda il personaggio;
  in volo è un cerchio balistico (senza rimbalzo, o rimbalzo molto basso); all'atterraggio
  torna a camminare. Prima dello stacco si accuccia per `character.jumpWindup` secondi (0.12), poi si distende,
  raccoglie le gambe nel punto più alto e le ridistende scendendo (deciso con l'utente, 2026-12-17).
- **Abbassarsi** (↓ o S): fermo sul posto, raccolto come in un salto mortale con i piedi piatti a terra; riduce
  l'oscillazione del mirino (non cammina).
- **Mirino**: segue sempre il cursore del mouse (angolo personaggio→cursore, in coordinate
  mondo). Per le armi imbracciate (granata, fucile) l'angolo **oscilla lentamente** in
  piedi; da abbassati l'ampiezza è ridotta (valori da config).
- **Sbalzato** da un'esplosione (sez. 5.13): diventa corpo balistico finché si assesta, poi torna a
  camminare. Nel primo volo è inclinato, tanto più quanto va veloce: a testa avanti se
  colpito alle spalle, sulla schiena se di fronte (deciso con l'utente, 2026-12-30); braccia e gambe hanno inerzia. Toccato il suolo si distende lungo
  il pendio (testa nel verso del volo, fino a 60°) e ci scivola sopra. Da fermo si rialza in `character.riseTime` (1.2 s), sempre appoggiato
  al terreno: porta le ginocchia sotto di sé, si raddrizza raccolto, poi da abbassato si alza; solo allora cammina.
  Appena si alza si gira verso chi ha sparato (il personaggio di turno al momento dell'esplosione; se ha colpito se
  stesso, verso l'esplosione). Le capriole a ogni urto sono state provate e scartate (deciso con l'utente, 2026-12-18). Niente ragdoll: il corpo è un
  solo pezzo tirato da una molla smorzata (`Tumble`), gli arti sono pose; la traiettoria resta quella del cerchio. Contro pareti, soffitto e bordi della mappa **rimbalza** e resta nella mappa.
  **Nessun danno da urto, caduta o volo**: conta solo il danno dell'esplosione (deciso
  dall'utente, 2026-12-15).
- **Caratteristiche** (deciso con l'utente, 2026-12-15), da 1 a 5, 3 = normale, uguali per giocatore e AI: **vita** (HP),
  **passo** (velocità), **salto** (forza), **mano ferma** (oscillazione del mirino), **braccio** (gittata dei lanci, M4),
  **stazza** (massa: quanto vola via). Valore = base × (1 + `character.statStep` × (n − 3)); per la mano ferma il segno è opposto.
- **Morte**: HP ≤ 0 o contatto con l'acqua → morto (placeholder: lapide/croce o cerchio
  grigio); resta nell'HUD sbiadito; salta i turni.

### 5.7 Armi (v1.0-alpha)

Controlli comuni: **rotella** = cambia arma (solo prima di sparare);
**Spazio o click sinistro** tenuto = carica, rilascio = spara (a carica piena spara da solo).

| Arma | Tipo | Comportamento | Default |
|---|---|---|---|
| Granata | balistica, con carica | velocità iniziale ∝ carica; vento; esplode al primo impatto | danno 45, raggio 40 px, munizioni ∞ |
| Fucile | diretto, senza carica | hitscan lungo il mirino (con oscillazione) fino a terreno o personaggio; **danno diretto** solo al personaggio colpito (non passa da `ExplosionSystem`), buco piccolo nel terreno se colpisce il terreno | danno 25, buco 8 px, spinta piccola, 2 colpi per turno, munizioni ∞ |
| Incursione aerea | dall'alto | selezionandola la **camera si allontana con zoom fino a mostrare l'intera mappa** (deciso dall'utente); click sinistro sceglie il punto (coordinate mondo), la camera torna sul punto; un aereo attraversa lo schermo e sgancia 5 bombe in fila centrate sul punto | ogni bomba danno 30, raggio 30 px; 1 per squadra per partita |

- **Secondo colpo del fucile** *(scelta di Claude)*: dopo il primo colpo, finestra di 5 s
  (config) per il secondo, personaggio fermo (solo mira); scaduta → il turno procede.

- **Danno da esplosione**: lineare da `danno` al centro a 0 al bordo del raggio, applicato a
  **tutti** (fuoco amico sempre attivo). **Spinta**: sez. 5.13, con raggio più ampio del danno.
- **Detriti**: a ogni cratere si generano N detriti (schegge irregolari che ruotano, fisica a cerchio) con velocità casuale verso
  l'esterno; rimbalzano fino a `maxBounces` poi spariscono; contano per `isSettled()`.
- Il **turno termina dopo lo sparo** (dopo il secondo colpo per il fucile); il timer si
  ferma al primo sparo.

### 5.8 Macchina a stati della partita

Sealed interface `MatchPhase` (o equivalente), gestita da `MatchStateMachine` dentro lo stato
applicativo `MatchState`:

```
Generazione → CadutaSquadre → InquadraSquadra → Panoramica → InizioTurno
     ↑                                                           ↓
     │            ┌──────────── (timer scaduto) ──────────────┐  Turno (muovi/mira/scegli/carica)
     │            ↓                                            │      ↓ sparo
  FinePartita ← FineTurno ← Assestamento ← Esplosione ← VoloProiettile
```

- **CadutaSquadre**: 4 personaggi per squadra lasciati cadere dall'alto; spawn
  `RANDOM` (default; distanza minima tra personaggi, sopra terreno valido, mai sopra
  l'acqua) o `GROUPED` (squadra 1 a sinistra, squadra 2 a destra). Finisce con
  `isSettled()`.
- **InquadraSquadra**: zoom smooth sulla squadra che inizia.
- **Panoramica**: la camera scorre la mappa per intero, poi torna con zoom sul primo
  personaggio.
- **Turno**: timer 30 s (config). Alla scadenza senza sparo → FineTurno.
- **VoloProiettile**: la camera segue il proiettile (per il fucile: transizione immediata).
- **Esplosione + Assestamento**: la camera resta sul punto d'impatto (allargando lo zoom
  se corpi sbalzati escono dall'inquadratura) fino a `isSettled()` o timeout.
- **FineTurno**: applica morti, controlla vittoria, passa alla squadra successiva e al suo
  prossimo personaggio vivo (rotazione tra i personaggi della squadra). Nuovo vento casuale
  in ±`windMax`.
- **Personaggio attivo che muore nel proprio turno** *(scelta di Claude)*: il turno termina
  subito → Assestamento → FineTurno.
- **FinePartita**: una squadra senza personaggi vivi perde; schermata placeholder con il
  vincitore e "premi un tasto per una nuova partita" (nuova mappa).
- **Eliminazione simultanea** (deciso dall'utente): se entrambe le squadre restano senza
  personaggi nello stesso turno, vince la squadra con il **totale di danni inflitti più
  alto nella partita**. *Scelte di Claude*: contano solo i danni inflitti alla squadra
  avversaria (il fuoco amico non conta, la morte in acqua non conta come danno); a parità
  esatta → pareggio. Serve quindi una statistica danni per squadra, aggiornata a ogni
  colpo e loggata a fine partita.

**Camera**: movimenti e zoom sempre interpolati (smooth); limiti ai bordi della mappa.
In alpha il giocatore **non** sposta liberamente la camera (scelta lasciata aperta per
dopo).

### 5.9 HUD (layout "A", approvato)

- Colonne ai lati in alto: squadra 1 a sinistra, squadra 2 a destra. Per ogni personaggio:
  "volto" (in alpha quadrato del colore squadra) + barra HP proporzionale ai massimi.
  Personaggio attivo con bordo evidenziato; morti sbiaditi.
- Timer in alto al centro.
- In basso al centro: arma selezionata (nome + munizioni) e barra di carica.
- Opzione `hud.chargeBar = BOTTOM | OVERHEAD` (default `BOTTOM`): con `OVERHEAD` la barra di
  carica compare sopra la testa del personaggio.
- **Vento**: nessun indicatore numerico; particelle leggere sullo schermo con direzione e
  velocità dal vento (vento 0 → poche particelle quasi ferme). Solo grafica, nessuna fisica.

### 5.10 Configurazione

File in `resources/config/`, letti con `java.util.Properties`; chiave mancante → default
nel codice + log WARN; valore invalido → default + log ERROR. `Settings.java` espone i valori
caricati.

- `game.properties`: `render.virtualWidth/Height`, `window.width/height` (iniziali),
  `window.resizable`, `window.fullscreen`, UPS, durata turno, timeout assestamento, gravità, fisica
  (N raggi, soglie sonno), esplosioni (`explosion.*`, sez. 5.13), carica massima, oscillazione mirino, modalità spawn, distanza
  minima spawn, `hud.chargeBar`, livelli di log, debug overlay.
- `map.properties`: dimensioni mappa, seed, parametri Perlin (scala, ottave, persistenza,
  soglia cavità), `windMax`, acqua (`water.level`, `water.columnSpacing`, `water.stiffness`,
  `water.damping`, `water.waveSpeed`, `water.ambientAmplitude`, `water.windAmplitudeFactor`,
  `water.maxDisplacement`, `water.splashImpulse`, `water.ambientBubblesPerSecond`, colori
  `water.colorTop/Bottom/Back` in `#AARRGGBB`), `particles.max`, tipo di liquido `water.type`
  (`WATER`/`LAVA`/`ACID`, solo aspetto), tema `terrain.material`, `map.background`, `terrain.scorchWidth`.
- `team1.properties`, `team2.properties`: nome, colore, elenco degli id dei personaggi.
- `characters/<id>.properties`: la **scheda**, separata dalla squadra (un personaggio può cambiare squadra): nome, testa,
  sopra, sotto, pelle, corporatura, sei caratteristiche.
- `kits.properties`: quali pezzi dei vestiti mostrano pelle nuda, da colorare.
- `weapons.properties`: parametri delle 3 armi (sez. 5.7).

### 5.11 Acqua dinamica (decisa con l'utente, prototipo approvato)

Riferimento visivo: onde che si increspano, splash e bolle "come nei classici del genere";
prototipo nel browser approvato con i parametri di default qui sotto.

- **Superficie = catena di molle** (`WaterSurface`): una colonna ogni `water.columnSpacing`
  px di mondo per tutta la larghezza della mappa; ogni colonna ha spostamento `h` (positivo =
  verso il basso) e velocità `v`. A ogni step fisso:
  `a = c²·(h[i-1] + h[i+1] − 2h[i]) / dx² − k·h[i] − d·v[i]`, Eulero semi-implicito
  con smorzamento implicito (`v = (v + (c²·lap/dx² − k·h)·dt) / (1 + d·dt); h += v·dt`, stabile
  per ogni `d ≥ 0`), estremi con derivata nulla. `c` = velocità di propagazione,
  `k` = rigidità, `d` = smorzamento. Clamp di sicurezza: `|h| ≤ water.maxDisplacement`,
  `|v| ≤ 2000` (mai NaN). Stabilità: `dt²·(4c²/dx² + k) ≤ 0.9·4`; se la config la viola
  vengono ridotti con WARN prima `k` (a metà del margine) e poi `c`.
- **Onde di sottofondo**: 3 sinusoidi lente sommate allo spostamento al momento della lettura
  (non simulate): l'acqua non è mai ferma. Il **vento** ne inverte la direzione di
  scorrimento secondo il segno e ne aumenta l'ampiezza (`× (1 + |vento| · water.windAmplitudeFactor)`).
  Nessun numero mostrato.
- **API**: `surfaceY(x)` (livello + molle interpolate + sottofondo), `isUnderwater(x, y)`,
  `impulse(x, dv, raggio)` (profilo a coseno), `splash(x, velocità, massa, raggio)` =
  impulso proporzionale a `velocità·√massa` + gocce e bolle (numero ∝ `velocità·massa`),
  `energy()` (per test e log).
- **Chi la usa**: in M1b un click di debug simula oggetti che cadono; da M2 il `WaterSystem`
  chiama `splash` quando un corpo attraversa la superficie scendendo. Granate e detriti
  affondano e spariscono **senza esplodere**; il personaggio affonda tra le bolle e muore
  (M4).
- **Grafica** (`WaterRenderer`, solo geometria): strato **posteriore** più scuro, sfasato e
  rialzato di 16 px, disegnato prima del terreno; strato **anteriore** semitrasparente con
  gradiente verticale (chiaro in superficie → blu scuro sul fondo), linea chiara di cresta e
  banda di riflesso, disegnato dopo i corpi (gli oggetti sommersi restano visibili e tinti).
  Disegnato solo per la porzione di mappa inquadrata.
- **Livello**: `water.level` = altezza della superficie a riposo misurata dal fondo della
  mappa. L'acqua che sale (sudden death) resta fuori dall'alpha, ma il livello è un campo
  modificabile a runtime.
- **Default (dal prototipo)**: spacing 4, rigidità 14, smorzamento 1.6, propagazione 220,
  ampiezza sottofondo 4, fattore vento 1.5, spostamento massimo 90.

### 5.12 Particelle (`ParticleSystem`)

- Sistema unico, **non ECS** (le particelle sono migliaia e senza logica di gioco): array
  paralleli a capacità fissa `particles.max` (default 2000); a pieno le nuove vengono
  scartate (conteggio loggato a DEBUG). Avanza a passo fisso nello stage PHYSICS.
- Tipi in M1b: **goccia** (gravità + vento; ricadendo in acqua muore e dà un piccolo
  impulso; muore contro il terreno), **bolla** (sale con oscillazione laterale; in
  superficie scoppia: impulso verso l'alto + **anello**), **anello** (effetto di 0.45 s).
  Bollicine ambientali dal fondale sommerso (`water.ambientBubblesPerSecond`); alla creazione della mappa il
  liquido ne contiene già, sparse a ogni profondità come a regime.
- Tipi in M2b (esplosioni, sez. 5.14): **fuoco**, **fumo**, **scintilla**, **lampo**.
- **Tabella dei tipi** (deciso con l'utente, 2026-12-15): ogni tipo con sprite è una riga di `ParticleSystem.Kind` con il
  suo `ParticleStyle` (immagine, livello, dritta o ruotata, crescita, dissolvenza, moto, luce). Un tipo nuovo =
  una riga, più un'immagine in `ParticleSprites.Art` se serve. Aggiunti **velo di fumo**, **filo di fumo** (braci) e
  **fiammella** (braci e lava: dritta, ferma alla base).
- **Lava densa**: bolle lente (0.15), onde smorzate (8) e lente (90 px/s), sottofondo a 0.3; ogni bolla che scoppia lascia una
  fiammella (`water.bubbleFlames`). Valori del tipo di liquido, sostituibili dalle chiavi `water.*`.
- In M6 lo stesso sistema ospita le particelle del vento.

### 5.13 Esplosioni (deciso con l'utente, 2026-12-15)

Intento: ogni esplosione deve farsi **sentire**. Oltre a distruggere il terreno, sbalza a raggera
chi è vicino; i personaggi possono volare via con violenza, fa parte del gioco.

Un'esplosione è `(x, y, raggio cratere, spinta)`. `ExplosionSystem` le accoda e le esegue in
POST_UPDATE, in quest'ordine:
1. **Cratere** (`carveCircle`) e bruciatura. Prima si scava, poi si spinge: nessuno resta nella roccia.
2. **Spinta**: impulso istantaneo, non forza continua, su ogni corpo con `MassComponent` entro
   `raggio cratere × explosion.blastFactor` (2.5). `d` = distanza dal centro al **bordo** del corpo:
   `Δv = spinta · (1 − d/raggioUrto) / massa`, sommata alla velocità.
   Direzione: dal centro dell'esplosione al corpo, più `explosion.lift` (0.35) verso l'alto, poi
   normalizzata (chi è a terra vola invece di strisciare). Corpo esattamente nel centro → verso l'alto.
   Velocità finale limitata a `explosion.maxSpeed` (1500 px/s). Il corpo addormentato si risveglia.
3. **Detriti** col colore del terreno, creati dopo la spinta; solo se è stato scavato qualcosa.
4. **Effetti**: particelle (sez. 5.14), braci, tremolio della camera, fermo immagine.

- **Scala**: `explosion.push` 2800 → un personaggio (massa 4) a ridosso parte a 700 px/s, circa
  mezzo schermo di volo. Ogni arma avrà la propria spinta (M4).
- **Braci** (`Smolder`, richiesta dell'utente): dopo un'esplosione di raggio ≥ 25 px che ha scavato, 1 o 2
  punti precisi sul fondo del cratere restano accesi per `explosion.smolderTime` secondi (5): un filo di
  fumo che sale e segue il vento, piccole fiamme all'inizio, un alone che si spegne. Si spengono subito se il
  terreno sotto viene scavato o sommerso. Solo effetto: nessun danno, non contano per `isSettled()`.
- **Tremolio** (`CameraShake`): spostamento solo in disegno, che decade; proporzionale al raggio,
  massimo `explosion.shake` px (0 = spento). Non altera camera né mouse.
- **Fermo immagine**: `explosion.hitStop` secondi (0.05; 0 = spento) di simulazione ferma, contati in
  step fissi per restare deterministici.
- **Nel liquido**: cratere e spinta uguali, ma splash e bolle al posto di fuoco e fumo.
- L'onda d'urto **attraversa la roccia** *(scelta di Claude: regola semplice e prevedibile)*.
- I corpi continuano ad **attraversarsi tra loro** (sez. 5.5).

### 5.14 Luci, fuoco e fumo (studio del 2026-12-15)

**Approcci valutati** (misure su Canvas JavaFX 25, GPU Intel, sprite da 48 px):

| Approccio | Esito |
|---|---|
| `BlendMode.ADD` / `MULTIPLY` per particella | resa buona, ma ogni disegno passa da un buffer temporaneo (`NGCanvas`): 1000 particelle ≈ +45 ms per frame. Scartato |
| Solo alpha normale | veloce, ma niente luce |
| **Alpha premoltiplicato, sempre `SRC_OVER`** | **scelto dall'utente**: alpha 0 + colore = luce additiva; alpha pieno = fumo/fuoco opaco; valori intermedi = transizione. 2000 particelle ≈ 2-4 ms |

- Blend mode veri ammessi solo per pochissimi disegni grandi per frame (al massimo 5).
- **Immagini** (generate dall'utente): `resources/textures/particles/fire.png` e `smoke.png`,
  1024×1024, griglia 3×3 di varianti su **nero puro**. `ParticleSprites` ricava l'alpha dalla
  luminosità (massimo dei canali), riduce a 128 px e colora il fumo: scuro per le esplosioni, colore
  del terreno per la polvere. Lampo e scintille sono sfumature radiali generate dal codice.
- **Colore dal codice** (2026-12-15): dei fogli conta solo la luminosità percepita, che sceglie il colore nella scala
  dell'immagine. Fuoco delle esplosioni da ambra a giallo intenso, senza rossi. Prompt: `docs/assets/PROMPT_PARTICELLE.md`.
- **Scintille**: ognuna porta una piccola luce, così resta visibile anche fuori dall'alone dell'esplosione.
- **Ordine di disegno**: fumo → fuoco → scintille → lampo, sopra corpi e liquido, sotto l'HUD.
- **Vita**: il fuoco sale e si spegne a pezzi (pochi sbuffi grandi al centro, molti piccoli e brevi ai bordi, 0.25-0.8 s); il fumo sale, cresce, segue il vento e
  dura 1-2 secondi. Rotazione casuale per variare le 9 forme.
- **Aloni (M2b)**: ogni esplosione emette anche un alone additivo largo e tenue che schiarisce ciò che ha
  intorno; le braci ne hanno uno piccolo.
- **Luce ambiente (M2c, deciso con l'utente)**: `light.ambient` per mappa (1 = giorno pieno). Un'immagine di
  buio e luci a bassa risoluzione (circa 320×180), ricalcolata a ogni frame, stesa una volta in `SRC_OVER`
  sotto l'HUD: alpha = buio, colore = tinta calda della luce. Esplosioni, braci e lava "bucano" il buio. Nessuna
  ombra proiettata. Ogni luce moltiplica un unico **buio residuo** per texel (`d *= 1 - L`), quindi luci sovrapposte non
  superano mai la luce piena: alpha = (1 - ambiente) · d, colore = (1 - ambiente) · (1 - d) · tinta. Con 1 non si
  calcola nulla. La lava fa luce per `water.lightReach` px sopra la superficie (160). Costo misurato: FPS entro
  2 dalla scena senza luce (10 esplosioni in un secondo, finestra e schermo intero).
- Smoothing delle immagini sempre attivo, terreno compreso (deciso con l'utente, 2026-12-15): la grafica è dipinta, non pixel art.
  La fisica resta esatta al pixel, perché usa la maschera e non l'immagine. I pezzi dei personaggi sono pronti a circa il doppio
  della misura a schermo: ruotati a misura esatta diventano sfocati, senza smoothing seghettati (provato il 2026-12-17).
- Immagine mancante → ERROR nel log e sfumature generate dal codice: il gioco prosegue.

### 5.15 Marionette e squadre (deciso con l'utente, 2026-12-15)

- Personaggio = **testa + sopra** (busto, braccio, avambraccio) **+ sotto** (coscia, gamba con scarpa), più colore della pelle e
  corporatura. Uno scheletro unico per tutti; le animazioni sono angoli calcolati dal codice. Accessori: dopo M3.
- Pezzi da fogli su magenta, riportati alla misura del manichino (`resources/characters/base/mannequin.png`), perché
  le immagini generate escono fino al 16% più grandi. Formato e prompt: `docs/assets/PROMPT_PERSONAGGI.md`.
- Pelle disegnata grigia e colorata dal codice; mani a pugno tondo disegnate dal codice; arti dietro = stessi pezzi, scuriti.
- Espressioni della testa (2026-12-16): normale, spaventata, mira, dolore, esultanza, KO. Quelle
  mancanti usano la normale. Dolore e KO arrivano con i danni (M4), esultanza con M4 e M6.
- Foglio mancante → ERROR e pezzi del manichino col colore della squadra: il gioco prosegue.
- Squadre: Consulenti, Sistemisti, Architetti, Operations, Developers, Mainframe. Operations è definita dal mestiere
  (turno di notte, cuffie), non dalla nazionalità. Nella v1.0-alpha: **Consulenti contro Sistemisti**.
- Personaggi ispirati a colleghi consenzienti: foto e nomi veri fuori dal repository.

## 6. Log e debug

- **Logger custom** (`core.log.Log`, nessuna libreria): livelli `TRACE/DEBUG/INFO/WARN/ERROR`,
  **categorie** (`CORE, CONFIG, RENDER, INPUT, TERRAIN, WATER, PHYSICS, CHAR, WEAPON, MATCH, CAMERA, HUD`)
  con livello per categoria da config.
- Output: console + file `logs/engine.log` (cartella ignorata da git), sovrascritto a ogni
  avvio (+ copia `engine.prev.log` del precedente). Formato a riga singola, facilmente
  filtrabile:
  `2026-12-14T10:15:02.113 [INFO ] [MATCH  ] t=12.350s Turno 3 → squadra 2, personaggio "name 2.3"`
  con `t=` tempo di gioco (step × dt) per correlare gli eventi.
- **Cosa loggare (INFO)**: avvio e config caricata (valori effettivi), seed mappa,
  transizioni di stato della partita, inizio/fine turno, arma e carica allo sparo,
  esplosioni (posizione, raggio, colpiti e danni), morti, vento del turno, `isSettled` +
  durata assestamento, timeout. **DEBUG/TRACE**: contatti e rimbalzi, sonno/risveglio,
  sotto-passi, input.
- **Overlay di debug** (tasto F3, in coordinate schermo): FPS/UPS, numero entity e corpi
  svegli, stato della partita, posizione mouse in mondo, opzionale disegno di raggi di
  collisione e normali.
- **Tasti di debug** (solo con flag `debug=true` in config): Maiusc + click destro = esplosione nel
  punto (il destro da solo guarda lontano, da M5), F5 = rigenera mappa, F6 = spawn sfere di test.

## 7. Test

Test manuali da `main()`, headless dove possibile (nessuna finestra), in un package
`test/` o accanto al codice come `EcsTest` (scelta del builder), più verifiche visive con
la finestra e lettura del log. Ogni milestone definisce i suoi criteri di accettazione
(sez. 9). `EcsTest` deve restare verde.

## 8. Lasciato al builder

Rappresentazione interna della maschera; record vs classi mutabili per i componenti;
registro risorse nel `World` o passaggio via costruttore; numero esatto di raggi e soglie
di default; aspetto preciso dei placeholder; formattazione della schermata di fine partita;
posizione dei test.

## 9. Milestone v1.0-alpha

Ogni milestone finisce con: compilazione pulita di `src/`, test della milestone verdi,
verifica visiva, log rivisto, commit + tag `m<N>`.

**M0 — Fondamenta pulite**
Rimozione del codice morto e fix dei difetti (sez. 4); `Log` + config loader con i 5 file
`.properties` ai default; risoluzione virtuale + scaling FIT + letterbox + F11 fullscreen +
catena mouse finestra→virtuale (sez. 5.0); `MatchState` vuoto al posto di `PlayState`;
overlay F3.
*Accettazione*: avvio senza errori; `logs/engine.log` contiene la config effettiva; `EcsTest`
verde; test headless di `MathUtils` (sin/cos senza init), di `ConfigLoader` (default,
chiave mancante, valore invalido) e della trasformazione finestra↔virtuale (scala, offset,
letterbox, andata e ritorno); visivo: ridimensionando la finestra e in fullscreen un
riquadro di prova resta proporzionato e centrato, e un marcatore segue esattamente il
cursore.

**M1a — Terreno** (tag `m1a`)
`PerlinNoise`, `TerrainGenerator`, `TerrainMask`, `TerrainRenderer` con aggiornamento
parziale; bordi; `map.properties`; camera con pan/zoom smooth e limiti di mappa; in debug:
click destro scava, F5 rigenera.
*Accettazione*: stesso seed → stessa mappa (test headless sull'hash della maschera); crateri
corretti e bordi indistruttibili (test headless); mappa visibile e navigabile in debug.

**M1b — Acqua e particelle** (tag `m1b` = `m1`)
`WaterSurface`, `ParticleSystem`, `WaterRenderer` e rendering delle particelle (sez. 5.11,
5.12); in debug: click sinistro = splash di prova (Shift = oggetto pesante), F7/F8 vento.
*Accettazione* (headless): un'onda si smorza fino a < 1% dell'energia iniziale in 10 s;
un impulso centrale si propaga in modo simmetrico; impulsi enormi non producono NaN; una
goccia che ricade in acqua sparisce e increspa la superficie; una bolla sale e scoppia in
superficie. Visivo: effetto equivalente al prototipo approvato.

**M2a — Fisica contro il terreno** (tag `m2a`)
Componenti fisici, `MotionSystem`, `TerrainCollisionSystem` (ray-fan, sotto-passi,
rimbalzi, attrito, sonno), detriti a vita limitata, `WaterSystem` (splash all'ingresso,
affondamento, rimozione), `isSettled()`; in debug F6
spawna sfere.
*Accettazione* (headless): una sfera lasciata cadere si ferma e dorme sul terreno senza
tremare; una sfera a velocità altissima contro un muro di 2 px non lo attraversa; un detrito
con `maxBounces=3` sparisce dopo 3 rimbalzi; `isSettled()` diventa vero. Visivo: pioggia di
sfere stabile.

**M2b — Esplosioni, fuoco e fumo** (tag `m2b` = `m2`)
`ExplosionSystem` (cratere, spinta, detriti, risveglio), `ParticleSprites` e particelle di fuoco, fumo,
scintille e lampo, bruciatura, tremolio, fermo immagine (sez. 5.13, 5.14); in debug il click destro
diventa un'esplosione.
*Accettazione* (headless): spinta nulla oltre il raggio d'urto, massima a ridosso, inversamente
proporzionale alla massa; un corpo a terra viene sollevato; un corpo sbalzato contro il bordo resta
nella mappa; esplosione nel liquido senza fuoco. Visivo: fuoco e fumo leggibili su sfondi chiari e
scuri, 60 FPS con più esplosioni ravvicinate.

**M2c — Luce ambiente** (tag `m2c`)
Buio regolabile per mappa e sorgenti di luce (sez. 5.14). Piano: `plans/2026-12-15-m2c-luce-ambiente.md`.
*Accettazione*: con `light.ambient=1` immagine identica a M2b; con 0.5 un'esplosione illumina terreno e
corpi vicini; 60 FPS.

**M3 — Personaggi e squadre**
Schede e squadre da config, spawn RANDOM/GROUPED con caduta, `CharacterControllerSystem` (camminata con
gradini, salto, abbassarsi, mira col mouse con oscillazione), comandi da tastiera e mouse (la rotella arriva con le
armi, M4), passaggio manuale tra personaggi in debug, marionette animate (sez. 5.15).
Piano: `plans/2026-12-15-m3-personaggi-squadre.md`.
*Accettazione*: un personaggio sale una pendenza dolce e si ferma davanti a un muro alto
(headless su mappa costruita a mano); salta sopra il muro; spawn rispetta distanza minima e
non finisce in acqua (test headless su 100 seed). Visivo: 8 marionette distinguibili a 36 px, 60 FPS.
*Stato (2026-12-17)*: implementata; mancano prova dell'utente, revisione del branch e tag `m3`.

**M4 — Armi ed esplosioni**
`WeaponSystem` (carica, rotella), granata, fucile (hitscan su maschera + personaggi),
incursione aerea; danno lineare in `ExplosionSystem` e spinta per arma (il resto è in M2b);
`HealthComponent`, morte per HP/acqua.
*Accettazione*: test headless dei danni (centro/bordo/fuori raggio), hitscan che si ferma sul
primo ostacolo; visivo: le 3 armi funzionano, personaggi sbalzati, crateri, detriti.

**M5 — Partita e camera**
`MatchStateMachine` con tutti gli stati, timer 30 s, rotazione squadre/personaggi, vento per
turno, camera che segue proiettile/esplosione con zoom, timeout di assestamento, fine
partita e nuova partita.
*Accettazione*: partita completa giocabile in hotseat fino alla vittoria; il log mostra ogni
transizione; turno con timer scaduto passa correttamente; test headless della macchina a
stati con eventi simulati.

**M6 — HUD, vento, rifinitura → tag `v1.0-alpha`**
HUD layout A (+ opzione OVERHEAD), particelle del vento, schermata di fine partita,
aggiornamento `CLAUDE.md` e `docs/user/README.md` (controlli definitivi).
*Accettazione*: partita completa con HUD corretto; cambio di `hud.chargeBar` e `windMax` da
config senza ricompilare.
