# Animazioni su file — requisiti raccolti (il design si scrive dopo l'ambiente)

Richiesta dell'utente (2026-12-28): animazioni in file esterni caricati all'avvio, modificabili senza toccare il codice; parser ed esecutore
flessibili, sistema robusto e strutturato.

## Deciso dall'utente
- **Librerie esterne ammesse per leggere i dati.** Motore grafico e audio restano nativi. (Da riportare in `CLAUDE.md` e
  `CODING_STANDARDS.md` quando arriva la prima libreria.)
- **Le animazioni che dipendono dal terreno devono continuare a funzionare, e deve essere possibile crearne di nuove.**

## Il terreno oggi
La posa (`PuppetPose`) non conosce il terreno: l'adattamento avviene dopo, in `Puppet.layout(posa, corporatura, Ground, bPlanted)`. Da conservare:
- in piedi e abbassato: ogni piede sulla sua quota, il bacino scende e la gamba più alta si piega;
- in cammino: il piede alzato resta alzato sopra il pendio;
- disteso: corpo lungo la pendenza (`slope`);
- mentre si rialza: il punto più basso poggia a terra e la figura passa per gradi ai piedi piantati;
- in aria: terreno ignorato.

Proposta: ogni animazione su file dichiara **come si appoggia** (piedi piantati, passo, corpo disteso, nessuno). La geometria resta nel codice, così
un'animazione nuova si adatta al pendio scrivendo solo il file. La pendenza sarà anche una grandezza leggibile dalle animazioni (es. busto più
inclinato in salita).

## Proposte da confermare nel design
- JSON con Jackson 3.3.1 (jar in `lib/`), controlli severi: chiave ignota o mancante = errore. Provato il 2026-12-28 contro Gson 2.15.0, che le ignora.
  - Jar: `tools.jackson` core e databind 3.3.1 più `jackson-annotations` **2.23** (con la 3.0-rc5: `NoClassDefFoundError`), circa 2,7 MB.
  - Opzioni: `FAIL_ON_UNKNOWN_PROPERTIES`, `FAIL_ON_MISSING_CREATOR_PROPERTIES`, `ALLOW_JAVA_COMMENTS`. Riga e colonna da
    `JacksonException.getLocation()`; per una chiave ignota la riga manca, ma c'è il percorso nel file.
- Ogni animazione dichiara cosa la fa avanzare: tempo, strada percorsa, velocità verticale, avanzamento di uno stato.
- Nel codice restano mira, sguardo, fisica del volo (`Tumble`) e appoggio al terreno.
- File sbagliato: ERROR con file e riga, animazione di riserva, il gioco parte. Ricarica con un tasto in debug.
- Primo traguardo: animazioni di oggi trasferite nei file con pose identiche; `PuppetTest` resta verde senza modifiche alle attese, prove su pendio comprese.
