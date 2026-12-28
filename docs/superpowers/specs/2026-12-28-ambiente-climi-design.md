# Ambiente vivo: climi e vento visibile — design breve

Stato: **approvato dall'utente**. Data: 2026-12-28. Viene prima del sistema di animazioni su file e di M5.

## Perché
Gli scenari sono fermi e il vento non si vede. Neve, sabbia, cenere e foglie portate dal vento rendono vivo l'ambiente e fanno da
indicatore: direzione e forza si leggono dall'aria, senza numeri a schermo (già previsto dal design generale per M6, qui anticipato).

## Deciso dall'utente
- Elementi visibili negli scenari freddi e caldi, con granelli e folate.
- Intensità **variabile**: discreta con poco vento, scenografica con vento forte (fino a circa 300 elementi in vista).
- Particelle **attorno alla camera** (approccio B). FPS misurati prima e dopo.

## Approcci
- **A. Particelle nel mondo**: si posano sul terreno, ma la mappa è 4,5 schermi e quasi tutto il lavoro non si vede.
- **B. Particelle attorno alla camera** (scelto): costo costante, densità uguale a ogni zoom, profondità. Non si posano sul terreno.
- **C. Immagini a tutto schermo che scorrono**: costo minimo, ma ripetizione visibile e folate rigide.

## Come si comporta
- Numero fisso di elementi in coordinate dello schermo virtuale: chi esce da un lato rientra dall'altro.
- Due strati con parallasse: **dietro** al terreno (piccoli, lenti, tanti) e **davanti** (più grandi, veloci, pochi).
- Vento 0: circa 60 elementi quasi fermi. Vento ±1: fino a 300, veloci, allungati nel verso del moto. In mezzo si cresce gradualmente.
- **Folata**: a intervalli casuali una fascia più densa e veloce attraversa lo schermo nel verso del vento. Senza vento non ce ne sono.
- Solo grafica: nessun effetto su proiettili e personaggi. Il caso ha un generatore suo e non cambia la fisica.

## Climi

| Clima | Temi | Elementi |
|---|---|---|
| `neve` | ICE | fiocchi |
| `sabbia` | SAND, SANDSTONE, CLAY | granelli, strisce nelle folate |
| `cenere` | LAVA | cenere che cade, lapilli luminosi che salgono |
| `foglie` | DIRT, MOSS | foglie, polline |
| `polvere` | ROCK | polvere fine |
| `cristalli` | CRYSTAL | pulviscolo luminoso |

`PLAIN` non ha clima. In `map.properties`: `climate=` vuoto = quello del tema, `none` = spento, oppure un nome; `climate.intensity=1` (0-2).

## File
`resources/climates/<id>/clima.properties`, con le regole delle altre configurazioni (mancante = default + WARN, non valido = default + ERROR).
Clima nuovo = cartella nuova, senza codice. Chiavi: elenco degli elementi; per ognuno immagine, colore, quantità a vento 0 e 1, misura, velocità
di caduta (negativa = sale), velocità col vento, ondeggiamento, rotazione, allungamento, opacità, luminoso sì/no; per le folate intervallo,
larghezza e forza.

## Scelte di Claude (da correggere se non vanno)
- Gli elementi hanno un contenitore proprio, separato dalle 2000 particelle di esplosioni e bolle: una tempesta non toglie mai fuoco o fumo.
- Lo strato davanti sta sotto l'HUD e sotto il buio di `light.ambient`; gli elementi luminosi si disegnano sopra il buio, ma non illuminano la scena.
- Immagini: sfumature generate dal codice per fiocchi, granelli, cenere, polvere e lapilli. Solo le foglie chiedono un disegno: prima
  provvisorio, poi un foglio dedicato.
- Fino a M5 il vento parte da 0 e si cambia con F7/F8, come oggi.

## Fuori da questo lavoro
Neve che si accumula, pioggia, fulmini, nuvole mobili, suoni del vento, vento casuale per turno (M5).

## Accettazione
- Test headless: rientro dai bordi, quantità secondo il vento, verso del moto, folata che attraversa e finisce, ripetibilità col seed, file
  mancante o sbagliato, nessun effetto sulla fisica.
- Screenshot dei 6 climi a vento 0, 0,5 e -1; personaggi e proiettili sempre leggibili.
- FPS a 100, 300, 600 e 1000 elementi, a schermo intero e durante un'incursione. A 300 non meno di 60 (partenza: 61, limite dello schermo).
  Se scendono si riducono gli elementi prima di cercare altre strade.
