package animation;

/** File di animazione non valido: il messaggio dice quale, dove e perche'. */
public class AnimationException extends Exception {

    public AnimationException(String mMessage) {
        super(mMessage);
    }
}
