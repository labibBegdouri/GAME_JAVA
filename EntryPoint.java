import java.awt.GraphicsEnvironment;
import java.util.Scanner;

import controleur.GameController;
import controleur.GuiGameController;
import controleur.SetupController;
import model.Model;

/**
 * Point d'entrée — architecture MVC (interface graphique par défaut, mode console avec {@code --console}).
 */
public class EntryPoint {
    public static void main(String[] args) {
        boolean forceConsole = false;
        for (String arg : args) {
            if ("--console".equalsIgnoreCase(arg)) {
                forceConsole = true;
                break;
            }
        }

        if (!forceConsole && !GraphicsEnvironment.isHeadless()) {
            GuiGameController.lancerAsync();
            return;
        }

        Scanner sc = new Scanner(System.in);
        Model model = new SetupController().demarrerPartie(sc);
        if (model != null) {
            new GameController(model).jouer(sc);
        }
        sc.close();
    }
}
