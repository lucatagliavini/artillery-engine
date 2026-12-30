# Volo di chi è colpito: pose e inerzia — design

Stato: **approvato** (2026-12-30), compreso il volo all'indietro. Data: 2026-12-30. Branch `animazioni-su-file`, prima del merge.
Le scelte segnate **(mia)** sono proposte di Claude, non richieste dell'utente.

## 1. Perché
Chi è sbalzato "nuota": `volo.json` ha una posa sola, con braccia e gambe mosse da un'onda fissa. Dopo i nuovi rialzi è il movimento più
artefatto del gioco (segnalato dall'utente, 2026-12-30).

## 2. Obiettivi e limiti
**Obiettivi**
- Il corpo reagisce a ciò che succede: colpo, salita, punto più alto, caduta, rimbalzo.
- Nessuno scatto di braccia e gambe quando si viene colpiti, anche mentre ci si sta rialzando o in volo.
- Pose e inerzia ritoccabili nei file, con F10.

**Fuori da questo lavoro:** traiettorie, danni, urti, durata del turno, i tre rialzi, le altre animazioni.

**Da evitare**
- Capriole (scartate dall'utente, 2026-12-18) e ragdoll.
- Movimenti ciclici a corpo in volo: è il difetto da togliere.
- Gomiti e ginocchia piegati al contrario; arti che vibrano a terra.

**Vincoli:** solo aspetto. Si atterra sempre a pancia sotto, perché i rialzi partono da lì. Almeno 60 FPS.

## 3. Approcci
- **A. Solo pose nuove nel file:** poco lavoro, ma voli simili sembrano identici.
- **B. Pose più inerzia degli arti** (scelto dall'utente): gli arti inseguono la posa con una molla. Più codice e valori da tarare.
- **C. Ragdoll:** vario ma imprevedibile, difficile da raccordare ai rialzi.

## 4. Pose
| Momento | Posa | Guidata da |
|---|---|---|
| Colpo (circa 0,15 s) | busto piegato, testa e arti sbattuti | tempo dal colpo |
| Salita | busto inarcato, braccia e gambe che restano indietro | velocità verticale |
| Punto più alto | raccolto, ginocchia piegate | velocità verticale |
| Caduta | braccia avanti a proteggersi, gambe quasi tese | velocità verticale |
| A terra | `disteso`, come oggi | contatto |

- `volo.json` riscritto con `avanza: velocita_verticale` e senza onde.
- Nuovo `colpito.json` (`avanza: stato`), nuova situazione `colpito` e sua durata in `personaggio.json`.
- Una sola posa di colpo per tutte le armi **(mia)**: la differenza la fa la forza della spinta.

### Verso del volo (deciso con l'utente, 2026-12-30)
- Colpo **alle spalle** (vola nel verso in cui guarda): a testa avanti, come oggi.
- Colpo **di fronte** (vola nel verso opposto): all'indietro, sulla schiena, senza voltarsi. Posa in `volo_indietro.json`, nuova situazione
  `volo_indietro`: braccia e gambe restano verso chi ha sparato.
- Al primo contatto col suolo chi è sulla schiena rotola sul fianco: figura specchiata e inclinazione di segno opposto, quindi testa e piedi
  restano dov'erano a schermo. Poi disteso e rialzo come oggi.
- Se il passaggio si nota troppo, il rimedio è un rialzo da supino: lavoro a parte.

## 5. Inerzia
- Ogni angolo (busto, testa, braccia, gomiti, cosce, ginocchia) ha posizione e velocità, e insegue la posa con una molla smorzata.
- La posa di partenza è quella **disegnata** nell'istante del colpo.
- Tre cose danno un impulso agli arti: la spinta ricevuta (più forte = più scomposti, con un massimo), la rotazione del corpo, il cambio
  brusco di velocità in un rimbalzo.
- Gomiti e ginocchia restano tra 0 e 150 gradi: al limite si fermano.
- A terra lo smorzamento sale: gli arti si posano senza vibrare.
- I valori (prontezza e smorzamento di arti, giunture e testa; forza degli impulsi) stanno in `personaggio.json`, blocco `inerzia`. Blocco
  mancante o sbagliato = valori di riserva, più ERROR nel log se sbagliato.

## 6. Dove
- Nuova classe `game/character/LimbInertia`, Java puro, chiamata da `CharacterStateSystem` a ogni step fisso: il risultato non dipende dagli FPS.
- `CharacterComponent` conserva angoli e velocità degli arti, e gli ultimi angoli disegnati.
- `PuppetPose`: chi è sbalzato usa quegli angoli; anche il rialzo parte da lì, al posto di `volo` mescolato a `disteso`.
- Quando la figura si specchia (rotolando sul fianco): braccia e cosce mantengono la direzione a schermo; gomiti e ginocchia, che non possono
  piegarsi al contrario, si raccordano in pochi centesimi di secondo.

## 7. Verifica
- Test: verso del volo per colpi di fronte e alle spalle, nei due sensi; testa e piedi fermi a schermo nel passaggio da schiena a pancia;
  nessuno scatto degli arti oltre una soglia in un colpo da fermo, in cammino, in volo e a metà di ognuno dei rialzi; limiti di gomiti
  e ginocchia; arti fermi entro un tempo massimo una volta a terra; nessuna oscillazione ripetuta in un volo lungo; stesso risultato a parità
  di colpo.
- `PoseIdentityTest`: si toglie solo la parte dello sbalzato. Fermo, cammino, salto e atterraggio devono restare identici.
- `PuppetTest` e `RiseOnMapsTest` verdi: i rialzi non devono peggiorare.
- Screenshot in sequenza con script: fucile, granata, incursione, colpo durante un rialzo. FPS misurati con 5 esplosioni.
- Ultima parola alla prova a mano dell'utente.

## 8. Lasciato a chi costruisce
Angoli esatti delle pose, valori delle molle, soglie dei test. Da aggiornare: `GUIDA_ANIMAZIONI.md` e la voce "Sbalzato" del design generale.
