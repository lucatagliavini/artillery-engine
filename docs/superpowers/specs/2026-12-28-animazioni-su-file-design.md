# Animazioni su file, tre modi di rialzarsi, fucile e camera — design

Stato: **da approvare**. Data: 2026-12-28. Parte dai requisiti in `2026-12-28-animazioni-su-file-requisiti.md`. Viene prima di M5.
Le scelte segnate **(mia)** sono proposte di Claude, non richieste dell'utente.

## 1. Perché
- Le animazioni sono formule in `PuppetPose`: per cambiarne una bisogna toccare il codice. Devono stare in file caricati all'avvio.
- Il rialzarsi sembra finto: il corpo si chiude a palla e gira rigido da 90° a 0° (`Tumble.rise`), senza che mani o piedi facciano presa.
  La camminata convince perché i piedi seguono il terreno: il rialzarsi deve funzionare allo stesso modo.
- Chi è colpito dal fucile vola via senza alcun effetto, che invece c'è sul terreno.
- Nell'incursione la camera scatta sull'impatto invece di accompagnare le bombe.

## 2. Obiettivi e limiti

**Obiettivi**
- Modificare un'animazione, o crearne una che si adatta al terreno, scrivendo solo un file.
- Tre modi di rialzarsi: **A fatica**, **Scattante**, **Comica**. Li decide il tipo di colpo; la scheda del personaggio può cambiarli.
- Effetto visibile sul personaggio colpito dal fucile, senza sangue.
- Camera dell'incursione progressiva.

**Fuori da questo lavoro**
- Armi da mischia: è pronta solo la regola.
- Un campo "età" nelle schede: si assegna direttamente lo stile.
- Animazioni nuove oltre alle tre, editor visuale, audio, zoom automatico sui corpi sbalzati (M5).
- Uno stile di rialzo scelto dalla singola arma: conta il tipo di colpo.

**Da evitare**
- Mani e piedi che scivolano o affondano mentre fanno presa: è il difetto da correggere.
- Animazioni attuali (fermo, cammino, salto, volo) diverse da oggi dopo il passaggio ai file.
- Un file sbagliato che impedisce l'avvio.

**Vincoli:** traiettorie, urti e mira non cambiano. Nessun file letto durante la partita, salvo la ricarica in debug. Almeno 60 FPS.

## 3. Approcci
- **1. Pose chiave con appoggi** (scelto dall'utente): ogni posa dice cosa tocca terra e il codice piega gli arti. Più lavoro iniziale; le
  animazioni future si scrivono solo nei file.
- **2. Pose chiave con appoggio unico per animazione**: meno lavoro, ma le mani scivolano e ogni appoggio nuovo richiede codice.
- **3. Formule nei file**: massima libertà, ma difficili da scrivere e correggere a mano.

## 4. Fasi
Un branch nuovo. Ogni fase è completa e provabile da sola; tutti i test verdi alla fine di ognuna.
1. **Fucile e camera** (sezioni 5 e 6): non dipendono dai file.
2. **Sistema su file** (7–10) con le animazioni di oggi, identiche. Il rialzarsi resta quello attuale, nel codice.
3. **Appoggi e tre modi di rialzarsi** (11–13); il vecchio rialzarsi sparisce.

## 5. Effetto del fucile sul personaggio
Oggi `DirectBehavior.fire` su un personaggio chiama solo `PhysicsEvents.push`; sul terreno l'effetto viene da `ExplosionSystem.hole`.

- Nuovo evento `PhysicsEvents.Struck(entity, x, y, dirX, dirY)`: punto colpito e direzione del colpo. Lo emette `DirectBehavior`, qualunque sia
  la spinta, anche se il personaggio non vola via. `MatchState` lo legge dopo `World.update`.
- Nuova classe `effects/HitEffects`, coi tipi di particelle esistenti: un `FLASH` breve, un `GLOW` debole, circa 10 `SPARK` a ventaglio verso chi
  ha sparato, 4–5 sbuffi `HAZE` nel verso del colpo. Durata circa 0,5 s, larghezza circa mezza figura. Sott'acqua solo bolle.
- Niente sangue, cratere, bruciatura, braci, scossa della camera o fermo immagine.

**Fatto quando:** ogni colpo a segno mostra l'effetto nel punto giusto, da entrambi i lati; sul terreno nulla cambia.

## 6. Camera dell'incursione
Oggi, alla prima bomba, `StrikeCamera` ripristina lo zoom e `afterStrikeChoice` sposta la camera sull'impatto: con `camera.smoothing=10` è quasi
tutto fatto in 0,3 s. Le bombe impiegano oltre un secondo a cadere.

`StrikeCamera` passa a tre fasi:
1. **Scelta e arrivo dell'aereo:** mappa intera, come oggi.
2. **Caduta:** dalla prima bomba sganciata. Bersaglio = punto scelto, sul terreno, calcolato una volta all'inizio della fase.
   - `u` = frazione di caduta della bomba più bassa, da 0 (sgancio) a 1 (quota del bersaglio). Non torna mai indietro.
   - Zoom: da quello della mappa intera a quello precedente alla scelta, in progressione geometrica secondo `smoothstep(u)`.
   - Centro: dal centro della mappa al bersaglio, con lo stesso avanzamento.
   - Lo zoom non supera quello che tiene in vista tutte le bombe vive e il bersaglio, con un margine di 60 px virtuali **(mia)**.
3. **Impatto:** senza più bombe in volo, `u` va a 1 in 0,3 s e la camera resta lì fino al cambio di turno, come oggi.

- `CameraController` non cambia: riceve obiettivi graduali.
- Spostare o zoomare a mano durante la caduta lascia la camera al giocatore per quell'incursione, come fa già `ShotCamera`.
- Se si cambia arma senza sparare, si torna al personaggio con lo zoom di prima, come oggi.
- Il fermo immagine delle esplosioni non blocca la camera, come oggi.

**Fatto quando:** in un test con le 5 bombe dell'arma attuale lo zoom non cala mai durante la caduta, nessuno step della camera (non dell'obiettivo) cambia lo zoom più del 5%,
le bombe restano in vista e l'inquadratura finale è quella di oggi.

## 7. File delle animazioni
Cartella `resources/animations/`: un JSON per animazione (nome del file = id) più `personaggio.json`, che dice quale animazione usare e quando.

| File | Contenuto | Avanza con | Appoggio |
|---|---|---|---|
| `fermo` | respiro | tempo | `piedi` |
| `cammino` | passo | strada | `passo` |
| `abbassato` | accucciato | tempo | `piedi` |
| `carica_salto` | da `fermo` ad accucciato | stato (dura `character.jumpWindup`) | `piedi` |
| `salto` | stacco, raccolta, discesa | velocità verticale | `nessuno` |
| `volo` | chi è sbalzato "nuota" | tempo | `nessuno` |
| `disteso` | scivola lungo disteso | tempo | `nessuno` |
| `rialzo_fatica`, `rialzo_scattante`, `rialzo_comico` | sezione 12 | stato | `punti` |
| `raddrizzarsi` | chi si ferma senza essersi disteso | stato | `punti` |

I valori delle prime sette sono quelli attuali di `PuppetPose`.

### Struttura
```jsonc
{
  "avanza": "tempo",            // tempo | strada | velocita_verticale | stato
  "appoggio": "piedi",          // piedi | passo | nessuno | punti
  "faccia": "NORMAL",           // facoltativa, vale per tutte le pose; una posa puo' cambiarla
  "pose": [
    {
      "a": 0,                   // quando: secondi, cicli, px/s oppure 0-1, secondo "avanza"
      "arrivo": "morbida",      // passaggio dalla posa precedente: lineare | morbida | seno
      "angoli": {
        "busto": 0,
        "testa": {"base": 0, "onde": [{"ampiezza": 1.5, "pulsazione": 2.4}]},
        "braccio_vicino": 4
        // ...
      }
    }
  ]
}
```

- **Angoli** (gradi, stesse convenzioni di `PuppetPose`): `busto`, `testa`, `braccio_vicino`, `gomito_vicino`, `braccio_lontano`, `gomito_lontano`,
  `coscia_vicina`, `ginocchio_vicino`, `coscia_lontana`, `ginocchio_lontano`, più `respiro` (frazione). Tutti obbligatori tranne `respiro` (0).
- **Valore**: un numero, oppure `base` più termini facoltativi che si sommano:
  - `onde`: `ampiezza`, `pulsazione` (radianti per secondo o cicli per ciclo di strada), `fase` in gradi, `forma` = `onda` (seno) o `mezza_onda`
    (solo la parte positiva: il ginocchio del passo). `scala` facoltativa: intensità legata a una grandezza;
  - `segue`: `grandezza`, `fattore`, `min`, `max`. Esempi: gli arti che restano indietro nel volo, il busto che si inclina in salita.
- **Grandezze leggibili**: `velocita` (px/s), `velocita_verticale` (px/s, positiva in giù), `rotazione` (gradi/s, da `fTiltSpeed`), `pendenza` (gradi, positiva se
  il terreno scende nel verso in cui guarda). `scala` ha `grandezza`, `da`, `a`, `valori` (due) e passa dall'uno all'altro in modo morbido.
- Prima della prima posa e dopo l'ultima vale la posa più vicina. Con una sola posa l'animazione è fatta dalle sue onde.
- Una posa può indicare `"come": "<id animazione>"` al posto di `angoli`: prende la posa che quell'animazione ha in quel momento. Riferimenti
  circolari = errore.

### `personaggio.json`
- Quale file usare per ogni situazione: fermo, cammino, abbassato, caricamento, salto, volo, disteso.
- Tempi e intensità dei passaggi oggi scritti in `PuppetPose`: stacco da terra (0,15 s), stacco del salto (0,08 s), atterraggio (0,24 s, 70% di
  `abbassato`), lunghezza del ciclo del passo (34/36 dell'altezza).
- La regola del rialzarsi (sezione 12).

### Cosa resta nel codice
Mira del braccio, sguardo e faccia di chi mira o si spaventa, fisica del volo (`Tumble`: inclinazione, distendersi), geometria degli appoggi,
scelta della situazione dallo stato del personaggio.

## 8. Lettura e libreria
- **Jackson 3.3.1** in `lib/`: `jackson-core` e `jackson-databind` 3.3.1 (`tools.jackson`), `jackson-annotations` 2.23. Licenza Apache 2.0.
- Controlli: `FAIL_ON_UNKNOWN_PROPERTIES`, `FAIL_ON_MISSING_CREATOR_PROPERTIES`, `ALLOW_JAVA_COMMENTS`. In più: numeri finiti, `a` crescente, durate
  positive, id fatti solo di lettere, cifre, `_` e `-`, riferimenti esistenti.
- Solo la classe che legge i file conosce Jackson: il resto usa i nostri record.
- Da aggiornare: comandi in `CLAUDE.md` (`lib/*` nel classpath di build, test e avvio), `.idea/libraries/lib.xml`, e la regola sulle librerie in
  `CLAUDE.md` e `CODING_STANDARDS.md`: ammesse per leggere i dati; grafica e audio restano nativi.

## 9. Errori e ricarica
- **All'avvio**, file sbagliato o mancante: ERROR con file, percorso nel JSON e riga quando nota. Il gioco parte con la riserva:
  - uno dei tre rialzi → `raddrizzarsi`;
  - ogni altra animazione, `raddrizzarsi` compreso → una posa in piedi ferma scritta nel codice;
  - `personaggio.json` → i valori di oggi, scritti nel codice.
- **Ricarica in debug**: tasto F10 e comando di script `animations`. Se un file è sbagliato resta in uso la sua versione precedente, con ERROR.
  Un rialzo in corso finisce con la versione con cui è cominciato **(mia)**.
- Comando di script `rise <id>`: tutti si rialzano con quell'animazione, per le prove; `rise auto` torna alla regola.

## 10. Struttura del codice
- Package nuovo `animation`, Java puro: record dei dati, lettura, raccolta di tutte le animazioni, calcolo degli angoli in un istante. Non
  dipende da `graphics`: la logica di gioco ne legge le durate.
- `PuppetPose.of` resta il punto d'ingresso del disegno: sceglie la situazione, chiede gli angoli alle animazioni, aggiunge mira e faccia.
- `Puppet` conserva gli algoritmi `piedi` e `passo` di oggi, senza modifiche, e guadagna `punti`.

**La fase 2 è fatta quando:** una copia delle formule attuali, conservata nei test, dà gli stessi angoli dei file entro 1e-9 su tutte le situazioni,
tempi, velocità e pendenze campionati, e `PuppetTest` passa senza modifiche alle attese.

## 11. Appoggi sul terreno (`punti`)
Ogni posa può avere:
- `appoggi`: ciò che tocca terra tra `mano_vicina`, `mano_lontana`, `ginocchio_vicino`, `ginocchio_lontano`, `piede_vicino`, `piede_lontano`, `sedere`, `pancia`;
- `rotazione`: inclinazione di tutto il corpo (90 = prono, 0 = dritto);
- `pendenza`: da 0 a 1, quanto il corpo segue l'inclinazione del terreno (1 da disteso);
- `sposta`: spostamento orizzontale del bacino, in altezze della figura;
- `altezza`: solo per pose senza appoggi, distanza da terra in altezze della figura (il salto della Scattante).

### Regole
1. **Presa ferma.** Quando un appoggio comincia, il suo punto a terra è quello della posa in cui comincia. Finché resta nelle pose seguenti, mano o
   piede rimane lì e gomito o ginocchio si piega di conseguenza.
2. **Presa graduale.** Tra una posa senza appoggio e una con (o viceversa) l'arto passa per gradi dall'angolo scritto alla presa.
3. **Altezza del corpo.** In ogni posa il bacino sta all'altezza che porta gli appoggi a terra; tra due pose passa per gradi.
4. **Niente dentro il terreno.** Se testa, mani o bacino finirebbero sotto, il corpo si alza.
5. **Punto troppo lontano.** L'arto si tende al massimo verso il punto; il corpo può scendere, mai sprofondare.
6. **Terreno mancante** (bordo, muro): vale la quota sotto il centro del corpo; se manca anche quella, terreno piano.
7. **Continuità.** L'ingresso parte dalla posa in cui il personaggio si è fermato (0,15 s) **(mia)**; l'ultimo tratto arriva alla figura in piedi
   calcolata con l'appoggio `piedi`.

- La posa resta funzione di avanzamento, file, corporatura e terreno: nessuno stato in più nel disegno.
- Oggi `CharacterRenderSystem.groundOffset` cerca il terreno solo 18–20 px sopra e sotto i piedi: basta da fermi, non per chi è disteso su un pendio.
  Per `punti` si cerca fino a un'altezza di figura.
- Se il terreno sparisce mentre si rialza, cade e l'animazione prosegue senza appoggi, come oggi. Un nuovo colpo la interrompe.

## 12. Tre modi di rialzarsi
Dopo il volo il corpo è prono, testa avanti. Le tabelle danno fasi e appoggi; gli angoli si regolano guardando le immagini.

**A fatica** (`rialzo_fatica`, 1,2 s)

| Avanz. | Posa | Appoggi |
|---|---|---|
| 0 | disteso | pancia |
| 0,15 | mani puntate accanto alle spalle | pancia, mani |
| 0,40 | braccia tese, busto sollevato, ginocchia sotto | mani, ginocchia |
| 0,60 | un piede piantato avanti, busto che sale | mano vicina, ginocchio lontano, piede vicino |
| 0,80 | mano staccata, spinta sulle gambe | piedi |
| 1 | in piedi | piedi |

**Scattante** (`rialzo_scattante`, 0,5 s)

| Avanz. | Posa | Appoggi |
|---|---|---|
| 0 | disteso | pancia |
| 0,20 | mani puntate, corpo raccolto | mani |
| 0,45 | spinta: gambe portate sotto, in aria | nessuno, `altezza` circa 0,1 |
| 0,70 | atterra accucciato | piedi |
| 1 | in piedi | piedi |

**Comica** (`rialzo_comico`, 2,0 s)

| Avanz. | Posa | Appoggi |
|---|---|---|
| 0 | disteso | pancia |
| 0,12 | si spinge su con le mani | mani, ginocchia |
| 0,28 | si lascia cadere seduto, gambe avanti | sedere, piedi |
| 0,28–0,65 | stordito: scuote la testa tre volte, busto che ondeggia | sedere, piedi |
| 0,80 | mani a terra, piedi raccolti | mani, piedi |
| 1 | in piedi | piedi |

- Per scuotere la testa ogni posa può avere `testa_specchiata`, che usa lo specchio già presente in `PuppetPose`.
- Durante la prima metà la faccia è `SHOCKED`, poi `NORMAL`.
- La durata sta nel file (`durata`, solo per i rialzi): `character.riseTime` sparisce da configurazione e codice.
- `raddrizzarsi` dura 0,42 s, il minimo di oggi. **(mia)**
- Una posa può avere `"voltati": true`: da lì il personaggio guarda chi ha sparato, come oggi quando sta per alzarsi. Se manca, si gira alla fine.
  È ammesso solo in pose appoggiate sui soli piedi (altrimenti errore): la figura si specchia e la presa si ricalcola da lì.

### Chi usa quale
Tipo di colpo, aggiunto a `PhysicsEvents.Pushed`: `mischia`, `diretto` (fucile), `esplosione` (bombe, granate, incursione). Vale l'ultima spinta che ha
fatto volare via il personaggio. Si sceglie la prima voce presente:
1. scheda del personaggio, per quel tipo: `rise.mischia`, `rise.diretto`, `rise.esplosione`;
2. scheda del personaggio, per tutto: `rise`;
3. regola in `personaggio.json`: mischia → `rialzo_scattante`, diretto → `rialzo_fatica`, esplosione → `rialzo_comico`.

- Nelle schede le chiavi sono facoltative e la loro assenza non dà WARN. Un nome inesistente dà ERROR e si passa alla voce successiva.
- Chi non si è mai disteso usa sempre `raddrizzarsi`.
- Assegnazioni iniziali **(mia, si cambiano con una riga)**: Marax sempre `rialzo_fatica` (pesante e lento); Sinergia e Luigy sempre
  `rialzo_scattante` (agili). Così la Scattante si vede anche senza armi da mischia. Tutti gli altri seguono il colpo.

### Cambio di turno
Oggi il turno passa quando i corpi sono fermi, anche se qualcuno si sta rialzando, e chi si rialza non può agire. Con la Comica il nuovo
personaggio potrebbe restare bloccato fino a 2 s. `TurnFlow` aspetta quindi che nessuno si stia rialzando; il limite `turn.settleTimeout` resta.

## 13. Verifiche
Test headless, raccolti da `RunAllTests`:
- **Lettura:** chiave ignota, mancante, numero non valido, riferimento circolare, file assente → ERROR e riserva; ricarica con errore → versione
  precedente.
- **Identità** con le formule attuali (sezione 10).
- **Rialzi:** i tre stili, su pendenze da −0,8 a 0,8, corporature da 0,8 a 1,25, nei due versi:
  - mani e piedi in presa si muovono al massimo di 2 px a grandezza di gioco, le ginocchia di 4 (escluso lo step in cui si volta);
  - nulla è sotto il terreno, né il corpo sospeso, oltre 60 unità dello scheletro (la soglia del test attuale); il tratto in aria della Scattante è
    escluso dal controllo di sospensione;
  - nessuno scatto tra due step: busto sotto 40 unità, come oggi, anche all'ingresso e all'arrivo in piedi;
  - dura quanto dice il file.
  Sostituiscono `testRiseIsGrounded` e `testShortRiseWhenUpright`; il resto di `PuppetTest` non cambia.
- **Scelta:** le tre precedenze per ogni tipo di colpo. **Turno:** non passa mentre qualcuno si rialza.
- **Fucile e camera:** come nelle sezioni 5 e 6.

A occhio, con script di debug e screenshot: ogni rialzo in 8 fotogrammi, in piano e in pendio. **Il giudizio finale sui movimenti è dell'utente in
partita.** FPS misurati prima e dopo con tutti i personaggi in scena.

## 14. Lasciato a chi costruisce
Nomi delle classi, angoli esatti delle pose, numeri fini delle particelle, metodo di calcolo di braccia e gambe, organizzazione dei test.
