package game.character;

/**********************************************************************************************
 * Cio' che un personaggio deve fare in uno step, da chiunque arrivi: giocatore, script o AI.
 * @param walk -1 sinistra, 0 fermo, 1 destra
 * @param jump salta
 * @param crouch sta abbassato (vince su walk e jump)
 * @param aimX punto mirato, in coordinate mondo (NaN = mira invariata)
 * @param aimY come aimX
 */
public record CharacterCommand(int walk, boolean jump, boolean crouch, double aimX, double aimY) {

    public static final CharacterCommand NONE = new CharacterCommand(0, false, false, Double.NaN, Double.NaN);

    public CharacterCommand withJump(boolean bJump) {
        return new CharacterCommand(this.walk, bJump, this.crouch, this.aimX, this.aimY);
    }
}
