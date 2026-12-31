# CLAUDE.md

Game engine 2D Java per un gioco di artiglieria a turni su terreno distruttibile (genere
"Worms-like"): fisica veloce e precisa contro un terreno a maschera di pixel, personaggi da
sprite sheet, armi e mappe custom. Il nome della cartella (`DukeEngine`) è storico: il vecchio
motore Build-like è archiviato nel tag git `pre-pivot-dukeengine`.

- **Design approvato:** `docs/superpowers/specs/2026-12-14-artillery-engine-design.md`
  (milestone M0–M6 verso `v1.0-alpha`)
- **Piani di implementazione:** `docs/superpowers/plans/`
- **Stato:** M4 armi completata (tag `m4`), in `main`. Climi (neve, sabbia, foglie...) in `main`. Animazioni descritte da file (tre modi di rialzarsi, scintille del fucile, camera dell'incursione) e volo con inerzia: in `main`. M5 (partita) in corso sul ramo `m5-partita`: tappa 1 (danni, vita, morte) fatta e provata; tappa 2 (UI/HUD) fatta e provata; tappa 3 (fasi della partita, camera col tasto destro, freccia sulla mappa) fatta e provata a mano; ritocchi dopo la prova (stivale-razzo, barre in percentuale, secondo timer) fatti, **da guardare**. Idee per dopo M5 (ruoli, provocazioni): `docs/superpowers/specs/2026-12-31-ruoli-e-provocazioni-idee.md`. Ultima nota: `docs/sessions/SESSION_2026-12-31-2.md`

## Ambiente

| Voce | Valore |
|------|--------|
| JDK | **Java 25** |
| UI/Runtime | **OpenJFX (JavaFX) 25.0.2** — `C:\Program Files\Java\OpenJFX\javafx-sdk-25.0.2\lib` |
| IDE | IntelliJ IDEA (modulo `ArtilleryEngine.iml`) |
| Sorgenti | `src/` · Risorse `resources/` · Config `resources/config/` · Log `logs/` |
| VCS | git locale, branch `main` (identità repo: config locale) |

## Comandi (Git Bash)

```bash
JFX="C:/Program Files/Java/OpenJFX/javafx-sdk-25.0.2/lib"
# build completa
rm -rf out/build && javac -d out/build -cp "$JFX/*;lib/*" $(find src -name "*.java")
# tutti i test (headless, nessuna finestra)
java -ea -cp "out/build;$JFX/*;lib/*" tests.RunAllTests
# avvio del gioco (opzionale: -Dengine.configDir=<cartella con game.properties>)
java -ea --enable-native-access=javafx.graphics --module-path "$JFX" --add-modules javafx.controls -cp "out/build;lib/*" Main
```

Il package `math` è puro Java (compila senza JavaFX). Test = classi con `main()` nel package
`tests` (+ `ecs.EcsTest`), raccolte da `tests.RunAllTests`; niente JUnit.

## Struttura Packages

```
src/
├── Main.java                 # Settings.load(config, logs/) poi Application.launch(GameContainer)
├── core/                     # GameLoop (fixed timestep, FPS/UPS, tempo di gioco), FramePacer (passi per fotogramma, ritmo regolare), GameContainer (F11), GameWindow, GameCanvas, Settings
│   ├── config/               # ConfigLoader (.properties con default/validazione), GameSettings, MapSettings, CameraSettings, WaterSettings, PhysicsSettings, ExplosionSettings, WeaponRules (record), DamageRules (danni e zone, da damage.properties e arma.properties), TerrainMaterial (temi: tile + sfondo), LiquidType (acqua/lava/acido)
│   ├── log/                  # Log (console + logs/engine.log), LogLevel, LogCategory
│   └── debug/                # DebugOverlay (F3), DebugScript (-Dengine.debugScript), PngWriter (screenshot F12 / shot)
├── states/                   # GameState, GameStateManager, MatchState (mappa, mondo, disegno), MatchDebug (tasti di prova, overlay, script, screenshot)
├── game/                     # Bodies (crea personaggi, sfere, manichini e detriti componendo le entity)
│   ├── character/            # Walker (camminata sulla maschera), CharacterCommand, CharacterControllerSystem (comandi → movimento), CharacterStateSystem (a terra / in aria / sbalzato), Tumble (assetto di chi è sbalzato: in avanti o sulla schiena in volo, disteso sul pendio, poi si rialza; solo aspetto), LimbInertia (arti di chi è sbalzato: molle verso la posa dei file), RiseRules (quale rialzo, da scheda e tipo di colpo), PlayerControls (tasti e mouse → comandi)
│   ├── team/                 # SpawnPlanner (punti di caduta), Squads (creazione, turno), TurnFlow (dopo lo sparo dice quando tutto e' fermo)
│   ├── match/                # MatchFlow (fasi della partita: caduta, presentazione, turno a tempo, assestamento, fine; vento e vincitore), MatchRules (da game.properties)
│   ├── weapon/               # WeaponCatalog/WeaponDef/WeaponParams/PlaneDef (armi da resources/weapons/), TeamArsenal (inventario), WeaponInput → WeaponCommand, WeaponSystem (scelta, carica, sparo), WeaponBehavior (Direct, Thrown, AirStrike), FigureHit (colpo contro figura), ProjectileSystem, AircraftSystem
│   └── damage/               # Blow (da dove viene un danno), DamageSystem (toglie vita, morte, danni per squadra), Graves (i morti diventano lapidi a fine turno)
├── water/                    # WaterSurface (catena di molle + onde di sottofondo/vento), Splashes, WaterRenderer (2 strati)
├── effects/                  # ParticleSystem (gocce, bolle, fuoco, fumo, luci; array paralleli a capacità fissa), ParticleStyle (aspetto e moto di ogni tipo), ParticleRenderer, ParticleSprites (sprite premoltiplicati, colori), ExplosionEffects, Smolder (braci), RocketTrail (fiamma e fumo dei razzi), LightMap (buio e luci a 320x180), LightSources (chi fa luce)
│   └── climate/              # ClimateDef (climi da resources/climates/), AmbientField (elementi attorno alla camera, pura logica), Gust (folate), ClimateSprites, AmbientRenderer (dietro, davanti, luminosi)
├── terrain/                  # TerrainMask (EMPTY/DIRT/BEDROCK, crateri, regioni sporche), TerrainQuery (raggi; contatto e avanzamento esatti di un cerchio), TerrainGenerator (Perlin), TerrainRenderer (texture + aggiornamento parziale), TerrainTile (tile ripetibile dall'atlas), IntRect
├── animation/                # animazioni da resources/animations/ (Java puro): Animation/Key/Value (pose chiave, onde, grandezze), AnimationReader (JSON severo, unico uso di Jackson), AnimationLibrary (tutte, F10 le rilegge), Cast (personaggio.json)
├── inputs/                   # InputManager, KeyInput, MouseInput (finestra/virtuale/mondo), GameAction
├── graphics/renderer2d/      # Renderer2D (immediate-mode + viewport FIT, updateTextureRegion), Camera2D (world<->screen), CameraController (smooth, limiti mappa), StrikeCamera (mappa intera per l'incursione), ShotCamera (segue il colpo lanciato), IntroCamera (presentazione), SettleCamera (a fine turno si allarga su chi vola via), CameraShake, ParallaxBackground, Viewport
├── graphics/puppet/          # PartSheet (ritaglio dal magenta, colore della squadra, contorni), PuppetParts (pezzi di un personaggio a 3 misure), PuppetPose (stato → angoli, dai file), Puppet (scheletro: angoli → posizione dei pezzi), RiseLayout (chi si rialza: mani, ginocchia e piedi fermi sul terreno), LimbSolver (piega un arto verso un punto), PuppetCast (pezzi delle squadre, costruiti una volta in parallelo; poi i fogli escono dalla memoria), Gaze (teste verso il colpo in volo, facce spaventate), CharacterRenderSystem (disegno in partita e mirino)
├── graphics/sprite/          # SpriteCutter (ritaglio dal fondo magenta, pezzi di un foglio, riduzione alle misure di gioco)
├── graphics/weapon/          # WeaponSprites (immagini di un'arma alle misure dei personaggi, provvisorie se mancano), WeaponArt (tutte, caricate all'avvio), WeaponRenderSystem (proiettili e aerei), Blasts (animazioni delle esplosioni, sotto le particelle)
├── graphics/ui/              # UiStyle (font, colori, margini comuni a HUD e menu), UiDraw (pannello, barra, freccia, testo con ∞, orologio LCD; coordinate 1280x720)
├── graphics/hud/             # MatchHud (colonne delle squadre con freccia verso chi è di turno, orologio, trucchi attivi), WeaponHud (arma, colpi, carica), DamageNumbers (numeri dei danni, coordinate mondo), TurnArrow (freccia su chi gioca), IntroBanner (chi comincia), EndScreen (vincitore)
├── graphics/                 # Texture
├── ecs/                      # ECS sparse-set: World, ComponentStore, Stage, GameSystem, View (+ EcsTest)
│                             #   components/ (dati) e systems/ (Motion, DebrisSpin, TerrainCollision, Water, Explosion, Lifetime, Render, PhysicsQueries, PhysicsEvents: urti, spinte e corpi rimossi)
├── math/                     # Vector2D/2i, MathUtils, noise/PerlinNoise, shape/, collision/, physics/ (mantenuti integralmente)
├── resources/TextureLoader.java
└── tests/                    # test manuali headless + RunAllTests
```

## Risoluzione e coordinate

- Risoluzione **virtuale** fissa (default 1280×720): camera, HUD e mappa ragionano qui.
- Finestra ridimensionabile, **scaling FIT** con bande nere (`Viewport`), F11 fullscreen.
- Mouse: finestra → virtuale (`Viewport.windowToVirtual`) → mondo (`Camera2D.screenToWorld`);
  usare `MouseInput.getMousePosition()` (virtuale) o `getWorldPosition(camera)`.
- Asse Y verso il **basso**.

## Armi

- Arma nuova = cartella in `resources/weapons/<id>/` con `arma.properties` e immagini; regole e prompt in `docs/assets/PROMPT_ARMI.md`.
- L'arma in mano la disegna `CharacterRenderSystem` sotto il braccio vicino. I colpi partono dalla linea di mira, non dalla bocca disegnata:
  `WeaponSystem` riceve solo la lunghezza della canna e non dipende dalla grafica.
- `lanciato`: `gravity` (frazione, 1 = granata) e `trail=true` (fiamma e fumo) fanno un razzo, come il Reboot del Capo.
- Danni: valori generali e zone (testa, corpo, gambe) in `resources/config/damage.properties`, danno base e moltiplicatori propri in
  `arma.properties` (`damage`, `damage.head/body/legs/radius`). F10 li rilegge; un valore sbagliato lascia quello di prima. Mai numeri di danno nel codice.
- Vivo = `HealthComponent.alive`, non `World.isAlive`: un morto resta nel mondo fino a fine turno. Script: `hurt <n>`.
- Tasti di prova (solo `debug=true`): F1 munizioni infinite, F2 tempo infinito, F4 tutte le armi alla squadra di turno, Maiusc + click destro esplosione.

## Partita

- Fasi in `game.match.MatchFlow`, che non conosce la grafica: camere, freccia e schermate leggono la sua fase. Regole in `game.properties` (`turn.time`,
  `turn.deathPause`, `wind.max`, `match.intro`).
- Tasto destro tenuto = guarda lontano (`camera.lookAhead`): spostamento sommato in `CameraController.look`, l'obiettivo non lo vede.
- Con `-Dengine.debugScript` presentazione, vento casuale e tempo che scade sono spenti: `match` li accende. Altri comandi: `kill <1|2>`, `confirm`
  (Invio), `look <x> <y>|off`. Nella caduta iniziale (circa 0.8 s) `next` e i comandi dei personaggi non hanno effetto.

## Disegno delle particelle

- Sempre `SRC_OVER` con sprite premoltiplicati (alpha 0 + colore = luce additiva). Mai `setBlendMode` per
  particella: ogni disegno passerebbe da un buffer temporaneo (1000 particelle ≈ +45 ms per frame).
- Tipo nuovo = una riga in `ParticleSystem.Kind`; immagine e colori in `ParticleSprites.Art`; prompt in `docs/assets/PROMPT_PARTICELLE.md`.

## Animazioni

- File in `resources/animations/`, regole in `docs/assets/GUIDA_ANIMAZIONI.md`. Le pose stanno solo lì: nel codice restano la mira e la riserva se manca un file.
- F10 (solo `debug=true`) rilegge i file; script: `reload`, `rise <id>|auto`.
- Rialzarsi: `rise` / `rise.<colpo>` nella scheda, poi `rialzi` in `personaggio.json`. Un colpo nuovo dichiara il suo `HitKind` in `PhysicsEvents.push`.

## Font

- In `resources/fonts/`, ognuno col suo file di licenza (SIL OFL): **DSEG7 Classic** per il timer, **Lilita One** per titoli e testi, **Baloo 2** solo
  per `∞`, che a Lilita One manca. Scelti con l'utente (2026-12-30). Si usano solo tramite `graphics.ui.UiStyle`.

## Climi

- Clima nuovo = cartella in `resources/climates/<id>/` con `clima.properties`, più un foglio 3x3 bianco su nero se serve una forma. Solo aspetto: il vento
  vero resta costante, le folate non spostano i colpi. In prova: comando di script `climate <id> [intensità]`, F7/F8 per il vento.

## Strumenti per immagini e audio

- Deciso dall'utente (2026-12-30): solo questi due. Mistral Vibe da riga di comando scartato, non genera immagini.
- **Immagini: Codex** (`codex exec`), comando e prompt in `docs/assets/PROMPT_ARMI.md` e `PROMPT_PERSONAGGI.md`. Il magenta esce impuro
  (circa `#FB0BF9`). Se il filtro rifiuta un soggetto non aggirarlo: disegnarlo a codice o a mano.
- **Audio: ElevenLabs** via MCP (piano Starter, 40.000 crediti al mese). Verificare la licenza del piano prima di usare i suoni nel gioco.

## Configurazione e log

- Verifica visiva senza schermo (es. sessione bloccata): `-Dengine.debugScript=<file>` con comandi a
  tempo e `shot <nome>` → PNG in `logs/shots/` leggibili con Read.
- `resources/config/game.properties` + `map.properties`: chiave mancante → default + WARN, valore non valido →
  default + ERROR. Tutti i valori effettivi sono loggati all'avvio. Accesso solo via
  `Settings.get()/map()/camera()/water()/physics()/explosion()`.
- Log: `logs/engine.log` (precedente in `engine.prev.log`), formato
  `2026-12-14T10:15:02.113 [INFO ] [MATCH  ] t=12.350s messaggio` (`t=` tempo di gioco).
  Livello per categoria con `log.level.<CATEGORIA>=DEBUG`. Filtrare con
  `grep "\[PHYSICS\]" logs/engine.log` / `grep "ERROR\|WARN" logs/engine.log`.

## Regole di Sviluppo

- Linguaggio: **italiano** per commenti, log e documentazione
- Standard di codice: `docs/specs/CODING_STANDARDS.md`
- JVM: **Java 25** — usare features moderne (records, sealed, pattern matching)
- Librerie esterne (jar in `lib/`) ammesse solo per **leggere i dati** (deciso dall'utente, 2026-12-28): oggi Jackson 3.3.1, usato solo da
  `animation.AnimationReader`. Grafica, fisica e audio restano nativi. **Unica altra eccezione** (deciso dall'utente, 2026-12-18):
  sostituire JavaFX con **LibGDX** se in una scena tipica gli FPS scendono sotto 60 e non si recuperano con
  ottimizzazioni ragionevoli (senza troppi workaround). Prima misurare dove va il tempo; poi proporre la migrazione
  come milestone a sé, con spec dedicata e ok dell'utente. Logica, fisica, ECS e terreno restano Java puro per renderla possibile
- `Settings` unico punto d'accesso alla configurazione; valori di gioco nei file `.properties`
- Non rimuovere `math/physics/**` e `math/collision/**` (richiesta esplicita dell'utente)
- Asset di terze parti (es. sprite): verificarne la licenza; nomi, armi e grafica del gioco
  devono essere originali
