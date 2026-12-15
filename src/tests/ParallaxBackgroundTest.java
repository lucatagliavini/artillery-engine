package tests;

import graphics.Texture;
import graphics.renderer2d.ParallaxBackground;
import graphics.renderer2d.ParallaxBackground.Placement;

/** Test headless dello sfondo: copertura della vista, proporzioni e scorrimento. */
public class ParallaxBackgroundTest {

    public static void runAllTests() {
        for (int[] mSize : new int[][]{{1914, 822}, {1931, 814}, {300, 900}, {64, 64}}) {
            testCoversView(mSize[0], mSize[1]);
        }
        testScrollsWithCamera();
        System.out.println("TUTTI I TEST PARALLAXBACKGROUND PASSATI");
    }

    public static void main(String[] args) {
        runAllTests();
    }

    private static void testCoversView(int nW, int nH) {
        ParallaxBackground b = new ParallaxBackground(new Texture(nW, nH), 1280, 720, 3840, 1080);
        for (double x = -500; x <= 4500; x += 250) {
            for (double y = -500; y <= 1500; y += 250) {
                Placement p = b.placement(x, y);
                LogTest.assertTrue(p.x() <= 1e-9 && p.y() <= 1e-9
                        && p.x() + p.w() >= 1280 - 1e-9 && p.y() + p.h() >= 720 - 1e-9, "vista coperta: " + p);
                LogTest.assertTrue(Math.abs(p.w() / p.h() - (double) nW / nH) < 1e-9, "proporzioni intatte");
            }
        }
    }

    private static void testScrollsWithCamera() {
        ParallaxBackground b = new ParallaxBackground(new Texture(1914, 822), 1280, 720, 3840, 1080);
        double fMove = b.placement(640, 720).x() - b.placement(3200, 720).x();
        LogTest.assertTrue(fMove > 100 && fMove < 2560, "scorre, ma piu' lento della mappa: " + fMove);
    }
}
