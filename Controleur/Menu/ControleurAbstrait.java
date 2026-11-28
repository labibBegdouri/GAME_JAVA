package Menu;
import Modele.ModeleJeu;

public abstract class ControleurAbstrait {
    ModeleJeu modele;

    public ControleurAbstrait(ModeleJeu modele ){
        this.modele=modele;
    }
    public void  demarrePartie(){
        modele.initialiserPartie()
    }
}
