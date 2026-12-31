package animation;

import ecs.components.HitKind;

import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * Quale animazione usare in ogni situazione e tempi dei passaggi (personaggio.json).
 * @param animations situazione (SITUATIONS) -> id dell'animazione
 * @param fallTime passaggio alla posa in aria quando il terreno manca (s)
 * @param jumpPushTime stacco di un salto: da accucciato a disteso (s)
 * @param landingTime colpo assorbito dalle gambe all'atterraggio (s)
 * @param landingAmount quanto ci si abbassa atterrando, da 0 a 1
 * @param stepCycle strada di un ciclo del passo, in altezze della figura: cosi' i piedi non pattinano
 * @param hitTime quanto dura la posa del colpo di chi vola via (s)
 * @param inertia come gli arti di chi e' sbalzato inseguono la posa
 * @param look quanto si piega il collo di chi segue un colpo con lo sguardo
 * @param rises come ci si rialza dopo ogni tipo di colpo, se la scheda del personaggio non dice altro
 */
public record Cast(Map<String, String> animations, double fallTime, double jumpPushTime, double landingTime, double landingAmount, double stepCycle,
                   double hitTime, Inertia inertia, Look look, Map<HitKind, String> rises) {

    public static final List<String> SITUATIONS = List.of("fermo", "cammino", "abbassato", "carica_salto", "salto", "colpito", "volo", "volo_indietro", "disteso");

    /** Valori usati se il file manca o e' sbagliato. */
    public static final Cast DEFAULT = new Cast(SITUATIONS.stream().collect(Collectors.toMap(Function.identity(), Function.identity())),
            0.15, 0.08, 0.24, 0.7, 34.0 / 36.0, 0.12, Inertia.DEFAULT, Look.DEFAULT,
            Map.of(HitKind.MISCHIA, "rialzo_scattante", HitKind.DIRETTO, "rialzo_fatica", HitKind.ESPLOSIONE, "rialzo_comico"));

    public Cast {
        animations = Map.copyOf(animations);
        rises = Map.copyOf(rises);
    }
}
