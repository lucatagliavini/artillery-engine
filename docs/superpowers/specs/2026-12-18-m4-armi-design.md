# M4 — Armi: categorie, inventario di squadra, armi da file

Data: 2026-12-18 · Stato: approvato · Sostituisce la parte "armi" della M4 nel design
`2026-12-14-artillery-engine-design.md` (sez. armi e milestone M4); danni e punti vita sono un task a parte.

## 1. Scopo e perché

Il gioco deve poter crescere fino a **molte armi** (bonus, incursioni speciali, armi del capitano) senza che ognuna
richieda codice. In questa milestone si costruisce l'impianto: categorie, inventario di squadra, armi descritte da
file, ritaglio degli sprite, e le **3 armi di default** che funzionano davvero in partita. Il tono è ironico: categorie
con nomi seri, armi con nomi ridicoli.

## 2. Obiettivi

1. **Tre categorie**: `Arma`, `Esplosivo`, `Incursione`. Ogni squadra parte con l'arma di default di ognuna.
2. **Scelta dell'arma** (cambiata dall'utente il 2026-12-28): tasti **1 / 2 / 3** = categoria; **rotella** = arma
   successiva/precedente fra tutte quelle disponibili, anche di altre categorie. Solo prima di sparare (come nel design generale).
3. **Inventario e munizioni di squadra**: condivisi da tutti i membri; munizioni `∞` o un numero. Struttura pronta per
   i bonus raccolti (che arrivano più avanti): aggiungere un'arma o munizioni all'inventario è un'operazione esistente
   e testata, anche se in partita ancora nessuno la chiama.
4. **Capitano**: `captain=<scheda>` nel file della squadra. Ha **un'arma personale in più**, usabile **solo nel suo
   turno**, con munizioni infinite; compare nella sua categoria solo quando gioca lui; se il capitano muore la squadra
   la perde (oggi la morte non esiste: il comportamento arriva col task danni, ma la regola "solo nel suo turno" basta).
5. **Armi descritte da file**: una cartella per arma con immagini e `arma.properties`. Il comportamento si sceglie tra
   pochi tipi scritti in Java: `diretto`, `lanciato`, `dal_cielo`. Arma nuova con tipo esistente = solo file.
6. **Le 3 armi di default funzionano** (comportamento dal design generale, sez. armi):
   - *Arma* → fucile, `diretto`: hitscan lungo il mirino con oscillazione, fino a terreno o personaggio; buco piccolo
     nel terreno, spinta piccola al personaggio colpito; 2 colpi per turno (finestra di 5 s per il secondo).
   - *Esplosivo* → granata, `lanciato`: carica tenendo premuto spazio o click sinistro, rilascio = lancio (a carica
     piena parte da sola); velocità ∝ carica, vento; esplode al primo impatto → `ExplosionSystem` (cratere, spinta,
     detriti, effetti già esistenti).
   - *Incursione* → aereo, `dal_cielo`: selezionandola la camera si allontana fino a mostrare la mappa; click sinistro
     sul punto; un aereo attraversa e sgancia 5 bombe in fila centrate sul punto. Munizioni: 1 per partita.
   I nomi ridicoli definitivi vanno nei `.properties` (vedi sez. 9).
7. **Teste che seguono l'Esplosivo**: mentre un proiettile di categoria Esplosivo è in volo, **tutti** i personaggi
   girano la testa verso di lui; chi è entro **2 × raggio dell'esplosione** dal proiettile fa la faccia `SHOCKED`.
   La testa ruota da sola (oltre la spalla se il colpo arriva da dietro); il corpo non si gira.
8. **Arma in mano**: l'arma selezionata è disegnata nella mano del braccio che mira, orientata col mirino; fiammata
   dello sparo alla bocca per le armi che la hanno.
9. **HUD minimo**: in basso al centro nome dell'arma, categoria e colpi rimasti (`∞` se illimitati); barra di carica
   per i `lanciato`. (Testa del giocatore attivo e tempo rimasto: M5, quando arriva il timer.)
10. **Trucchi di test**: munizioni infinite e tempo infinito, da tasto debug e da `game.properties` (il tempo infinito
    ha effetto da M5 in poi; la chiave esiste già ora).
11. **Ritaglio sprite comune**: una classe che serve personaggi, armi ed esplosioni (sez. 6).

## 3. Non obiettivi (rimandati)

- Danni, punti vita, morte per HP o acqua → task separato subito dopo.
- Armi bonus (lanciafiamme, medkit…) e raccolta dei bonus in mappa → discussione a parte.
- Incursioni speciali (drone, napalm, laser dal satellite, stormo di uccelli) → dopo; il tipo `dal_cielo` deve però
  lasciare spazio a varianti (aereo diverso, bombe diverse) senza riscrittura.
- Timer di turno, macchina a stati della partita, testa del giocatore attivo nell'HUD → M5.
- Armi componibili da file (rimbalzo, timer, frammenti combinabili) → si aggiungeranno come opzioni dei tipi.

## 4. Anti-obiettivi

- Un'arma nuova con un comportamento esistente **non** deve richiedere codice o ricompilazione.
- Nessun valore di gioco nel codice: tutto nei `.properties` (regola del progetto).
- Non rompere i personaggi: il nuovo ritaglio deve dare pezzi **identici** a quelli di oggi per le marionette.
- Nessuna grafica copiata da giochi esistenti; nomi e disegni originali.

## 5. Approcci considerati

| | Approccio | Pro | Contro |
|---|---|---|---|
| **A (scelto dall'utente)** | Armi descritte da file + pochi tipi di comportamento in Java | arma nuova = solo file; valori nei `.properties` | un comportamento davvero nuovo richiede una classe |
| B | Una classe Java per arma | massima libertà per arma | codice e ricompilazione per ogni arma; numeri sparsi |
| C | Armi componibili da file | flessibilità totale | troppo da costruire con 3 armi; si raggiunge da A |

## 6. Grafica e ritaglio

### 6.1 Cartelle

```
resources/weapons/
├── <id>/                    # una per arma, es. fucile_default (id = nome cartella)
│   ├── arma.properties
│   ├── arma.png             # arma impugnata, su fondo magenta #FF00FF
│   ├── proiettile.png       # facoltativo (lanciato, dal_cielo: la bomba)
│   └── sparo.png            # facoltativo: fotogrammi della fiammata in fila orizzontale
├── esplosioni/<id>/         # condivise: esplosione.png (fotogrammi in fila) + esplosione.properties
└── velivoli/<id>/           # per dal_cielo: velivolo.png (+ .properties); separato per riusarlo
```

### 6.2 `arma.properties` (esempio granata)

```
name=<nome ridicolo>
category=ESPLOSIVO            # ARMA | ESPLOSIVO | INCURSIONE
behavior=lanciato             # diretto | lanciato | dal_cielo
ammo=-1                       # -1 = infinite
size=22                       # lunghezza disegnata dell'arma (px nel mondo)
grip=34,40                    # punto d'impugnatura in pixel di arma.png
muzzle=96,30                  # bocca: da qui partono fiammata e colpo
explosion=standard            # id in esplosioni/
radius=40                     # raggio del cratere (px)
push=...                      # spinta dell'esplosione
# chiavi specifiche del tipo, es. lanciato: speed.max, wind=true
```

Il caricatore valida come `ConfigLoader` (chiave mancante → default + WARN, non valida → default + ERROR) e logga
le armi trovate. Un'arma con errori gravi (cartella senza `arma.png`, tipo sconosciuto) viene saltata con ERROR,
il gioco parte comunque.

### 6.3 Classe di ritaglio comune

`PartSheet` oggi ritaglia i pezzi dei personaggi da fondo magenta in griglia fissa. Si estrae una classe comune
(nome di lavoro `SpriteCutter`, package `graphics/sprite/`) che:

- toglie il magenta (con lo stesso trattamento dei bordi di oggi) e rifila lo spazio vuoto;
- **trova da sola i pezzi** di un foglio (componenti connesse non magenta), ordinati da sinistra a destra e
  dall'alto in basso → usata per i fotogrammi delle animazioni (sparo, esplosione);
- ritaglia in griglia fissa (il caso dei personaggi, invariato);
- produce le stesse misure multiple dei personaggi (`LEVELS` × `OVERSAMPLE`), per arma e proiettile;
- mantiene i punti di riferimento (impugnatura, bocca) dopo rifilatura e scala.

`PartSheet` resta per i personaggi (colore della squadra, pelle, contorni) e usa la classe comune per il ritaglio.
Test: i pezzi delle marionette ritagliati prima e dopo sono identici pixel per pixel.

### 6.4 Prompt

Nuovo `docs/assets/PROMPT_ARMI.md` (come `PROMPT_PERSONAGGI.md`): stile, fondo magenta, orientamento (canna verso
destra, impugnatura in basso a sinistra), fotogrammi in fila, tabella dei fogli generati.

## 7. Codice (indicativo, i nomi finali li sceglie il piano)

- `core/config/WeaponSettings` (record) + caricamento di tutte le cartelle → accesso via `Settings.weapons()`.
- `game/weapon/`: `WeaponCategory` (enum), `WeaponBehavior` (sealed interface) con `DirectBehavior`,
  `ThrownBehavior`, `AirStrikeBehavior`; `TeamArsenal` (inventario di squadra: armi per categoria, munizioni,
  aggiunta/consumo, arma personale del capitano); `WeaponSystem` (selezione, carica, sparo) nello stage UPDATE.
- `ecs/components/ProjectileComponent` (arma d'origine, proprietario, esplode all'impatto) — già previsto dal design.
- `TeamSettings` + campo `captain`; validazione: il capitano deve essere un membro (altrimenti WARN, nessun capitano).
- Puppet: angolo della testa indipendente (limite circa ±70° rispetto al corpo); `PuppetPose` riceve un "punto da
  guardare" facoltativo e la faccia forzata.
- HUD minimo: disegnato in coordinate virtuali sopra il mondo.
- Trucchi: tasti debug liberi **F1** (munizioni infinite) e **F2** (tempo infinito); chiavi `cheat.infiniteAmmo`,
  `cheat.infiniteTime` (default false), loggati quando cambiano.
- Il click destro resta l'esplosione di debug esistente; CTRL+rotella resta lo zoom debug, la rotella da sola
  passa alle armi.

## 8. Accettazione

- **Test headless**: inventario (consumo, ∞, aggiunta, armi per categoria, ciclo rotella e categoria), arma del
  capitano visibile solo nel suo turno, caricamento armi da cartelle (anche con errori), ritaglio identico per le
  marionette, fotogrammi trovati in ordine, hitscan che si ferma sul primo ostacolo, granata che esplode al primo
  impatto, 5 bombe centrate sul punto.
- **Visivo** (script di debug + screenshot): le 3 armi funzionano, arma in mano orientata col mirino, fiammata,
  crateri e personaggi sbalzati, teste che seguono la granata e facce spaventate vicino, HUD con nome e colpi.
- Nessun WARN/ERROR nel log in una partita normale; FPS ≥ 60 con F3 in una scena tipica con un'esplosione.

## 9. Lasciato al builder / da decidere dopo

- **Nomi ridicoli** delle 3 armi di default e dell'arma del capitano, e **quale** sia l'arma del capitano: proposte
  da fare all'utente nel piano; finché non decisi, nomi provvisori nei `.properties`.
- Grafica: generata con Codex come per i personaggi; nel frattempo segnaposto disegnati a codice ammessi.
- Valori di danno: assenti (task danni); raggio e spinta presi dal design generale.

## 10. Scelte di Claude (dalla revisione del documento)

- **Armi di default**: in `game.properties`, `weapons.default.arma=<id>`, `weapons.default.esplosivo=<id>`,
  `weapons.default.incursione=<id>`. Le altre cartelle di `resources/weapons/` sono armi **caricate ma non
  nell'inventario** (bonus futuri). Tasto debug **F4** = "dai tutte le armi" alla squadra di turno, per provarle
  con la rotella.
- **Arma del capitano**: in `captain.weapon=<id>` nel file della squadra; usa uno dei 3 tipi esistenti (nessun
  tipo nuovo in M4); munizioni **infinite** (deciso dall'utente: bonus fisso finché il capitano è in campo).
- **Tasto centrale**: solo trascinamento = spostamento della camera di debug (il click non cambia piu' categoria).
- **Testa verso il colpo**: ruota fino a ±70° rispetto al corpo; se il proiettile è dietro, la testa si
  **specchia** (guarda all'indietro oltre la spalla) e ruota dal lato opposto. Il test "pezzi identici" riguarda
  il ritaglio, non la posa, quindi non è toccato.
- **Chi fa girare le teste**: una chiave dell'arma, `watched=true|false`. Vale `true` per la granata **e** per le
  bombe dell'incursione (anche loro "massacro in arrivo"), `false` per il fucile. Il proiettile la porta in
  `ProjectileComponent`.

## 11. Dopo lo sparo (deciso dall'utente)

Il **turno passa da solo** quando tutto si è fermato: proiettili esplosi o usciti, detriti e personaggi sbalzati
fermi (riusa il controllo "tutti i corpi fermi" che `MatchState` fa già dopo lo spawn), poi tocca al prossimo con
la rotazione di `Squads`. Timeout di sicurezza: `turn.settleTimeout` (default 8 s, config) → passa comunque con un
WARN. Dallo sparo al cambio il personaggio non può più muoversi né sparare (eccezione: il secondo colpo del fucile
nella sua finestra). Al cambio di turno si azzerano: "già sparato", colpi del fucile, arma mostrata (resta l'ultima
scelta da quella squadra). TAB resta come scorciatoia di debug. La M5 estenderà questo flusso nella macchina a stati.
