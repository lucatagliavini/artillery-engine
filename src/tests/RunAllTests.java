package tests;

/** Esegue tutti i test manuali del progetto (headless). */
public class RunAllTests {

    public static void main(String[] args) throws Exception {
        MathUtilsTest.runAllTests();
        LogTest.runAllTests();
        ConfigTest.runAllTests();
        CharacterConfigTest.runAllTests();
        ViewportTest.runAllTests();
        PerlinNoiseTest.runAllTests();
        TerrainMaskTest.runAllTests();
        TerrainQueryTest.runAllTests();
        TerrainGeneratorTest.runAllTests();
        TerrainRendererTest.runAllTests();
        TerrainTileTest.runAllTests();
        MotionSystemTest.runAllTests();
        TerrainCollisionTest.runAllTests();
        WalkerTest.runAllTests();
        PhysicsEventsTest.runAllTests();
        WaterSystemTest.runAllTests();
        BodiesTest.runAllTests();
        ExplosionSystemTest.runAllTests();
        CharacterSystemTest.runAllTests();
        LimbInertiaTest.runAllTests();
        SpawnPlannerTest.runAllTests();
        SquadsTest.runAllTests();
        TurnFlowTest.runAllTests();
        WeaponCatalogTest.runAllTests();
        TeamArsenalTest.runAllTests();
        WeaponInputTest.runAllTests();
        DirectBehaviorTest.runAllTests();
        WeaponSystemTest.runAllTests();
        ThrownBehaviorTest.runAllTests();
        AirStrikeTest.runAllTests();
        WeaponSpritesTest.runAllTests();
        GazeTest.runAllTests();
        BlastsTest.runAllTests();
        SpriteCutterTest.runAllTests();
        PartSheetTest.runAllTests();
        AnimationTest.runAllTests();
        AnimationReaderTest.runAllTests();
        AnimationLibraryTest.runAllTests();
        PoseIdentityTest.runAllTests();
        RiseLayoutTest.runAllTests();
        RiseRulesTest.runAllTests();
        RiseOnMapsTest.runAllTests();
        PuppetTest.runAllTests();
        CharacterRenderTest.runAllTests();
        CameraControllerTest.runAllTests();
        ParallaxBackgroundTest.runAllTests();
        DebugScriptTest.runAllTests();
        WaterSurfaceTest.runAllTests();
        ParticleSystemTest.runAllTests();
        ParticleSpritesTest.runAllTests();
        SmolderTest.runAllTests();
        HitEffectsTest.runAllTests();
        LightMapTest.runAllTests();
        LightSourcesTest.runAllTests();
        UiDrawTest.runAllTests();
        DamageNumbersTest.runAllTests();
        DamageRulesTest.runAllTests();
        FigureHitTest.runAllTests();
        DamageSystemTest.runAllTests();
        FramePacerTest.runAllTests();
        GravesTest.runAllTests();
        CameraShakeTest.runAllTests();
        ClimateDefTest.runAllTests();
        AmbientFieldTest.runAllTests();
        ClimateSpritesTest.runAllTests();
        GameActionTest.runAllTests();
        MouseInputTest.runAllTests();
        Renderer2DTest.runAllTests();
        ecs.EcsTest.runAllTests();
        System.out.println("=== TUTTI I TEST PASSATI ===");
    }
}
