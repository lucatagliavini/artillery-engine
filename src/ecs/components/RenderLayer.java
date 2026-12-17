package ecs.components;

/** Ordine di disegno delle entity (design sez. 5.5): valori maggiori stanno davanti. */
public final class RenderLayer {

    /** Manichini di prova; i personaggi li disegna CharacterRenderSystem, dietro a tutto il resto. */
    public static final int DUMMY = 10;
    public static final int PROJECTILE = 30;
    public static final int DEBRIS = 40;


    private RenderLayer() {
    }
}
