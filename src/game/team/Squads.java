package game.team;

import core.config.CharacterSettings;
import core.config.CharacterSheet;
import core.config.TeamSettings;
import core.log.Log;
import core.log.LogCategory;
import ecs.Entity;
import ecs.World;
import ecs.components.CharacterComponent;
import ecs.components.HealthComponent;
import ecs.systems.PhysicsEvents;
import ecs.systems.PhysicsEvents.Removed;
import game.Bodies;
import game.team.SpawnPlanner.Spot;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.stream.Collectors;

/**********************************************************************************************
 * Le squadre in partita: crea i personaggi e tiene il turno. Le squadre si alternano e ognuna ricorda chi dei suoi
 * ha giocato per ultimo, quindi chi manca non fa saltare il giro agli altri.
 */
public final class Squads {

    /**
     * Stato di un componente in campo.
     * @param hp vita; 0 se e' morto o il corpo non c'e' piu'
     * @param max vita massima
     * @param active e' il suo turno
     */
    public record Member(CharacterSheet sheet, int hp, int max, boolean active) {}

    private final World mWorld;
    private final List<TeamSettings> mTeams;
    private final List<List<Entity>> mMembers = new ArrayList<>();
    /** Vita massima di ognuno: serve anche quando il corpo non c'e' piu'. */
    private final List<List<Integer>> mMaxHealth = new ArrayList<>();
    /** Ultimo componente attivo di ogni squadra; -1 = nessuno ancora. */
    private final int[] nLast;
    private int nTeam;
    private Entity mActive;


    /** @param mSpots posti di caduta: il primo della squadra va al suo primo componente, e cosi' via */
    public Squads(World mWorld, List<TeamSettings> mTeams, List<Spot> mSpots, CharacterSettings mSettings) {
        this.mWorld = mWorld;
        this.mTeams = mTeams;
        this.nLast = new int[mTeams.size()];
        Arrays.fill(this.nLast, -1);
        for (int t = 0; t < mTeams.size(); t++) {
            int nCurrent = t;
            TeamSettings mTeam = mTeams.get(t);
            List<Spot> mOwn = mSpots.stream().filter(s -> s.team() == nCurrent).toList();
            List<Entity> mList = new ArrayList<>();
            for (int i = 0; i < Math.min(mOwn.size(), mTeam.members().size()); i++) {
                Entity e = Bodies.character(mWorld, mOwn.get(i).x(), mOwn.get(i).y(), mTeam.members().get(i), t, mSettings);
                mList.add(e);
            }
            if (mList.size() < mTeam.members().size()) {
                Log.error(LogCategory.MATCH, "Squadra " + mTeam.name() + ": " + mList.size() + " personaggi su " + mTeam.members().size() + ", manca spazio");
            }
            this.mMembers.add(mList);
            this.mMaxHealth.add(mList.stream().map(e -> mWorld.getComponent(e, HealthComponent.class).nMax).toList());
        }
        // Parte indietro di uno: il primo next() da' il turno alla prima squadra.
        this.nTeam = mTeams.size() - 1;
        if (!this.startWith(mSettings.firstTurn())) this.next();
    }

    /** Da' il primo turno al personaggio con questa scheda; false se vuota o se non e' in campo. */
    private boolean startWith(String mId) {
        if (mId.isEmpty()) return false;
        for (int t = 0; t < this.mMembers.size(); t++) {
            List<Entity> mList = this.mMembers.get(t);
            for (int n = 0; n < mList.size(); n++) {
                if (!this.mTeams.get(t).members().get(n).id().equals(mId)) continue;
                this.nTeam = t;
                this.nLast[t] = n;
                this.mActive = mList.get(n);
                Log.info(LogCategory.MATCH, "Comincia " + this.name(t, n) + " (" + this.mTeams.get(t).name() + ")");
                return true;
            }
        }
        Log.warn(LogCategory.MATCH, "turn.first: nessun personaggio in campo con la scheda '" + mId + "', comincia la squadra 1");
        return false;
    }

    /** Personaggio di turno; null se non resta nessuno. */
    public Entity active() {
        return this.mActive != null && HealthComponent.alive(this.mWorld, this.mActive) ? this.mActive : null;
    }

    /** Chi era di turno e' morto o non c'e' piu', e il turno non e' ancora passato. */
    public boolean activeLost() {
        return this.mActive != null && this.active() == null;
    }

    /** Colore di una squadra (ARGB). */
    public int color(int nTeam) {
        return this.mTeams.get(nTeam).color();
    }

    /** Indice della squadra di turno. */
    public int activeTeam() {
        return this.nTeam;
    }

    /** Vero se e' di turno il capitano della sua squadra. */
    public boolean activeIsCaptain() {
        Entity e = this.active();
        String mCaptain = this.mTeams.get(this.nTeam).captain();
        return e != null && !mCaptain.isEmpty() && this.mWorld.getComponent(e, CharacterComponent.class).mSheet.id().equals(mCaptain);
    }

    /** Passa il turno al prossimo vivo, alternando le squadre. */
    public void next() {
        this.mActive = null;
        for (int k = 1; k <= this.mMembers.size(); k++) {
            int t = (this.nTeam + k) % this.mMembers.size();
            List<Entity> mList = this.mMembers.get(t);
            for (int i = 1; i <= mList.size(); i++) {
                int n = (this.nLast[t] + i) % mList.size();
                if (!HealthComponent.alive(this.mWorld, mList.get(n))) continue;
                this.nTeam = t;
                this.nLast[t] = n;
                this.mActive = mList.get(n);
                Log.info(LogCategory.MATCH, "Tocca a " + this.name(t, n) + " (" + this.mTeams.get(t).name() + ")");
                return;
            }
        }
    }

    /** Eventi dell'ultimo step: se il personaggio di turno non c'e' piu' si passa al successivo. */
    public void onRemoved(List<PhysicsEvents.Event> mEvents) {
        this.onRemoved(mEvents, true);
    }

    /**
     * @param bPassTurn false dopo lo sparo: di turno non resta nessuno finche' TurnFlow non passa al successivo
     * @return true se il turno e' passato
     */
    public boolean onRemoved(List<PhysicsEvents.Event> mEvents, boolean bPassTurn) {
        boolean bPassed = false;
        for (PhysicsEvents.Event e : mEvents) {
            if (e instanceof Removed r) bPassed |= this.onRemoved(r, bPassTurn);
        }
        return bPassed;
    }

    private boolean onRemoved(Removed r, boolean bPassTurn) {
        for (int t = 0; t < this.mMembers.size(); t++) {
            int n = this.mMembers.get(t).indexOf(r.entity());
            if (n < 0) continue;
            Log.info(LogCategory.CHAR, this.name(t, n) + " e' fuori gioco (" + r.cause() + ")");
            if (!bPassTurn || !r.entity().equals(this.mActive)) return false;
            this.next();
            return true;
        }
        return false;
    }

    /** Personaggi vivi di una squadra. */
    public List<Entity> alive(int nTeam) {
        return this.mMembers.get(nTeam).stream().filter(e -> HealthComponent.alive(this.mWorld, e)).toList();
    }

    /** Tutti i componenti scesi in campo, morti compresi, nell'ordine della squadra. */
    public List<Member> members(int nTeam) {
        List<Member> l = new ArrayList<>();
        List<Entity> mList = this.mMembers.get(nTeam);
        Entity mCurrent = this.active();
        for (int n = 0; n < mList.size(); n++) {
            Entity e = mList.get(n);
            int nHp = HealthComponent.alive(this.mWorld, e) ? this.mWorld.getComponent(e, HealthComponent.class).nHp : 0;
            l.add(new Member(this.mTeams.get(nTeam).members().get(n), nHp, this.mMaxHealth.get(nTeam).get(n), e.equals(mCurrent)));
        }
        return l;
    }

    /** Nome e vita di ogni componente di una squadra, per l'overlay di debug. */
    public String describeHealth(int nTeam) {
        return this.members(nTeam).stream().map(m -> m.sheet().name() + " " + (m.hp() > 0 ? String.valueOf(m.hp()) : "morto"))
                .collect(Collectors.joining("  "));
    }

    /** Descrizione del personaggio di turno, per l'overlay di debug. */
    public String describeActive() {
        Entity e = this.active();
        if (e == null) return "nessuno";
        CharacterComponent c = this.mWorld.getComponent(e, CharacterComponent.class);
        return c.mSheet.name() + " (" + this.mTeams.get(c.nTeam).name() + ") " + c.state + (c.bCrouched ? " abbassato" : "");
    }

    private String name(int t, int n) {
        return this.mTeams.get(t).members().get(n).name();
    }
}
