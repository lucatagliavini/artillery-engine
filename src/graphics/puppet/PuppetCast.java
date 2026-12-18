package graphics.puppet;

import core.Settings;
import core.config.CharacterSheet;
import core.config.TeamSettings;
import core.log.Log;
import core.log.LogCategory;
import graphics.Texture;
import resources.TextureLoader;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Function;
import java.util.stream.Collectors;

/** Pezzi di tutti i personaggi delle squadre: costruiti una volta sola e riusati a ogni mappa. */
public final class PuppetCast {

    private record Member(int team, CharacterSheet sheet, int color) {}

    private final Map<Member, PuppetParts> mParts;
    private final List<TeamSettings> mTeams;

    private PuppetCast(List<TeamSettings> mTeams, Map<Member, PuppetParts> mParts) {
        this.mTeams = mTeams;
        this.mParts = mParts;
    }

    /**
     * Costruisce i pezzi in parallelo. I fogli letti stanno in una cache locale, condivisa tra i thread: ogni foglio si
     * legge una volta sola, fogli diversi in parallelo, e finito il lavoro escono dalla memoria (circa 100 MB).
     */
    public static PuppetCast load(List<TeamSettings> mTeams) {
        long nStart = System.nanoTime();
        List<Member> mMembers = new ArrayList<>();
        for (int t = 0; t < mTeams.size(); t++) {
            TeamSettings mTeam = mTeams.get(t);
            for (CharacterSheet s : mTeam.members()) mMembers.add(new Member(t, s, mTeam.color()));
        }
        // distinct: la stessa scheda puo' comparire due volte in una squadra.
        Map<String, Optional<Texture>> mSheets = new ConcurrentHashMap<>();
        Function<String, Texture> mRead = n -> mSheets.computeIfAbsent(n, k -> Optional.ofNullable(TextureLoader.readCharacterSheet(k))).orElse(null);
        Map<Member, PuppetParts> mParts = mMembers.parallelStream().distinct()
                .collect(Collectors.toMap(Function.identity(), m -> PuppetParts.build(m.sheet(), m.color(), mRead, Settings.kits())));
        Log.info(LogCategory.RENDER, "Marionette pronte: " + mParts.size() + " in " + (System.nanoTime() - nStart) / 1_000_000 + " ms");
        return new PuppetCast(mTeams, mParts);
    }

    public PuppetParts get(int nTeam, CharacterSheet mSheet) {
        return this.mParts.get(new Member(nTeam, mSheet, this.mTeams.get(nTeam).color()));
    }
}
