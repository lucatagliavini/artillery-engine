# Immagini delle armi

File in `resources/weapons/<id>/`. Per cambiarne una basta sostituire il PNG con lo stesso nome e, per `arma.png`,
rimisurare `grip` e `muzzle` in `arma.properties`. Se un file manca il gioco usa un disegno provvisorio.

| File | Contenuto | Obbligatorio |
|---|---|---|
| `arma.png` | arma impugnata, rivolta a destra, canna orizzontale | no: rettangolo grigio |
| `proiettile.png` | proiettile rivolto a destra: il gioco lo gira dove va | no: pallina grigia |
| `sparo.png` | fotogrammi della fiammata in fila da sinistra, attaccati alla bocca col lato sinistro | no: nessuna fiammata |
| `velivoli/<id>/velivolo.png` | aereo rivolto a destra | no: rettangolo grigio |
| `esplosioni/<id>/esplosione.png` | fotogrammi dell'esplosione in fila da sinistra, centrati sul cratere; durata in `esplosione.properties` | no: solo particelle |

**Regole**
- Fondo magenta piatto `#FF00FF`, anche nei buchi; niente magenta, rosa o viola nel disegno; margini ampi.
- Stile dei fogli dei personaggi: colori piatti, un tono d'ombra, contorno marrone `#4A2008`. Niente mani, testo o loghi.
- Ogni fotogramma di `sparo.png` ed `esplosione.png` è una forma sola: i pezzi staccati conterebbero come fotogrammi in più.
- Tutte le immagini di un'arma hanno la stessa scala: `size` (px nel mondo) diviso la larghezza del disegno in `arma.png`.
- `grip` (dove sta il pugno) e `muzzle` (bocca) sono in pixel di `arma.png`, margini compresi.
- Danno in `arma.properties`: `damage` (base, al corpo o al centro dell'esplosione). Facoltativi, al posto dei valori generali di
  `config/damage.properties`: `damage.head`, `damage.body`, `damage.legs` (moltiplicatori per chi è centrato), `damage.radius` (px, se il danno arriva più o
  meno lontano del cratere). F10 li rilegge a gioco aperto.
- Un'arma `lanciato` senza `sparo.png` è lei stessa il proiettile: dopo il lancio sparisce dalla mano.

| Arma | Origine | Stato |
|---|---|---|
| Bug Critico, Aggiornamento Forzato, aereo, esplosione | Codex (2026-12-19) | da guardare in partita |
| Stivale-razzo del Reboot del Capo (`proiettile.png`) | Codex (2026-12-31) | visto in gioco con script |
| Spara-Ticket, tubo del Reboot del Capo, fiammate | codice: `java docs/assets/DisegnaArmi.java resources/weapons` | da guardare in partita |

Il generatore ha rifiutato i fogli di Spara-Ticket e Reboot del Capo (filtro di sicurezza, `moderation_blocked`): per
queste due armi niente tentativi di aggirarlo, le immagini si disegnano a codice o a mano.

## Comando

Come per i personaggi (`PROMPT_PERSONAGGI.md`), con `resources/characters/tops/tecnici.png` come unico riferimento di stile:

```bash
codex.exe exec --skip-git-repo-check --ignore-user-config -s read-only -C <cartella temporanea> -i=<tecnici.png> - < prompt.txt
```

## Parte comune dei prompt

> Generate exactly ONE image with your image generation tool, then stop. Do not write code or files.
>
> ROLE: you draw weapon sprites for a 2D side-view, turn-based artillery game with a comic tone, set in the IT world. The attached sheet of puppet clothes is the STYLE REFERENCE ONLY (do not draw clothes or people): flat cartoon colors, one shadow tone, thick even dark brown outline (#4A2008, about 9 px), rounded friendly shapes, very few details, readable when drawn 30 px long.
>
> TECHNICAL RULES: Background: one flat pure magenta #FF00FF everywhere, also inside holes. No gradient, shadow, floor, glow or frame. Never use magenta, pink or purple in the drawing. Landscape image. Every item is one separate connected shape with wide empty magenta margins (at least 60 px). Nothing touches another item or the image border. No loose fragments, no small detached bits. Pure side view, pointing RIGHT. No hands, no people, no text, letters, numbers, logos or labels of any kind. Original design, do not copy weapons from existing games.

## Bug Critico

> One row with two items. LEFT ITEM: a hand grenade shaped like a fat round beetle (a software bug): glossy red shell with dark spots, grumpy round eyes, short thick legs folded close to the body, a steel grenade lever and ring pin on top. About 600 px. RIGHT ITEM: the same beetle grenade in flight, same size, without the ring pin, legs spread, shocked eyes, a short lit fuse on top attached to the body.

A sinistra `arma.png`, a destra `proiettile.png`.

## Aggiornamento Forzato

> One row with two items. LEFT ITEM: a rugged handheld radio controller used to call an air strike: chunky dark green device, thick short antenna pointing up and right, small light blue screen showing a simple half-full progress bar, one big orange button. About 550 px tall. RIGHT ITEM: a falling bomb shaped like a software update package: a round-nosed cartoon bomb pointing straight DOWN, nose at the bottom, steel blue body, cardboard-brown band around the middle, four light grey tail fins on top. About 600 px tall.

A sinistra `arma.png`; a destra la bomba, girata di 90° in modo che punti a destra, è `proiettile.png`.

## Reboot del Capo: stivale-razzo

Accettato al primo tentativo descrivendolo per quello che è, un oggetto comico di un gioco a cartoni. Riga di contesto al posto di "ROLE":

> CONTEXT: a sprite for a humorous 2D cartoon video game with office IT characters. The item is a silly flying boot: a pun on "reboot". It is a fictional comedy prop, not a real object.
>
> ITEM: one single chunky brown leather work boot flying to the RIGHT with its SOLE FIRST: the whole flat dark sole faces the right side of the image and is vertical, the toe points UP, the heel is at the bottom, the open top of the boot faces LEFT. Thick dark rubber sole with a few big treads, light brown padded collar around the opening, two small golden rounded fins on the collar side, a short metal exhaust nozzle coming out of the opening on the left. No flame and no smoke (the game adds them).

Ritagliato e ridotto a 740 px di larghezza (24 px nel mondo). Se cambia l'immagine, la fiamma parte da `TAIL` e `NOZZLE_DROP` in `effects.RocketTrail`.

## Aereo

> One single item, about 1100 px wide, centered: a small fat cartoon cargo propeller plane flying to the RIGHT, exact side view, level. Cream body with orange stripe and orange tail, one wing seen from the side, propeller at the nose drawn as a thin light grey blurred disc edge attached to the nose, round cockpit window, open bomb bay under the belly, patched panels as if updated too many times. No pilot.

## Esplosione

Al posto della parte comune, solo le sue righe su stile e regole tecniche (nessun accenno alle armi).

> One horizontal row with six animation frames of a round comic-book burst that turns into a puff of smoke, left to right, evenly spaced: 1 small white-yellow round flash; 2 medium yellow star-shaped burst with orange rim; 3 the largest, round puffy orange and yellow burst; 4 large puffy cloud, orange inside turning grey-brown outside; 5 large grey-brown smoke cloud with soft lobes; 6 smaller light grey smoke puff, about to vanish.
>
> Wide landscape image. Each frame is ONE single connected shape, vertically centered on the same line, with wide empty magenta margins (at least 50 px) from the others and from the border. No loose fragments, no sparks, no debris, no small detached bits.
