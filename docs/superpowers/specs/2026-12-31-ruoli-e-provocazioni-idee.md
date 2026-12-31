# Ruoli, provocazioni e reclutamento: idee

Stato: **idee raccolte con l'utente** (2026-12-31), non ancora un design. Da riprendere con una spec dedicata dopo M5.
Le scelte segnate **(mia)** sono proposte di Claude, ancora da confermare.

## Ordine
1. M5, tappe 2 e 3. 2. Ruoli e armi nuove. 3. Provocazioni dei capitani. 4. Reclutamento (richiede partite in serie).

## Ruoli
Ogni squadra ha un capitano e tre ruoli. Il turno ruota, quindi ogni ruolo gioca 1 volta ogni 4 turni della squadra, più spesso quando ne muoiono altri.

| Ruolo | Idea dell'utente | Limite |
|---|---|---|
| Cecchino | fucile con mirino laser, più danno | meno vita, preciso solo da disteso |
| Geniere | granate a frammentazione, danno più volte | poche munizioni, danno basso per scheggia (mia) |
| Incursore | più veloce, pendii più ripidi, mischia, più vita | nessun bonus a distanza (mia) |

Assegnazione proposta (mia): Mainframe Stefy, Raf, Marax; Sistemisti Peppe, Alby, Mary (cecchino, geniere, incursore).

### Configurazione
- Un file per ruolo, `resources/roles/<id>.properties`: arma, munizioni, bonus alle caratteristiche, pendenza massima (mia).
- `role=<id>` nella scheda. Valore finale = scheda + bonus del ruolo, così due personaggi con lo stesso ruolo restano diversi (mia).

### Cecchino
Deciso dall'utente:
- Meno vita degli altri.
- Laser lungo.
- Mentre mira, l'inquadratura si allarga fino a dove punta l'arma, al massimo fino alla larghezza della mappa: dà anche la visione d'insieme.
- Per sparare bene si mette disteso, col tasto per abbassarsi: serve un'animazione nuova.
- Il tremolio sta nei file.

Proposte (mie):
- `stat.health` -1; 1 colpo per turno; `damage=40`, `damage.head=2`: 80 in testa, quindi non uccide chi ha vita normale piena. Nessun limite di munizioni.
- Tremolio in gradi, da in piedi e da disteso, corretto da `stat.steady` (oggi letta ma non usata). È un'oscillazione regolare, non un errore
  casuale: il laser la mostra e il colpo parte dove punta in quell'istante.
- Stessa gittata per tutti: a distanza conta già il tremolio.
- Da disteso: niente cammino e angolo di mira limitato, valori nei file.

Da risolvere nella spec:
- La mira segue il mouse nel mondo: se la camera si allarga, il punto sotto il mouse cambia e la mira si sposta da sola. A mouse fermo la direzione
  deve restare ferma.
- Figura distesa per colpi e zone (testa, corpo, gambe), anche sui pendii.
- A mappa intera i personaggi sono piccoli: provare se la testa si riesce ancora a mirare.

## Provocazioni
- I capitani si provocano: Marko dice la battuta e indica più volte l'avversario, Luigy ride a braccia conserte.
- Testa in più a bocca aperta, alternata a quella normale; parole in un fumetto (mia; in alternativa in sovraimpressione).
- Battute e risposte in un file per personaggio, durante la presentazione, saltabili (mia).
- Da verificare: braccia conserte e ordine di disegno dei pezzi.

## Reclutamento
Chi vince può prendere il capitano sconfitto al posto di uno dei tre, perdendo quel ruolo. Aperto: porta con sé la sua arma personale? Proposta: sì (mia).
