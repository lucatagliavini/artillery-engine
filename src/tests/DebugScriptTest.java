package tests;

import core.debug.DebugScript;
import core.debug.PngWriter;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

/** Test dello script di debug (parsing, consegna a tempo) e dello scrittore PNG. */
public class DebugScriptTest {

    public static void runAllTests() throws Exception {
        testParseAndDue();
        testInvalidLinesSkipped();
        testPngWriter();
        System.out.println("TUTTI I TEST DEBUGSCRIPT PASSATI");
    }

    public static void main(String[] args) throws Exception {
        runAllTests();
    }

    private static void testParseAndDue() {
        DebugScript mScript = DebugScript.parse(List.of(
                "# commento", "", "2.0 shot dopo", "0.5 carve 100 200 30", "1.0 zoom 0.5"));
        LogTest.assertEquals(3, mScript.size(), "tre comandi");
        LogTest.assertTrue(mScript.due(0.4).isEmpty(), "nessun comando prima di 0.5 s");
        List<DebugScript.Command> mDue = mScript.due(1.0);
        LogTest.assertEquals(2, mDue.size(), "due comandi entro 1 s, in ordine di tempo");
        LogTest.assertEquals("carve", mDue.get(0).name(), "primo: carve");
        LogTest.assertEquals(List.of("100", "200", "30"), mDue.get(0).args(), "argomenti");
        LogTest.assertEquals("zoom", mDue.get(1).name(), "secondo: zoom");
        LogTest.assertTrue(mScript.due(1.5).isEmpty(), "gia' consegnati");
        LogTest.assertEquals("shot", mScript.due(5.0).get(0).name(), "ultimo: shot");
        LogTest.assertTrue(mScript.isFinished(), "script finito");
    }

    private static void testInvalidLinesSkipped() {
        DebugScript mScript = DebugScript.parse(List.of("abc shot x", "1.0", "1.0 zoom 2"));
        LogTest.assertEquals(1, mScript.size(), "righe non valide ignorate");
    }

    private static void testPngWriter() throws Exception {
        Path mFile = Files.createTempFile("shot", ".png");
        PngWriter.write(mFile, 3, 2, new int[]{0xFFFF0000, 0xFF00FF00, 0xFF0000FF, 0x80FFFFFF, 0, 0xFF123456});
        byte[] mBytes = Files.readAllBytes(mFile);
        LogTest.assertTrue(mBytes.length > 50, "file scritto");
        LogTest.assertTrue((mBytes[0] & 0xFF) == 0x89 && mBytes[1] == 'P' && mBytes[2] == 'N' && mBytes[3] == 'G', "firma PNG");
        javax.imageio.ImageIO.getReaderFormatNames();
        java.awt.image.BufferedImage mImage = javax.imageio.ImageIO.read(mFile.toFile());
        LogTest.assertEquals(3, mImage.getWidth(), "larghezza");
        LogTest.assertEquals(0xFFFF0000, mImage.getRGB(0, 0), "pixel rosso");
        LogTest.assertEquals(0xFF123456, mImage.getRGB(2, 1), "ultimo pixel");
        Files.deleteIfExists(mFile);
    }
}
