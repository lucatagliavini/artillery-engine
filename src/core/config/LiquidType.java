package core.config;

/**********************************************************************************************
 * Tipo di liquido della mappa: valori predefiniti di colori e bolle. Ogni valore si puo'
 * sostituire con la chiave water.* corrispondente (chiave vuota = valore del tipo).
 */
public enum LiquidType {
    WATER(0xB846AADC, 0xEB081E46, 0xE61E4678, 0xCCD2F0FF, 0x33A0D8FF, 0xE6BEE6FF, 0xBFDCF0FF, 0x00000000,
            1.5, 1.2, 3.0, 1.0, false, 0.0),
    LAVA(0xF2FF8A1E, 0xFF7A1206, 0xFFB8330C, 0xFFFFE27A, 0x60FFD050, 0xFFFFA030, 0xE6FFD060, 0xD0E85A10,
            14.0, 3.0, 9.0, 0.35, true, 160.0),
    ACID(0xC87BE03A, 0xF0185A14, 0xE63C8C1E, 0xFFE0FF8C, 0x40D8FF70, 0xE6A8F050, 0xD0E6FFA0, 0x50C8FF60,
            22.0, 1.5, 5.0, 0.8, true, 0.0);

    final int iTop, iBottom, iBack, iCrest, iHighlight, iDrop, iBubble, iBubbleFill;
    final double fBubblesPerSecond, fBubbleMinRadius, fBubbleMaxRadius, fBubbleSpeed;
    final boolean bBubblesOnTop;
    /** Portata della luce sopra la superficie (px); 0 = non fa luce. */
    final double fLightReach;


    LiquidType(int iTop, int iBottom, int iBack, int iCrest, int iHighlight, int iDrop, int iBubble, int iBubbleFill,
               double fBubblesPerSecond, double fBubbleMinRadius, double fBubbleMaxRadius, double fBubbleSpeed,
               boolean bBubblesOnTop, double fLightReach) {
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
    }
}
