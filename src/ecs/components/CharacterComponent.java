package ecs.components;

import animation.Animation;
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
    /** Caricamento del salto, da 0 (nessuno) a 1 (stacco): il personaggio si accuccia prima di saltare. */
    public double fWindup = 0.0;
    /** Inclinazione in avanti di tutto il corpo (gradi, 0 = in piedi) e sua velocita' (gradi/s): le muove Tumble. */
    public double fTilt = 0.0;
    public double fTiltSpeed = 0.0;
    /** Volo: ha gia' toccato il suolo, e la pendenza su cui e' disteso (gradi, positiva se scende nel verso in cui guarda). */
    public boolean bTouched = false;
    /** Volo: si e' staccato dal terreno da cui e' partito. */
    public boolean bLifted = false;
    public double fLieSlope = 0.0;
    /** Volo: va all'indietro, sulla schiena; finisce quando rotola a pancia sotto. */
    public boolean bBackward = false;
    /** Sbalzato: angoli (animation.Channel) e velocita' (gradi/s) di braccia, gambe, busto e testa; li muove LimbInertia. null = dalla posa. */
    public double[] mLimbs = null;
    public double[] mLimbSpeeds = null;
    /** Ultimi angoli disegnati: li scrive il disegno, solo perche' un volo cominci da li'. */
    public double[] mShown = null;
    /** Velocita' (px/s) e rotazione (gradi/s) allo step prima: la differenza e' l'urto che scuote gli arti. */
    public double fLastVx = 0.0;
    public double fLastVy = 0.0;
    public double fLastSpin = 0.0;
    /** Quanto braccia e gambe sono distese a contatto col suolo, da 0 (in aria) a 1. */
    public double fLying = 0.0;
    /** Si rialza dopo un volo: avanzamento da 0 a 1, inclinazione e pendenza da cui e' partito. */
    public boolean bRising = false;
    public double fRise = 0.0;
    public double fRiseFrom = 0.0;
    public double fRiseSlope = 0.0;
    /** Animazione del rialzarsi in corso: resta la stessa anche se intanto i file si ricaricano. */
    public Animation mRise = null;
    /** Che cosa lo ha fatto volare via l'ultima volta. */
    public HitKind hitKind = HitKind.ESPLOSIONE;
    /** Dopo un volo, appena si alza, si gira verso questa x del mondo (chi ha sparato); NaN = nessuna. */
    public double fLookX = Double.NaN;
    /** In aria per un salto, non per una caduta. */
    public boolean bJumped = false;
    /** Appena atterrato da un salto o da una caduta: le gambe assorbono il colpo. */
    public boolean bLanding = false;
    /** Vita finita: non agisce e non si rialza; il corpo resta finche' il turno non passa (Graves). Lo scrive DamageSystem. */
    public boolean bDead = false;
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
        this.fWindup = 0.0;
        this.bJumped = false;
        this.bLanding = false;
        if (mNew == State.GROUNDED) return;
        this.bWalking = false;
        this.bCrouched = false;
    }
}
