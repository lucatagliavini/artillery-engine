package ecs.components;

import core.config.CharacterSheet;
import ecs.Component;

/**********************************************************************************************
 * Stato di un personaggio (design sez. 5.6). Lo scrivono CharacterControllerSystem (comandi) e
 * CharacterStateSystem (transizioni); il disegno lo legge soltanto.
 */
public class CharacterComponent implements Component {

    public enum State {
        /** Fermo o in cammino: per la fisica e' addormentato. */
        GROUNDED,
        /** Salto o caduta. */
        AIRBORNE,
        /** Sbalzato da un'esplosione: rotola finche' non si ferma. */
        BLOWN
    }

    public final CharacterSheet mSheet;
    public final int nTeam;

    public State state = State.AIRBORNE;
    public boolean bCrouched = false;
    public boolean bWalking = false;
    /** Verso in cui guarda: 1 destra, -1 sinistra. */
    public int nFacing = 1;
    /** Mira (radianti, 0 = destra, positivi verso il basso), oscillazione inclusa. */
    public double fAim = 0.0;
    /** Mira scelta col cursore, senza oscillazione. */
    public double fAimBase = 0.0;
    /** Tempo dell'oscillazione della mira (s): non riparte ai cambi di stato. */
    public double fSwayTime = 0.0;
    /** Tempo trascorso nello stato corrente (s). */
    public double fStateTime = 0.0;
    /** Strada percorsa camminando (px). */
    public double fWalked = 0.0;

    public CharacterComponent(CharacterSheet mSheet, int nTeam) {
        this.mSheet = mSheet;
        this.nTeam = nTeam;
    }

    /** Cambia stato e ne azzera il tempo; fuori da terra non si cammina e non si sta abbassati. */
    public void enter(State mNew) {
        this.state = mNew;
        this.fStateTime = 0.0;
        if (mNew == State.GROUNDED) return;
        this.bWalking = false;
        this.bCrouched = false;
    }
}
