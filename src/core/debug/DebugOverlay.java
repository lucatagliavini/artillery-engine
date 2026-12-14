package core.debug;

import graphics.renderer2d.Renderer2D;

import java.util.List;

/**************************************************************************
 * Overlay di debug (F3): riquadro semitrasparente in basso a sinistra,
 * disegnato in coordinate virtuali (fuori dalla camera).
 */
public class DebugOverlay {

    private static final double LINE_HEIGHT = 16.0;
    private static final double PADDING = 8.0;
    private static final double BOX_WIDTH = 330.0;
    private static final double MARGIN = 12.0;

    private boolean bVisible;


    public DebugOverlay(boolean bVisible) {
        this.bVisible = bVisible;
    }

    public void toggle() {
        this.bVisible = !this.bVisible;
    }

    public boolean isVisible() {
        return this.bVisible;
    }

    /** Disegna le righe se l'overlay e' visibile. */
    public void draw(Renderer2D mRenderer, List<String> mLines) {
        if (!this.bVisible || mLines.isEmpty()) return;
        double fBoxHeight = mLines.size() * LINE_HEIGHT + PADDING * 2;
        double fX = MARGIN;
        double fY = mRenderer.getViewport().getVirtualHeight() - MARGIN - fBoxHeight;

        mRenderer.setFillColor(0xB0000000);
        mRenderer.fillRect(fX, fY, BOX_WIDTH, fBoxHeight);
        mRenderer.setFillColor(0xFF7CFC00);
        mRenderer.setFont("Consolas", 13);
        for (int i = 0; i < mLines.size(); i++) {
            mRenderer.drawText(mLines.get(i), fX + PADDING, fY + PADDING + (i + 1) * LINE_HEIGHT - 4);
        }
    }
}
