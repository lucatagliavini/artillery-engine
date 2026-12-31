package graphics.hud;

import game.character.CharacterCommand;
import graphics.renderer2d.Camera2D;
import graphics.renderer2d.Renderer2D;
import graphics.renderer2d.Viewport;
import graphics.ui.UiDraw;
import math.Vector2D;

/** Freccia sopra la testa di chi gioca, da inizio turno finche' non fa qualcosa; ha la stessa misura a ogni zoom. */
public final class TurnArrow {

    /** Distanza della punta dalla testa (px virtuali). */
    private static final double GAP = 10;

    private boolean bVisible = false;
    /** Tempo trascorso, per l'oscillazione (s). */
    private double fTime = 0.0;


    /** Comincia un turno: la freccia torna. */
    public void newTurn() {
        this.bVisible = true;
    }

    public boolean visible() {
        return this.bVisible;
    }

    /**
     * Da chiamare a ogni step del mondo.
     * @param c comando di chi gioca; la sola mira non conta
     * @param fCharge carica dell'arma
     * @param bAiming non ha ancora sparato e il turno non e' finito
     */
    public void step(CharacterCommand c, double fCharge, boolean bAiming, double dt) {
        this.fTime += dt;
        if (c.walk() != 0 || c.jump() || c.crouch() || fCharge > 0 || !bAiming) this.bVisible = false;
    }

    /**
     * Va chiamato senza camera attiva.
     * @param vHead cima della testa, in coordinate mondo
     * @param iColor colore della squadra
     */
    public void draw(Renderer2D g, Camera2D mCamera, Vector2D vHead, int iColor) {
        if (!this.bVisible) return;
        Viewport v = g.getViewport();
        Vector2D p = mCamera.worldToScreen(vHead.getX(), vHead.getY(), v.getVirtualWidth(), v.getVirtualHeight());
        double k = UiDraw.push(g);
        UiDraw.arrow(g, p.getX() / k, p.getY() / k - GAP, 0, 1, this.fTime, iColor);
        g.popTransform();
    }
}
