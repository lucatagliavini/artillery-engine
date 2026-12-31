# Ritocchi dopo la prova di M5 — disegno breve

Approvato dall'utente il 2026-12-31, dopo una partita intera giocata a mano.

**Perché:** il Reboot del Capo sembrava una seconda granata; barre della vita di lunghezza diversa si leggono male; l'orologio che cambia
significato dopo il primo colpo di fucile confonde.

## Approcci per il Reboot del Capo

| Strada | Pro e contro |
|---|---|
| **Razzo teso** (scelta) | si carica come prima ma cade poco: la mira conta ancora e si distingue dalla granata |
| Dritto, senza carica né caduta | quasi un fucile con esplosione da 60 danni |
| Solo aspetto | resta una granata travestita |

## Cosa cambia

- **Reboot del Capo:** `gravity=0.35` e `trail=true` in `arma.properties`, validi per ogni arma `lanciato` (default 1 e false). Il proiettile è uno
  **stivale-razzo che vola con la suola in avanti**; dietro fiamma e fumo, che sono particelle e fanno luce. Danno, raggio, carica, vento: come prima.
- **Barre della vita:** tutte lunghe uguali, piene in percentuale, con vita attuale e massima scritte sopra (`77 / 115`). La vita dei personaggi non cambia.
- **Secondo timer:** sotto l'orologio, più piccolo, solo mentre si aspetta il colpo successivo. L'orologio del turno resta fermo al primo sparo.
  L'avviso dei trucchi scende sotto il secondo timer quando c'è.
- **Immagine:** si prova Codex con una descrizione onesta (oggetto comico di un gioco a cartoni). Se il filtro rifiuta, si disegna a codice.
