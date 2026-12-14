package math.physics.forces;

import math.physics.body.RigidBody;

import java.util.ArrayList;
import java.util.List;

public class ForceRegistry {

    // --------------------------------------------------------
    // CLASSE INTERNA: associazione generatore-corpo
    // --------------------------------------------------------
    private static class ForceEntry {
        final ForceGenerator mGenerator;
        final RigidBody      mBody;

        ForceEntry(ForceGenerator mGenerator, RigidBody mBody) {
            this.mGenerator = mGenerator;
            this.mBody      = mBody;
        }
    }

    // --------------------------------------------------------
    // STATO INTERNO
    // --------------------------------------------------------
    private final List<ForceEntry> mEntries = new ArrayList<>();

    // --------------------------------------------------------
    // REGISTRAZIONE
    // --------------------------------------------------------

    /**
     * Registra un generatore di forze per un corpo specifico.
     * Da quel momento il generatore viene chiamato ad ogni frame.
     */
    public void add(ForceGenerator mGenerator, RigidBody mBody) {
        if (mGenerator == null || mBody == null) {
            throw new IllegalArgumentException("ForceGenerator e RigidBody non possono essere null.");
        }
        mEntries.add(new ForceEntry(mGenerator, mBody));
    }

    /**
     * Rimuove tutte le associazioni tra un generatore e un corpo specifico.
     */
    public void remove(ForceGenerator mGenerator, RigidBody mBody) {
        mEntries.removeIf(e -> e.mGenerator == mGenerator && e.mBody == mBody);
    }

    /**
     * Rimuove tutte le associazioni che coinvolgono un corpo specifico.
     * Utile quando un RigidBody viene rimosso dal PhysicsWorld.
     */
    public void removeAllForBody(RigidBody mBody) {
        mEntries.removeIf(e -> e.mBody == mBody);
    }

    /**
     * Rimuove tutte le associazioni che coinvolgono un generatore specifico.
     * Utile per disattivare globalmente una forza come la gravità.
     */
    public void removeAllForGenerator(ForceGenerator mGenerator) {
        mEntries.removeIf(e -> e.mGenerator == mGenerator);
    }

    /**
     * Rimuove tutte le associazioni.
     */
    public void clear() {
        mEntries.clear();
    }

    // --------------------------------------------------------
    // APPLICAZIONE
    // --------------------------------------------------------

    /**
     * Applica tutte le forze registrate ai rispettivi corpi.
     * Chiamato dal PhysicsWorld ad ogni frame prima dell'integrazione.
     */
    public void applyAll(double fDeltaTime) {
        for (ForceEntry entry : mEntries) {
            entry.mGenerator.applyForce(entry.mBody, fDeltaTime);
        }
    }

    // --------------------------------------------------------
    // QUERY
    // --------------------------------------------------------

    /** Restituisce il numero di associazioni attive. */
    public int getCount() {
        return mEntries.size();
    }

    /** Verifica se un corpo ha almeno un generatore registrato. */
    public boolean hasGenerators(RigidBody mBody) {
        for (ForceEntry entry : mEntries) {
            if (entry.mBody == mBody) return true;
        }
        return false;
    }
}