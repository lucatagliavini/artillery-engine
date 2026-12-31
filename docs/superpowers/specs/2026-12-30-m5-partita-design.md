# M5 — Partita, danni e HUD: design

Stato: **approvato** (2026-12-30). Data: 2026-12-30. Branch `m5-partita`. Completa le sez. 5.6–5.9 del design generale
(`2026-12-14-artillery-engine-design.md`); dove dice altro, vale questo documento.
Le scelte segnate **(mia)** sono proposte di Claude, non richieste dell'utente.

## 1. Perché
Oggi una partita non finisce: non ci sono danni, vita, tempo né vincitore. M5 la rende giocabile in due sullo stesso PC, dalla caduta delle
squadre alla vittoria, e poi di nuovo.

## 2. Obiettivi e limiti
**Obiettivi**
- Danni che dipendono dall'arma, dalla distanza e, per chi è centrato, dalla zona colpita.
- **Tutti i numeri del bilanciamento in file esterni**, da ritoccare senza ricompilare e senza riavviare (chiesto dall'utente).
- Fasi della partita, turno a tempo, vento nuovo a ogni turno, vittoria, partita nuova.
- Una base comune per la UI, usata dall'HUD e poi dai menu.

**Fuori da questo lavoro:** menu principale, pausa, pulsanti; AI; suoni; armi nuove (cecchino e pistola compresi: qui si preparano solo i loro
moltiplicatori); danni da caduta o urto (esclusi dall'utente, 2026-12-15). Restano in M6: particelle del vento, `hud.chargeBar=OVERHEAD`, rifinitura.

**Da evitare**
- Turni che non finiscono mai, o che passano due volte.
- Numeri di gioco nel codice.
- Un personaggio che sparisce o muore senza che si capisca perché.

**Vincoli:** 60 FPS a PC libero; logica in Java puro, provabile senza finestra; traiettorie, spinte e voli restano quelli approvati.

## 3. Approcci
- **A. `MatchFlow` sopra `TurnFlow`** (scelto dall'utente): una classe decide fase, tempo e vincitore; il turno già collaudato resta.
- **B. Una classe per fase**, senza `TurnFlow`: comoda con molte fasi, ma riscrive codice che funziona.
- **C. Tutto in `MatchState`**: scartata, si proverebbe solo aprendo il gioco.

## 4. Tappe
Ognuna ha il suo piano, si prova a mano e poi si passa alla successiva.
1. **Danni, vita, morte.** Per provarla bastano i numeri sopra i colpiti e la vita nell'overlay F3.
2. **Base UI e HUD.** Colonne delle squadre, pannello del tempo (ancora fermo), pannello dell'arma rifatto con lo stile comune.
3. **Fasi della partita.** Tempo, vento, presentazione, camera, vittoria.

## 5. Danni

### 5.1 I file
`resources/config/damage.properties` (nuovo) vale per tutte le armi:

```properties
# Moltiplicatori per zona: contano solo per chi e' centrato in pieno
zone.head=1.5
zone.body=1.0
zone.legs=0.75
# Confini delle zone, in frazione dell'altezza della figura
zone.head.size=0.25
zone.legs.size=0.44
```

`arma.properties` di ogni arma: `damage` è il danno base, le altre chiavi sono facoltative e **sostituiscono** il valore generale.

```properties
damage=25
# damage.head=2.5      solo quest'arma: testa x2.5
# damage.body=1.0
# damage.legs=0.5
# damage.radius=60     raggio del danno; senza, vale radius
```

Esempio: un cecchino avrà `damage.head=3`, una pistola `damage.head=1.2`. Chi non scrive niente usa i valori generali.

| Arma | `damage` | Fonte |
|---|---|---|
| Spara-Ticket | 25, 2 colpi per turno | design generale |
| Bug Critico | 45 | design generale |
| Aggiornamento Forzato | 30 per bomba | design generale |
| Reboot del Capo | 60 | approvato 2026-12-30 |

- La vita resta dov'è: `character.health=100` in `game.properties`, più la caratteristica `stat.health` delle schede (15% per punto).
- **F10 rilegge anche i danni (mia)**, come già fa con le animazioni: si ritocca il file e si riprova nella stessa partita. Vale dal colpo dopo. Cambia
  solo i danni: raggio, spinta e munizioni si leggono all'avvio. F10 con un file sbagliato tiene i valori di prima e scrive un ERROR.
- Chiave mancante → valore di default con WARN; valore non valido → default con ERROR, come il resto della configurazione. Per le chiavi facoltative
  delle armi la mancanza è normale e non avvisa.

### 5.2 Le regole
- **Centrato in pieno** (fucile, oppure granata o bomba che tocca la figura): `damage × zona`.
- **Vicino a un'esplosione:** `damage × (1 − distanza / raggio)`, senza zona. La distanza va dal centro al punto più vicino di **tutta la figura**, non dal
  cerchio ai piedi usato per la spinta: altrimenti una granata in testa non farebbe danni.
- La stessa esplosione colpisce una volta sola: chi è centrato prende il danno pieno, non anche quello di vicinanza.
- **Zona:** altezza del punto toccato rispetto alla figura in quel momento. Chi è abbassato ha le zone abbassate con lui. Chi è sbalzato vale `body`.
- Il fuoco amico conta, e anche i danni a se stessi. Il danno si arrotonda all'intero, almeno 1 se maggiore di zero **(mia)**.
- L'esplosione di prova (tasto destro, `blast`, `explode`) fa il danno del Bug Critico, in proporzione al raggio **(mia)**.

### 5.3 Vita e morte
- `HealthComponent`: vita massima e attuale. La vita scende subito, la morte arriva **quando tutto è fermo**.
- Chi è a 0 non si rialza e non agisce. A fine turno al suo posto resta una **lapide** col colore della squadra, disegnata a codice. Cade se il terreno
  sotto sparisce, ma non ferma i colpi e le esplosioni non la spingono **(mia)**.
- **In acqua si muore appena si va sotto il livello**, qualunque sia la vita: il corpo affonda come oggi, senza lapide. Bagnarsi con un'onda non conta.
- Fuori dalla mappa: morto, come oggi.
- Se muore il personaggio di turno, il turno finisce subito. Morto il capitano, la squadra perde la sua arma.
- **Danni per squadra** (per lo spareggio): solo quelli all'altra squadra, solo la vita tolta davvero; l'acqua non conta.

### 5.4 Cosa si vede
Il danno sale dal colpito e svanisce in circa 1 s. Per la testa è più grande e di un altro colore. Più danni ravvicinati allo stesso personaggio
restano leggibili, uno sopra l'altro.

### 5.5 Struttura
| Dove | Cosa fa |
|---|---|
| `core.config.DamageRules` | valori generali e di ogni arma, già uniti; `Settings.damage()`, `Settings.reloadDamage()` |
| `ecs.components.HealthComponent` | vita massima e attuale |
| `game.weapon.FigureHit` | in più: zona del punto toccato, distanza di un punto dalla figura |
| `game.damage.DamageSystem` | applica i danni, dopo le esplosioni e prima che i corpi si muovano; emette `Hurt` (chi, quanto, zona, squadra che ha sparato) |
| `ExplosionSystem` | l'esplosione porta con sé arma, squadra e chi è centrato (con la zona); non sa nulla di vita |
| `graphics.hud.DamageNumbers` | numeri che salgono |

## 6. Base UI e HUD
```
[testa]██████ Luigy      ┌───────┐      Marko ██████[testa]
[testa]███░░░ Marax      │ 00:27 │       Mary █░░░░░[testa]
[testa]██████ Raf        └───────┘       Alby ██████[testa]
[  X  ]       Stefy                     Peppe ██████[testa]
                  [Bug Critico · ∞ ▓▓▓▓░░]
```
- **`graphics.ui`**: `UiStyle` (font, colori, margini) e `UiDraw` (pannello, barra, testo, numeri LCD). Nessun pulsante finché non serve un menu.
- **Font**: Lilita One per i testi, Baloo 2 per `∞`, DSEG7 Classic per il tempo, coi segmenti spenti in trasparenza su fondo verde LCD. Se un font
  manca si usa quello di sistema, con un ERROR nel log.
- **Colonne**: squadra 1 a sinistra, squadra 2 a destra, specchiate. Testa vera del personaggio, barra della vita, nome. Le barre sono lunghe uguali,
  piene in percentuale con la vita scritta sopra (cambiato il 2026-12-31), e scendono in modo graduale. Chi è di turno ha il bordo acceso, i morti sono sbiaditi. Il bordo del pannello ha il colore della squadra.
- **Tempo**: in alto al centro. Negli ultimi 5 s diventa rosso **(mia)**. Dopo il primo colpo di fucile un secondo timer, sotto,
  mostra i secondi per il secondo (cambiato il 2026-12-31).
- L'avviso dei trucchi, oggi in alto a destra, si sposta sotto il pannello del tempo **(mia)**.
- Vento: nessun indicatore, come deciso nel design generale. Finché mancano le particelle di M6 lo mostrano solo clima, fumo e acqua: **con un clima
  spento si vede poco**, da giudicare in prova.

## 7. Fasi della partita
```
CADUTA → PRESENTAZIONE → TURNO → ASSESTAMENTO → FINE_TURNO → TURNO ...
                                                      └────→ FINE_PARTITA → mappa nuova → CADUTA
```
| Fase | Cosa succede | Finisce |
|---|---|---|
| CADUTA | le squadre cadono dall'alto | tutto fermo, o `turn.settleTimeout` |
| PRESENTAZIONE | zoom sulla squadra che comincia, poi si scorre la mappa | da sola, o con Spazio, Invio o click |
| TURNO | si muove, mira, spara | sparo (dopo il secondo per il fucile), tempo scaduto, morte di chi gioca |
| ASSESTAMENTO | la camera resta sull'azione | tutto fermo e nessuno si rialza, o tempo massimo di oggi |
| FINE_TURNO | lapidi, controllo della vittoria, vento nuovo, prossimo personaggio | subito; se è morto qualcuno, 1.5 s per vederlo **(mia)** |
| FINE_PARTITA | vincitore e danni per squadra | Invio: mappa nuova |

- **Tempo:** `turn.time=30` in `game.properties`. Parte a inizio turno e si ferma al primo sparo. Allo scadere la carica in corso si annulla e si passa
  dall'assestamento, quindi chi è in salto atterra. Col trucco F2 non scorre. Durante il fermo immagine delle esplosioni non scorre.
- **Vento:** casuale tra ±`wind.max` (1.0), a passi di 0.1, dal primo turno. Usa un generatore legato al seed, quindi una partita si può ripetere. F7/F8 restano.
- **Rotazione:** quella di oggi, saltando chi ha 0 di vita anche se sta ancora affondando.
- **Vittoria:** perde la squadra senza vivi. Se finiscono insieme vince chi ha fatto più danni all'altra; a parità, pareggio. Una squadra può
  finire anche in CADUTA (tutti in acqua): si passa comunque da FINE_TURNO.
- **La presentazione si può spegnere** con `match.intro=false`; con uno script di debug è spenta, così gli script esistenti restano validi **(mia)**.
- Ogni cambio di fase va nel log, con vento, danni e morti del turno.

### 7.1 Camera
- Nel turno è libera come oggi. Durante PRESENTAZIONE è bloccata.
- In ASSESTAMENTO si allarga quanto basta per tenere in vista il punto colpito e chi vola via, poi torna allo zoom di prima. L'incursione ha già la sua
  camera, che resta. Se il giocatore la sposta, la camera resta a lui fino al turno dopo.

### 7.2 Struttura
| Dove | Cosa fa |
|---|---|
| `game.match.MatchFlow` | fase, tempo, vincitore; usa `TurnFlow` e non conosce la grafica |
| `game.team.TurnFlow` | in più: fine del turno senza sparo |
| `game.team.Squads` | vivo = ha vita, non solo "esiste" |
| `graphics.renderer2d.IntroCamera`, `SettleCamera` | presentazione; chi vola via resta in vista |
| `graphics.hud.MatchHud`, `EndScreen` | colonne e tempo; vincitore |

## 8. Verifica
**Test senza finestra**
- Danni: centro, bordo e fuori raggio; ogni zona, in piedi e abbassato; granata in testa; valore dell'arma che sostituisce quello generale; F10 con file
  sbagliato; chi è centrato non prende due danni.
- Morte: a 0 in volo, mentre ci si rialza, nel proprio turno, in acqua con vita piena, durante la caduta iniziale.
- Partita: tempo che scade da fermo, in salto e mentre si carica; vittoria, eliminazione insieme, pareggio; ogni turno passa una volta sola; partita
  simulata fino alla vittoria.

**Nel gioco:** script con screenshot per ogni tappa, FPS a PC libero, poi prova a mano dell'utente.

**M5 è finita quando** si gioca in due una partita intera fino alla vittoria e ne comincia un'altra, cambiando i danni nei file senza ricompilare.
