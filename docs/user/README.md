# Documentazione Utente

Game engine 2D in Java/JavaFX per un gioco di artiglieria a turni su terreno distruttibile
(genere "Worms-like"). Specifiche di design in fase di definizione.

## Requisiti

- **Java 25** (JDK 25)
- **OpenJFX 25.0.2** — JavaFX SDK installato in `C:\Program Files\Java\OpenJFX\javafx-sdk-25.0.2\`
- IntelliJ IDEA (consigliato)

## Avvio

1. Aprire il progetto in IntelliJ
2. Verificare che il JDK sia impostato a Java 25
3. Verificare che la libreria `lib` punti a `javafx-sdk-25.0.2/lib`
4. Eseguire `Main.java`

## Finestra

- Risoluzione finestra: **1280 × 720**
- Canvas di rendering: **800 × 600**
- Update rate: **120 UPS** (fisica), rendering non limitato

## Configurazione

Tutte le costanti modificabili sono in `src/core/Settings.java`.

## Controlli

*(da definire)*
