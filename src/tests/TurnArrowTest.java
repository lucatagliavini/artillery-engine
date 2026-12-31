package tests;

import game.character.CharacterCommand;
import graphics.hud.TurnArrow;

/** Test headless della freccia su chi gioca: quando si vede e quando no. */
public class TurnArrowTest {

    private static final double DT = 1.0 / 120.0;
    private static final CharacterCommand AIM = new CharacterCommand(0, false, false, 500, 300);

    public static void runAllTests() {
        testAppearsWithTheTurn();
        testMouseDoesNotHide();
        testEveryActionHides();
        System.out.println("TUTTI I TEST TURNARROW PASSATI");
    }

    public static void main(String[] args) {
        runAllTests();
    }

    private static TurnArrow shown() {
        TurnArrow a = new TurnArrow();
        a.newTurn();
        return a;
    }

    private static void testAppearsWithTheTurn() {
        TurnArrow a = new TurnArrow();
        LogTest.assertTrue(!a.visible(), "prima del primo turno no");
        a.newTurn();
        LogTest.assertTrue(a.visible(), "a inizio turno");
    }

    private static void testMouseDoesNotHide() {
        TurnArrow a = shown();
        for (int i = 0; i < 600; i++) a.step(new CharacterCommand(0, false, false, 500 + i, 300 - i), 0, true, DT);
        LogTest.assertTrue(a.visible(), "muovere il mouse non la nasconde");
    }

    private static void testEveryActionHides() {
        record Case(String what, CharacterCommand c, double charge, boolean aiming) {}
        Case[] l = {
                new Case("cammina a destra", new CharacterCommand(1, false, false, 0, 0), 0, true),
                new Case("cammina a sinistra", new CharacterCommand(-1, false, false, 0, 0), 0, true),
                new Case("salta", new CharacterCommand(0, true, false, 0, 0), 0, true),
                new Case("si abbassa", new CharacterCommand(0, false, true, 0, 0), 0, true),
                new Case("carica", AIM, 0.01, true),
                new Case("spara, o il turno finisce", AIM, 0, false)};
        for (Case k : l) {
            TurnArrow a = shown();
            a.step(k.c(), k.charge(), k.aiming(), DT);
            LogTest.assertTrue(!a.visible(), k.what() + ": sparisce");
            a.step(AIM, 0, true, DT);
            LogTest.assertTrue(!a.visible(), k.what() + ": non torna nello stesso turno");
            a.newTurn();
            a.step(AIM, 0, true, DT);
            LogTest.assertTrue(a.visible(), k.what() + ": torna col turno nuovo");
        }
    }
}
