# Animazioni dei personaggi

Ogni animazione è un file in `resources/animations/<id>.json`: pose chiave con gli angoli delle articolazioni, e il gioco calcola quelle in
mezzo. Tutto solo aspetto: la fisica non cambia.

- `personaggio.json` dice quale animazione usare in ogni situazione, i tempi dei passaggi e come ci si rialza.
- **F10** (con `debug=true`) rilegge i file a gioco aperto. Un file sbagliato non blocca niente: ERROR nel log con la riga o la chiave, e resta
  l'animazione di prima.
- Sono ammessi i commenti `//`. Una chiave sconosciuta è un errore: un refuso non passa in silenzio.

## Angoli

In gradi; positivo = in avanti, nel verso in cui guarda. 0 = arto disteso verso il basso, busto dritto. Gomiti e ginocchia sono relativi alla
parte sopra e sempre positivi. `respiro` è la frazione di cui si alzano spalle e testa.

`busto`, `testa`, `braccio_vicino`, `gomito_vicino`, `braccio_lontano`, `gomito_lontano`, `coscia_vicina`, `ginocchio_vicino`,
`coscia_lontana`, `ginocchio_lontano`, `respiro`

Un angolo è un numero, oppure `{"base": n, "onde": [...], "segue": [...]}`:

- **onde**: `ampiezza`, `pulsazione` (con `tempo` rad/s, con `strada` giri per ciclo del passo), `fase` in gradi, `forma` (`onda` o
  `mezza_onda`, che non scende sotto zero), `scala` per farla crescere con una grandezza.
- **segue**: una `grandezza` per un `fattore`, tra `min` e `max`. Grandezze: `velocita` e `velocita_verticale` (px/s), `rotazione` (gradi/s del
  corpo), `pendenza` (gradi, positiva se il terreno scende davanti).

## Chiavi del file

| Chiave | Valori |
|---|---|
| `avanza` | `tempo` (s), `strada` (cicli del passo), `velocita_verticale` (px/s, positiva in giù), `stato` (da 0 a 1, deciso dal gioco) |
| `appoggio` | `piedi`, `passo`, `nessuno` (in aria), `punti` (ogni posa dice cosa tocca terra) |
| `durata` | secondi; solo e sempre con `punti` |
| `faccia` | `NORMAL`, `SHOCKED`, `AIMING`, `PAIN`, `JOY`, `KO`; vale per le pose che non ne hanno una |
| `pose` | elenco, con `a` crescente |

Chiavi di una posa:

| Chiave | Significato |
|---|---|
| `a` | dove sta la posa, nell'unità di `avanza` |
| `arrivo` | passaggio dalla posa prima: `lineare`, `morbida`, `seno` |
| `angoli` oppure `come` | gli angoli, o l'id di un'animazione da cui prenderli (`"come": "fermo"`) |
| `faccia`, `testa_specchiata` | espressione; `true` = la testa guarda indietro |

Solo con `punti`:

| Chiave | Significato |
|---|---|
| `appoggi` | cosa tocca terra: `mano_vicina`, `mano_lontana`, `ginocchio_vicino`, `ginocchio_lontano`, `piede_vicino`, `piede_lontano`, `sedere`, `pancia` |
| `rotazione` | inclinazione di tutto il corpo in gradi: 90 = disteso a pancia sotto, testa avanti |
| `pendenza` | quanto il corpo segue il pendio, da 0 a 1 |
| `sposta` | bacino avanti (+) o indietro (−), in altezze di figura |
| `altezza` | distanza da terra di una posa in aria, in altezze di figura; non insieme ad `appoggi` |
| `voltati` | `true` = da qui si gira verso chi lo ha colpito; da qui in poi solo i piedi a terra |

## Appoggi

Gli angoli scritti sono un'intenzione: il gioco porta mani, ginocchia e piedi sul terreno vero e piega gli arti di conseguenza.

- Un appoggio presente in due pose di fila resta **fermo** nel punto in cui ha preso terra. Per spostare una mano, toglierla da una posa.
- I piedi che restano a terra fino all'ultima posa si posano subito dove il personaggio starà in piedi.
- L'altezza del bacino viene dagli appoggi che non sono mani. Non si scrive.
- Se un punto è troppo lontano il bacino gli va incontro, per poco: con una posa impossibile l'arto non arriva e la mano scivola.

Consigli dalle prove:

- a quattro zampe: `rotazione` 0 e `busto` circa 75, non `rotazione` 90. Così le due ginocchia stanno alla stessa altezza;
- `voltati` su una posa quasi in piedi: da accucciato il bacino è fuori centro e il giro si vede come uno scatto;
- tra due pose lontane lasciare almeno 0,1 s;
- `pendenza` alta (0,7–1) quando le mani sono a terra, 0 quando pesa sui piedi.

## Volo di chi è colpito

| Animazione | Quando |
|---|---|
| `colpito` | primi istanti (`durata_colpo` in `personaggio.json`) |
| `volo` | a testa avanti: colpito alle spalle |
| `volo_indietro` | sulla schiena: colpito di fronte. Al primo contatto a corpo quasi orizzontale rotola a pancia sotto |
| `disteso` | da quando tocca il suolo, anche nei rimbalzi |

Qui le pose sono solo l'intenzione: gli arti le inseguono come molle e restano indietro quando il corpo è spinto, rimbalza o gira. Quindi
niente onde nei file: il movimento in più viene dal blocco `inerzia` di `personaggio.json`:

- `arti`, `giunture` (gomiti e ginocchia), `tronco` (busto e testa), `a_terra`: `prontezza` da 1 a 40, più alta = arriva prima alla posa;
  `smorzamento` da 0,05 a 1,5, più basso = oscilla di più, 1 = si ferma senza oscillare;
- `spinta`: quanto scuotono colpi e rimbalzi (0 = niente); `colpo_massimo`: velocità massima che danno (gradi/s);
- `rotazione`: quanto gli arti restano indietro quando il corpo gira (0–1).

## Sguardo

Chi guarda un colpo in volo gira la testa verso di lui. Il blocco `sguardo` di `personaggio.json` dice quanto si piega al massimo il collo, in
gradi rispetto al busto (0–90): `indietro` per guardare in alto, `avanti` per guardare in basso. F10 lo rilegge.

## Rialzarsi

| Animazione | Durata | Regola generale |
|---|---|---|
| `rialzo_scattante` | 0,5 s | colpi in mischia (`mischia`) |
| `rialzo_fatica` | 1,2 s | colpi diretti, come lo Spara-Ticket (`diretto`) |
| `rialzo_comico` | 2 s | esplosioni (`esplosione`) |
| `raddrizzarsi` | 0,42 s | chi si ferma senza essersi disteso |

Conta l'ultimo colpo che lo ha fatto volare. La regola sta in `rialzi` di `personaggio.json`; una scheda in `resources/config/characters/` la
può cambiare:

```properties
# sempre così
rise=rialzo_fatica
# solo per un tipo di colpo: vince su rise
rise.esplosione=rialzo_comico
```

Vale la prima che esiste: `rise.<colpo>`, `rise`, `rialzi`. Il turno aspetta che tutti si siano rialzati.

**Rialzo nuovo:** copiare uno dei file, con `avanza` `stato` e `appoggio` `punti`; prima posa disteso, ultima `"come": "fermo"` coi due piedi a
terra. Poi scriverne l'id in una scheda o in `rialzi`. Anche `PuppetTest.testRises` va esteso col nuovo id: controlla scatti, prese e
profondità su pendii e corporature diverse.

## Prove

Comandi di script (`-Dengine.debugScript`): `animations` rilegge i file, `rise <id>` impone un rialzo a tutti, `rise auto` torna alla regola.

```
1 zoom 3
1.5 rise rialzo_comico
2 blast -12 6 30
3 shot rialzo
```
