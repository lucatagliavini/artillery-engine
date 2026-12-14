import core.GameContainer;
import javafx.application.Application;

public class Main {

    /** Lanciamo l'applicazione. */
    public static void main(String[] args) {
        try {
            GameContainer mGameContainer = new GameContainer();
            Application.launch(GameContainer.class, args);
        }
        catch (Exception e) {
            e.printStackTrace();
        }
    }
}