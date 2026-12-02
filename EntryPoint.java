import java.util.Scanner;

import controleur.GameController;
import controleur.SetupController;
import model.Model;

/**
 * Point d'entrée — architecture MVC.
 */
public class EntryPoint {
    public static void main(String[] args) {
        Scanner sc = new Scanner(System.in);

        Model model = new SetupController().demarrerPartie(sc);
        if (model != null) {
            new GameController(model).jouer(sc);
        }

        sc.close();
    }
}
