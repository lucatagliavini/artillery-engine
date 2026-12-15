package core.config;

/**********************************************************************************************
 * Tipo di liquido della mappa: valori predefiniti di colori, bolle e densita'. Ogni valore si puo'
 * sostituire con la chiave water.* corrispondente (chiave vuota = valore del tipo).
 */
public enum LiquidType {
    WATER(0xB846AADC, 0xEB081E46, 0xE61E4678, 0xCCD2F0FF, 0x33A0D8FF, 0xE6BEE6FF, 0xBFDCF0FF, 0x00000000,
            1.5, 1.2, 3.0, 1.0, false, 0.0, false, 1.6, 220.0, 1.0),
    LAVA(0xF2FF8A1E, 0xFF7A1206, 0xFFB8330C, 0xFFFFE27A, 0x60FFD050, 0xFFFFA030, 0xE6FFD060, 0xD0E85A10,
            14.0, 3.0, 9.0, 0.15, true, 160.0, true, 8.0, 90.0, 0.3),
    ACID(0xC87BE03A, 0xF0185A14, 0xE63C8C1E, 0xFFE0FF8C, 0x40D8FF70, 0xE6A8F050, 0xD0E6FFA0, 0x50C8FF60,
            22.0, 1.5, 5.0, 0.8, true, 0.0, false, 1.6, 220.0, 1.0);

    final int iTop, iBottom, iBack, iCrest, iHighlight, iDrop, iBubble, iBubbleFill;
    final double fBubblesPerSecond, fBubbleMinRadius, fBubbleMaxRadius, fBubbleSpeed;
    final boolean bBubblesOnTop;
    /** Portata della luce sopra la superficie (px); 0 = non fa luce. */
    final double fLightReach;
    /** Le bolle che scoppiano lasciano una fiammella. */
    final boolean bBubbleFlames;
    /** Densita': smorzamento e velocita' delle onde, velocita' del sottofondo. */
    final double fDamping, fWaveSpeed, fAmbientSpeed;


    LiquidType(int iTop, int iBottom, int iBack, int iCrest, int iHighlight, int iDrop, int iBubble, int iBubbleFill,
               double fBubblesPerSecond, double fBubbleMinRadius, double fBubbleMaxRadius, double fBubbleSpeed,
               boolean bBubblesOnTop, double fLightReach, boolean bBubbleFlames, double fDamping, double fWaveSpeed, double fAmbientSpeed) {
        this.iTop = iTop;
        this.iBottom = iBottom;
        this.iBack = iBack;
        this.iCrest = iCrest;
        this.iHighlight = iHighlight;
        this.iDrop = iDrop;
        this.iBubble = iBubble;
        this.iBubbleFill = iBubbleFill;
        this.fBubblesPerSecond = fBubblesPerSecond;
        this.fBubbleMinRadius = fBubbleMinRadius;
        this.fBubbleMaxRadius = fBubbleMaxRadius;
        this.fBubbleSpeed = fBubbleSpeed;
        this.bBubblesOnTop = bBubblesOnTop;
        this.fLightReach = fLightReach;
        this.bBubbleFlames = bBubbleFlames;
        this.fDamping = fDamping;
        this.fWaveSpeed = fWaveSpeed;
        this.fAmbientSpeed = fAmbientSpeed;
    }
}
