# Documentazione Utente

Game engine 2D in Java/JavaFX per un gioco di artiglieria a turni su terreno distruttibile
(genere "Worms-like"). Stato: milestone **M3** completata — su una mappa procedurale distruttibile, circondata da acqua che si increspa,
giocano due squadre da quattro personaggi animati che camminano, saltano, mirano e volano via con le esplosioni.
In corso **M4**: le armi (Spara-Ticket, Bug Critico, Aggiornamento Forzato e, per il capitano, Reboot del Capo) e il turno che passa da solo.

## Requisiti

- **Java 25** (JDK 25)
- **OpenJFX 25.0.2** — JavaFX SDK installato in `C:\Program Files\Java\OpenJFX\javafx-sdk-25.0.2\`
- IntelliJ IDEA (consigliato)

## Avvio

1. Aprire il progetto in IntelliJ
2. Verificare che il JDK sia impostato a Java 25
3. Verificare che la libreria `lib` punti a `javafx-sdk-25.0.2/lib`
4. Eseguire `Main.java` con working directory = cartella del progetto
   (VM options: `--module-path "C:\Program Files\Java\OpenJFX\javafx-sdk-25.0.2\lib" --add-modules javafx.controls --enable-native-access=javafx.graphics`)

## Finestra

- Il gioco disegna in una risoluzione **virtuale** fissa (default 1280 × 720).
- La finestra si può ridimensionare: l'immagine viene scalata mantenendo le proporzioni, con
  bande nere dove serve.
- **F11** alterna lo schermo intero.

## Tasti

| Tasto | Azione |
|-------|--------|
| A / D o ← / → | Il personaggio di turno cammina |
| W o ↑ | Salta in avanti, nel verso in cui guarda |
| S o ↓ (tenuto) | Sta abbassato: mirino più fermo, ma non cammina e non salta |
| Mouse | Mira (puntino bianco); da fermo il personaggio guarda verso il cursore |
| Spazio o click sinistro | Spara; con gli esplosivi si tiene premuto per caricare e si lancia rilasciando |
| Rotella | Arma successiva o precedente, fra tutte quelle disponibili |
| 1 / 2 / 3 | Categoria di armi: Arma, Esplosivo, Incursione (anche dal tastierino) |
| I J K L | Spostano la camera |
| Tasto centrale del mouse (trascina) | Sposta la camera |
| Ctrl + rotella | Zoom verso il punto sotto il cursore (fino alla mappa intera) |
| F3 | Overlay di debug: FPS, UPS, tempi CPU, seed, dimensioni mappa, zoom, cella sotto il cursore |
| F11 | Schermo intero on/off |

La camera segue il personaggio di turno solo mentre si muove. Un colpo lanciato lo segue in volo e resta dove esplode fino al cambio di turno;
spostarla a mano (I J K L o tasto centrale) smette di seguire quel colpo.

In basso al centro: arma in mano, colpi rimasti (`∞` = infiniti) e, per gli esplosivi, la barra di carica. Il turno passa da solo quando, dopo
lo sparo, tutto è fermo. Lo Spara-Ticket ha due colpi per turno. Il Reboot del Capo si trova tra gli esplosivi solo nel turno del capitano.
Per l'incursione la camera mostra tutta la mappa: un click sceglie il punto, e la camera ci si avvicina
poco alla volta mentre le bombe cadono.

Solo con `debug=true` in `game.properties`:

| Tasto | Azione |
|-------|--------|
| Click destro | Esplosione (cratere di raggio `debug.carveRadius`, spinta a raggera, fuoco, fumo e braci); i muri grigi sono indistruttibili |
| F1 / F2 | Trucchi: munizioni infinite / tempo del turno infinito; quelli accesi sono scritti in alto a destra |
| F4 | Tutte le armi, con colpi infiniti, alla squadra di turno |
| Tab | Passa al personaggio successivo, alternando le squadre (nella partita vera lo farà il turno) |
| F9 | Splash di prova nell'acqua sotto il cursore ("granata"); con **Shift** "personaggio" |
| F6 | Fa cadere dall'alto `debug.spawnCount` sfere (una ogni 5 è un manichino bianco); con **Shift** un ventaglio di detriti dal cursore |
| F7 / F8 | Vento verso sinistra / destra (passi di 0.1, da -1 a 1): cambia le onde |
| F5 | Genera una nuova mappa con un seed casuale (scritto nel log) |
| F10 | Rilegge le animazioni da `resources/animations/`; un file sbagliato dà un ERROR nel log e resta quella di prima |
| F12 | Screenshot in `logs/shots/` |

### Script di debug

Per riprodurre una sequenza di azioni senza tastiera:
`-Dengine.debugScript=<file>`. Una riga per comando, `<secondi> <comando> [argomenti]`
(`#` = commento). Comandi: `regen [seed]`, `carve x y [raggio]` (solo cratere), `explode x y [raggio]`, `blast dx dy [raggio]` (esplosione a dx, dy dal personaggio di turno), `zoom z`, `move x y`,
`snap`, `overlay`, `splash x [heavy]`, `spawn [n]`, `debris x y [n]`, `dummy x y`, `wind w`, `climate <id\|none> [intensità]` (clima, 1 = quantità normale),
`walk <-1\|1> <secondi>`, `jump`, `crouch <secondi>`, `aim x y`, `fire [secondi]` (sparo premuto e tenuto; 0 = un colpo), `category <1\|2\|3>` (categoria di armi, come i tasti), `cycle [1\|-1]` (arma successiva o precedente), `strike x` (incursione sul punto x), `cheat ammo\|time\|weapons` (come F1, F2, F4), `next` (personaggio di turno: con uno script in corso tasti di movimento e mouse non lo comandano), `animations` (come F10), `rise <id>\|auto` (tutti si rialzano con quell'animazione; `auto` = regola normale), `shot [nome]` (PNG in `logs/shots/`), `quit`.

```
0.3 regen 12345
1.0 carve 1920 560 60
1.5 shot cratere
2.0 quit
```

## Configurazione

File `resources/config/game.properties` (commentato). Principali chiavi:

| Chiave | Default | Significato |
|--------|---------|-------------|
| `render.virtualWidth` / `render.virtualHeight` | 1280 / 720 | risoluzione virtuale |
| `window.width` / `window.height` | 1280 / 720 | dimensione iniziale della finestra |
| `window.resizable` | true | finestra ridimensionabile |
| `window.fullscreen` | false | avvio a schermo intero |
| `loop.ups` | 120 | aggiornamenti logici al secondo |
| `debug.overlay` | false | overlay F3 visibile all'avvio |
| `log.level` | INFO | livello di log (`log.level.<CATEGORIA>` per categoria) |
| `log.file` | true | scrittura su `logs/engine.log` |

| `climate` (in `map.properties`) | vuoto | clima: vuoto = quello del materiale, `none` = nessuno, oppure `neve`, `sabbia`, `cenere`, `foglie`, `polvere`, `cristalli` |
| `climate.intensity` (in `map.properties`) | 1 | quanti elementi nell'aria (0-2) |
| `camera.smoothing` | 10 | rapidità della camera nel raggiungere posizione e zoom |
| `camera.zoomMax` / `camera.zoomStep` | 2.0 / 1.15 | zoom massimo, fattore per scatto di rotella |
| `camera.keyPanSpeed` | 900 | velocità della camera con I J K L (px schermo/s) |
| `debug.carveRadius` | 40 | raggio del cratere di debug |
| `debug.spawnCount` | 20 | sfere create da F6 |
| `explosion.push` | 2800 | spinta: px/s dati a un corpo di massa 1 a ridosso (personaggio = massa 4) |
| `explosion.blastFactor` / `explosion.lift` | 2.5 / 0.35 | raggio dell'urto in multipli del cratere; quanto solleva da terra |
| `explosion.maxSpeed` / `explosion.debrisCount` | 1500 / 14 | velocità massima di un corpo spinto; detriti per esplosione |
| `explosion.shake` / `explosion.hitStop` | 12 / 0.05 | tremolio della camera (px) e fermo immagine (s); 0 = spento |
| `explosion.smolderPoints` / `explosion.smolderTime` | 2 / 5 | punti di brace per cratere, al massimo, e durata (s) |
| `physics.gravity` | 900 | gravità dei corpi (px/s²) |
| `physics.rayCount` / `physics.maxSubsteps` | 9 / 256 | raggi (metà cerchio) per la normale di contatto, sotto-passi massimi per corpo |
| `physics.sleepSpeed` / `physics.sleepSteps` | 12 / 30 | sotto questa velocità (px/s), o fermo sul posto, per tanti step il corpo si addormenta |
| `physics.bounceMinSpeed` | 30 | sotto questa velocità d'urto (px/s) il corpo si appoggia senza rimbalzare |
| `physics.friction` | 0.6 | attrito sul terreno: più basso = si scivola più lontano; i pendii fino a circa 31° trattengono i corpi (1 = 45°, 0 = ghiaccio) |
| `physics.windAcceleration` | 60 | spinta del vento al massimo sui corpi leggeri (px/s²) |

Personaggi, sempre in `game.properties` (le caratteristiche delle schede correggono i valori base di `character.statStep` per punto):

| Chiave | Default | Significato |
|--------|---------|-------------|
| `character.walkSpeed` / `character.maxStep` | 70 / 10 | velocità di camminata (px/s); gradino più alto superabile (px), limita anche la pendenza |
| `character.jumpSpeedX` / `character.jumpSpeedY` | 140 / 330 | velocità del salto in avanti e verso l'alto (px/s) |
| `character.height` | 80 | altezza delle figure (px); il corpo fisico resta un cerchio di raggio 11 |
| `character.jumpWindup` | 0.12 | tempo in cui si accuccia prima di staccare (s); 0 = salta subito |
| `character.sway` / `character.crouchSway` / `character.swayPeriod` | 4 / 1 / 2.5 | oscillazione del mirino in piedi e da abbassato (gradi), durata di un'oscillazione (s) |
| `character.blownSpeed` | 150 | spinta oltre cui un'esplosione fa volare via il personaggio (px/s) |
| `character.blownBounce` | 0.35 | rimbalzo di chi è sbalzato (0-0.95) |
| `spawn.mode` / `spawn.distance` | RANDOM / 120 | squadre mescolate (`RANDOM`) o separate (`GROUPED`); distanza minima tra i personaggi (px) |
| `spawn.area` | 0.35 | fascia centrale della mappa in cui cadono i personaggi (1 = tutta); si allarga se non ci stanno |
| `weapons.default.arma` / `.esplosivo` / `.incursione` | spara_ticket / bug_critico / aggiornamento_forzato | arma di default di ogni categoria (cartella in `resources/weapons/`) |
| `turn.settleTimeout` | 8 | attesa massima (s) dopo lo sparo prima di passare comunque il turno |
| `cheat.infiniteAmmo` / `cheat.infiniteTime` | false / false | trucchi per i test: munizioni infinite, tempo del turno infinito |
| `turn.first` | sistemista_1 | scheda di chi gioca per primo; vuoto = il primo della squadra 1 |

Squadre in `team1.properties` e `team2.properties`, una scheda per personaggio in `characters/<id>.properties`:

| Chiave | Default | Significato |
|--------|---------|-------------|
| `name` | id del file | nome mostrato in gioco |
| `head` | vuoto | testa: foglio in `resources/characters/heads/`, senza estensione |
| `top` / `bottom` | vuoto | vestiti: `<foglio>.<variante>` in `tops/` (varianti 1-2) e `bottoms/` (varianti A-D) |
| `bottom.tone` | 0 | pantaloni rispetto al colore della squadra: da -1 (più scuri) a 1 (più chiari) |
| `skin` / `build` | `#FFFDB27F` / 1.0 | colore della pelle; corporatura (0.8-1.25) |
| `stat.health`, `stat.pace`, `stat.jump`, `stat.steady`, `stat.arm`, `stat.bulk` | 3 | caratteristiche da 1 a 5: vita, passo, salto, mano ferma, braccio, stazza |
| `rise`, `rise.mischia`, `rise.diretto`, `rise.esplosione` | vuoto | come si rialza dopo un volo, sempre o dopo un tipo di colpo: `rialzo_fatica`, `rialzo_scattante`, `rialzo_comico`; vuoto = regola generale |

Un foglio vuoto o mancante diventa il manichino. Pose e tempi delle animazioni: `docs/assets/GUIDA_ANIMAZIONI.md`.

File `resources/config/map.properties` (mappa e terreno, commentato):

| Chiave | Default | Significato |
|--------|---------|-------------|
| `map.widthScreens` / `map.heightScreens` | 3.0 / 1.5 | dimensioni in schermate virtuali (3840 × 1080) |
| `map.seed` | vuoto | seed della mappa; vuoto = casuale (sempre nel log per riprodurla) |
| `map.borderThickness` | 8 | spessore dei muri indistruttibili |
| `terrain.groundBase` / `terrain.groundAmplitude` | 0.60 / 0.25 | quota media e altezza delle colline |
| `terrain.surfaceScale`, `terrain.octaves`, `terrain.persistence` | 0.0025, 5, 0.5 | forma e dettaglio delle colline |
| `terrain.edgeFalloff` | 0.08 | quanto la costa scende verso i muri |
| `terrain.caveScale` / `terrain.caveThreshold` / `terrain.caveMinDepth` | 0.006 / 0.30 / 40 | cavità (soglia 1 = nessuna) |
| `terrain.minChunkPixels` | 150 | pezzi isolati più piccoli vengono rimossi |
| `terrain.material` | DIRT | tema della mappa: `DIRT`, `SAND`, `ROCK`, `MOSS`, `ICE`, `LAVA`, `SANDSTONE`, `CRYSTAL`, `CLAY` (atlas `resources/textures/terrains/terrain_atlas.png`) o `PLAIN` (solo colori) |
| `terrain.depthShade` | 0.45 | quanto il materiale si scurisce verso il fondo (0–1) |
| `terrain.edgeTone` | 0.1 | bordo esposto calcolato dalla texture: 0 = pixel più scuri, 0.5 = mediana, 1 = più chiari |
| `terrain.scorchWidth` | 12 | fascia annerita attorno ai crateri delle esplosioni (px; 0 = nessuna) |
| `terrain.colorGrass` | vuoto | colore fisso del bordo; vuoto = calcolato |
| `map.background` | vuoto | immagine in `resources/backgrounds/`; vuoto = quella del materiale, `none` = solo `map.colorSky` |
| `light.ambient` | 1.0 | luce ambiente: 1 = giorno pieno, 0 = buio totale; sotto 1 esplosioni, braci e lava rischiarano la scena |
| `terrain.grassThickness` e colori `terrain.color*`, `map.colorSky` | 4, … | aspetto; colori `#AARRGGBB` o `#RRGGBB` (la terra è sempre opaca: usare colori opachi anche per erba e roccia) |

Acqua e particelle, sempre in `map.properties`:

| Chiave | Default | Significato |
|--------|---------|-------------|
| `water.level` | 140 | altezza dell'acqua dal fondo della mappa |
| `water.stiffness` | 14 | rigidità delle onde |
| `water.damping` / `water.waveSpeed` | vuoto | smorzamento e velocità delle onde (lava 8 / 90, acqua e acido 1.6 / 220) |
| `water.ambientSpeed` | vuoto | velocità delle onde di sottofondo (lava 0.3, acqua e acido 1) |
| `water.bubbleFlames` | vuoto | fiammella quando una bolla scoppia (vero solo per la lava) |
| `water.columnSpacing` | 4 | finezza della superficie (px tra le molle) |
| `water.ambientAmplitude` / `water.windAmplitudeFactor` | 4 / 1.5 | onde di sottofondo e quanto crescono col vento |
| `water.maxDisplacement` / `water.splashImpulse` | 90 / 0.35 | escursione massima, forza degli splash |
| `water.type` | WATER | `WATER`, `LAVA` o `ACID`: fornisce colori e bolle per le chiavi qui sotto lasciate vuote |
| `water.ambientBubblesPerSecond` | vuoto | bolle spontanee su tutta la mappa (acqua 1.5, lava 14, acido 22) |
| `water.bubbleMinRadius` / `bubbleMaxRadius` / `bubbleSpeed` | vuoto | raggio (px) e velocità di salita delle bolle |
| `water.bubblesOnTop` | vuoto | bolle in primo piano, anche davanti alla roccia (vero per lava e acido); altrimenti solo dal fondale libero |
| `water.lightReach` | vuoto | portata della luce del liquido sopra la superficie (px; 0 = non fa luce); lava 160, acqua e acido 0. Si vede solo con `light.ambient` sotto 1 |
| `water.colorTop` / `colorBottom` / `colorBack` | vuoto | superficie, fondo e strato posteriore (`#AARRGGBB`) |
| `water.colorCrest` / `colorHighlight` / `colorDrop` | vuoto | cresta e anelli, riflesso, gocce |
| `water.colorBubble` / `colorBubbleFill` | vuoto | contorno e interno delle bolle |
| `water.sinkTime` | 3 | secondi sott'acqua prima che un corpo sparisca |
| `water.drag` / `water.buoyancy` | 4 / 0.7 | attrito e galleggiamento dei corpi (1 = sospeso) |
| `water.sinkBubblesPerSecond` | 6 | bolle emesse da un corpo che affonda |
| `particles.gravity` / `particles.max` | 900 / 2000 | gravità delle gocce, numero massimo di particelle |

Valori mancanti o non validi vengono sostituiti dai default e segnalati nel log.
Per usare un'altra cartella di configurazione: `-Dengine.configDir=<cartella>`.

## Log

`logs/engine.log` (il precedente avvio è in `logs/engine.prev.log`). Ogni riga riporta ora,
livello, categoria e tempo di gioco, ad esempio:

```
2026-12-14T10:15:02.113 [INFO ] [RENDER ] t=5.300s Fullscreen attivato
```
