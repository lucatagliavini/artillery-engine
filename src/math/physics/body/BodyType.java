package math.physics.body;

public enum BodyType {

    /**
     * Corpo statico: massa infinita, non si muove mai.
     * Usato per muri, pavimenti e ostacoli fissi.
     * - fInvMass = 0
     * - fInvInertia = 0
     * - Non risponde a forze né impulsi
     * - Partecipa alla collision detection come riferimento fisso
     */
    STATIC,

    /**
     * Corpo kinematico: si muove ma non risponde alle forze fisiche.
     * Usato per piattaforme mobili, proiettili controllati, nemici.
     * - fInvMass = 0
     * - fInvInertia = 0
     * - La velocità viene impostata manualmente dal codice di gioco
     * - Può spingere corpi Dynamic ma non viene spinto da essi
     */
    KINEMATIC,

    /**
     * Corpo dinamico: massa finita, risponde a forze e gravità.
     * Usato per oggetti fisici reali — casse, palle, personaggi ragdoll.
     * - fInvMass = 1 / fMass
     * - fInvInertia = 1 / fInertia
     * - Risponde a forze, impulsi e collisioni
     */
    DYNAMIC
}