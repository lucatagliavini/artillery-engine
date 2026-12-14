package tests;

import inputs.GameAction;

/** Test headless di GameAction: i tap piu' brevi di un update non devono andare persi. */
public class GameActionTest {

    private static final double DT = 1.0 / 120.0;

    public static void runAllTests() {
        testTapBetweenUpdatesIsNotLost();
        testHoldWithAutoRepeatTriggersOnce();
        testNormalPressAndRelease();
        testResetAfterFocusLoss();
        System.out.println("TUTTI I TEST GAMEACTION PASSATI");
    }

    public static void main(String[] args) {
        runAllTests();
    }

    /** Pressione e rilascio arrivati tra due update: il tick successivo vede justPressed e justReleased. */
    private static void testTapBetweenUpdatesIsNotLost() {
        GameAction mAction = new GameAction("TAP");
        mAction.onPressed();
        mAction.onReleased();
        LogTest.assertTrue(mAction.isJustPressed(), "tap: justPressed nel tick successivo");
        LogTest.assertTrue(mAction.isJustReleased(), "tap: justReleased nel tick successivo");
        mAction.onUpdate(DT);
        LogTest.assertTrue(!mAction.isJustPressed(), "tap: justPressed consumato dopo l'update");
        LogTest.assertTrue(!mAction.isJustReleased(), "tap: justReleased consumato dopo l'update");
        LogTest.assertTrue(!mAction.isPressed(), "tap: non piu' premuto");
    }

    /** L'auto-repeat del sistema operativo (press ripetuti) non deve generare nuovi justPressed. */
    private static void testHoldWithAutoRepeatTriggersOnce() {
        GameAction mAction = new GameAction("HOLD");
        mAction.onPressed();
        LogTest.assertTrue(mAction.isJustPressed(), "hold: primo justPressed");
        mAction.onUpdate(DT);
        mAction.onPressed(); // auto-repeat
        LogTest.assertTrue(!mAction.isJustPressed(), "hold: auto-repeat non ritriggera");
        LogTest.assertTrue(mAction.isPressed(), "hold: resta premuto");
    }

    private static void testNormalPressAndRelease() {
        GameAction mAction = new GameAction("NORMAL");
        mAction.onPressed();
        mAction.onUpdate(DT);
        mAction.onUpdate(DT);
        LogTest.assertTrue(mAction.isPressed() && !mAction.isJustPressed(), "premuto da piu' tick");
        mAction.onReleased();
        LogTest.assertTrue(mAction.isJustReleased() && mAction.isReleased(), "rilascio rilevato");
        mAction.onUpdate(DT);
        LogTest.assertTrue(!mAction.isJustReleased(), "rilascio consumato");
    }

    /** Tasto tenuto mentre la finestra perde il focus (rilascio mai ricevuto): reset() lo libera
     * e la pressione successiva genera di nuovo justPressed. */
    private static void testResetAfterFocusLoss() {
        GameAction mAction = new GameAction("FOCUS");
        mAction.onPressed();
        mAction.onUpdate(DT);
        mAction.reset();
        LogTest.assertTrue(!mAction.isPressed(), "reset: non piu' premuto");
        mAction.onPressed();
        LogTest.assertTrue(mAction.isJustPressed(), "reset: la nuova pressione e' vista");
    }
}
