package Vue;

import Controle.ControleurConsole;
import Modele.Personnages.*;
import Modele.SAC.*;
import Modele.MAPS.*;
import Modele.Position.*;

import java.util.*;


public class VueConsole  implements Observateur{
    private ControleurConsole controleur;
    private Modele.ModeleJeu modele;
    public static final String RESET = "\u001B[0m";
    public static final String ROUGE = "\u001B[31m";
    public static final String VERT  = "\u001B[32m";
    

    private Scanner scanner;
    private  boolean ok;
    public VueConsole(){
        this.scanner=new Scanner(System.in);
        this.ok=false;
    }
    public void miseAjour(){
        afficher()//???
    }


    
public void afficherMenuConfiguration(){

        System.out.println("==========================================");
        System.out.println("       BIENVENUE DANS IMAG DUNGEON        ");
        System.out.println("==========================================");


    
        while (!ok){
            System.out.println("\n--- Choix de la Maison ---");
            System.out.println("1 : Facile    (Petite carte, 1 monstre, allie loyal)");
            System.out.println("2 : Moyenne   (Carte standard, 2 monstres)");
            System.out.println("3 : Difficile (Labyrinthe, 3 monstres puissants, trahison)");
            System.out.println("4 : Maison au choix ( elle doit vérifier la fourni dans le guide de jeu )");
            ok=controleur.interpreter(scanner.nextLine());
        }
        ok=false;
            
        while (!ok){
            System.out.println("\n--- Configuration des attributs ---");
            System.out.println("\n Entrez les points de vie du héros :");
            ok=controleur.interpreter(scanner.nextLine());

        }

        ok=false;

        while(!ok){
            System.out.println("\nEntrez les points de vie des monstres (communs à tous) :");
            ok=controleur.interpreter(scanner.nextLine());

        }

        ok=false;

        while(!ok){
            System.out.println("Entrez la capacité du sac :");
            ok=controleur.interpreter(scanner.nextLine());

        }

        ok=false;

        while(!ok){
            System.out.println("Entrez la capacité du sac :");
            ok=controleur.interpreter(scanner.nextLine());

        }


        System.out.println("\nConfiguration terminée. L'aventure commence !\n");

    }
    


// public void decrireSalle(salle : Salle){

// }

/**
* Affiche la carte de la salle et sa légende.
* @param salle salle concernée
*/
public void afficherSalle(Heros hero,Salle salle){
        int h = salle.getH();
        int l = salle.getL();
        int x0 = salle.getPosInit().getX();
        int y0 = salle.getPosInit().getY();

        String[][] grille = new String[h + 2][l + 2];
        
        for (int ly = 0; ly <= h + 1; ly++) {
            for (int lx = 0; lx <= l + 1; lx++) {
                boolean estMur = (lx == 0 || lx == l + 1 || ly == 0 || ly == h + 1);
                grille[ly][lx] = estMur ? "#" : ".";
            }
        }

        for (Porte porte : salle.getPortes()) {
            int lx = porte.getPosition().getX() - x0;
            int ly = porte.getPosition().getY() - y0;
            if (lx >= 0 && lx <= l + 1 && ly >= 0 && ly <= h + 1) {
                grille[ly][lx] = porte.estFermee() ? (ROUGE + "P" + RESET) : (VERT + "P" + RESET);
            }
        }

        for (Item item : salle.getObjetsParSol()) {
            int lx = item.getPosition().getX() - x0;
            int ly = item.getPosition().getY() - y0;
            if (lx >= 1 && lx <= l && ly >= 1 && ly <= h) {
                if (item instanceof Cle) {
                    grille[ly][lx] = "K";
                } else if (item instanceof Arme) {
                    grille[ly][lx] = "A";
                } else if (item instanceof Food) {
                    grille[ly][lx] = "F";
                } else if (item instanceof Tresor) {
                    grille[ly][lx] = "T";
                } else {
                    grille[ly][lx] = "I";
                }
            }
        }

        for (Personnage pers : salle.getPersonnages()) {
            int lx = pers.getPosition().getX() - x0;
            int ly = pers.getPosition().getY() - y0;
            if (lx >= 1 && lx <= l && ly >= 1 && ly <= h) {
                if (pers instanceof Monstre) {
                    grille[ly][lx] = ROUGE + "M" + RESET;
                } else if (pers instanceof Allie) {
                    grille[ly][lx] = VERT + "L" + RESET;
                }
            }
        }

        if (hero != null && hero.getPosition() != null) {
            int hx = hero.getPosition().getX() - x0;
            int hy = hero.getPosition().getY() - y0;
            if (hx >= 1 && hx <= l && hy >= 1 && hy <= h) {
                grille[hy][hx] = VERT + "H" + RESET;
            }
        }
        System.out.print("  y \\ x ");
        for (int lx = 0; lx <= l + 1; lx++) {
            System.out.printf("%2d ", x0 + lx);
        }
        System.out.println();
        for (int ly = h + 1; ly >= 0; ly--) {
            System.out.printf("  %3d | ", y0 + ly);
            for (int lx = 0; lx <= l + 1; lx++) {
                System.out.print(" " + grille[ly][lx] + " ");
            }
            System.out.println();
        }
        System.out.println("Legende : [H] Heros | [M] Monstre | [L] Allie | [P] Porte | [K] Cle | [A] Arme | [F] Nourriture | [T] Tresor\n");    }

// public void afficherRadar(modele : ModeleJeu) {

// }


/**
     * Affiche les points de vie et l’arme des alliés du héros.
*/

public void afficherAllies(Heros hero) {
        List<Allie> allies = hero.getAllieHeros();
        String[] info = new String[1 + allies.size()];
        int i = 0;
        info[i] = "Vos allies";
        i++;
        for (Allie allie: allies){
            info[i] = i + "- " + allie.getNom() + ", PV: " + allie.getPv() + " / " + allie.getPvInit()
            + ", Arme: " + allie.getArme().getNom();
            i++;
        }
        afficherBoiteEgale(info);
}

/**
 * Annonce le début du combat.
 */
private void lancerCombat() {
    System.out.println("Un combat commence : " + VERT + "Equipe HERO" + RESET + " VS " + ROUGE + "Equipe ENNEMIS" + RESET);
}

private String choixScanner(){
    while (!ok){

        System.out.println("1 : Attaquer");
        System.out.println("2 : Changer d'arme");
        System.out.println("3 : Manger et recuperer des PV");
        ok=controleur.interpreter(scanner.nextLine());
    }
    ok=false;
}
public void afficherCombat(Combat combat) {
    lancerCombat();
    choixScanner();

    ok=false;
    switch (modele.getEvent()){
        case 1:
            afficherCombatAttaquer(combat.getContre());
        case 2:
            afficherChoixDArme(combat.getContre());
            
        case 3:
            afficherCombatManger();
    }
    
}

private void afficherChoixDArme(List<Personnage> contre){

        List<Arme> armes = this.hero.getArmesDuSac();
        if (armes.isEmpty()) {
            System.out.println("Aucune arme disponible.");
            return null;
        }
        System.out.println("Choisis une arme (ou entre -1 pour annuler) :");
        for (int i = 0; i < armes.size(); i++) {
            Arme arme = armes.get(i);
            System.out.println(i + " : " + arme.getNom() + " (Degats : " + arme.getDegat() + ")");
        }
        int index = lireEntier(scanner, "Arme :", -1, armes.size() - 1);
        return (index == -1) ? null : armes.get(index);

        
}

private void    afficherCombatAttaquer(List<Personnage> conre){

        while (!ok){
            System.out.println("Choisis ta cible :");
            for (int i = 0; i < contre.size(); i++) {
                Personnage p = contre.get(i);
                System.out.println(i + " : " + p.getNom() + " (PV : " + p.getPv() + ")");
            }
            ok=controleur.interpreter(scanner.nextLine());
        }
}

// public void afficherActionsExploration(heros : Heros, salle : Salle) : void
// public void afficherActionsCombat() : void
// public void afficherMessage(msg : String) : void
// public void afficherFinPartie(victoire : boolean) : void
// }


  /**
     * Affiche les lignes fournies dans une boîte encadrée.
     * @param lignes lignes à afficher
     */
    private void afficherBoiteEgale(String[] lignes){
        int longueurMax = 0;
        for (String ligne : lignes){
            if (ligne.length()>longueurMax){
                longueurMax = ligne.length();
            }
        }

        int largeurInterieure = longueurMax + 4;
        String bordure = "=".repeat(largeurInterieure + 4);
        System.out.println(bordure);
        for (String ligne : lignes) {
            System.out.printf("||  %-" + longueurMax + "s  ||\n", ligne);
        }
        System.out.println(bordure);

    }

    /**
     * Affiche les informations de la salle et du héros.
     * @param salle salle concernée
     */
    public void afficherInfo(Heros hero, Salle salle){
        String [] info = new String[4];
        info[0] = "Salle : " + salle.getSalleNom();
        info[1] = "Ta position actuelle : " + "(" + hero.getPosition().getX()
        + "," + hero.getPosition().getY() + ")";
        info[2] = "PV : " + hero.getPv() + " / " + hero.getPvInit();
        info[3] = "Sac : "+ hero.getSac().getFullness() + " / " + hero.getSac().getCapacity();
        afficherBoiteEgale(info);
    }
    
    /**
     * Affiche les objets et les personnages présents dans la salle.
     * @param salle salle concernée
     */
    public void decrireSalle(Salle salle){
        List<Item> objects = salle.getObjetsParSol();
        List<Personnage> personnages = salle.getPersonnages();
        String [] description = new String[2 + objects.size() + personnages.size()];
        int i = 0;
        description[i] = "Objets visibles ici :";
        i++;
        for (Item obj : objects) {
            description[i] = "-" + obj.getNom() + " , sa taille = " + obj.getSize() + ", sa pos = ("
                    + obj.getPosition().getX() + "," + obj.getPosition().getY() + ")";
                    i++;
        }

        description[i] = "Personnages dans la salle :";
        i++;
        for (Personnage pers : personnages) {
            description[i] = "- " + pers.getNom() + " se trouve a (" + pers.getPosition().getX() + ","
                    + pers.getPosition().getY() + ")";
            i++;
        }
        afficherBoiteEgale(description);
    }

    /**
     * Affiche le contenu du sac du héros.
     */
    public void afficherSac(Sac sac) {
        List<Item> items = sac.getSAC();
        if (!items.isEmpty()) {
            int i = 0;
            String[] sacInfo = new String[1 + items.size()];
            sacInfo[i] = "Votre sac contient :";
            i++;
            for (Item obj : items) {
                sacInfo[i] = i + "." + obj.toString();
                i++;
            }
            afficherBoiteEgale(sacInfo);
        } else {
            System.out.println("Votre sac est vide !!");
        }
    }




    public void afficherMessage(ModelError error){}


        /**
     * Décrit le contenu de la position observée dans la salle.
     * 
     * @param salleCourante salle actuellement occupée
     * @param p             position observée
     * @return une description de la position observée : son contenu, {@code LIBRE},
     *         une porte ou un mur.
     */
    private  String radar(Salle salleCourante, Position p) {
        int x = p.getX();
        int y = p.getY();

        int x0 = salleCourante.getPosInit().getX();
        int y0 = salleCourante.getPosInit().getY();
        int l = salleCourante.getL();
        int h = salleCourante.getH();

        if (x0 < x && (x <= x0 + l) && y0 < y && (y <= y0 + h)) /* la position est au sein de la salle */ {
            String contenu = "";
           for (Item obj : salleCourante.getObjetsParSol()) {
                if (p.equals(obj.getPosition())) {
                    contenu += obj.getNom() + " ";
                }
            }
            for (Personnage pers : salleCourante.getPersonnages()) {
                if (p.equals(pers.getPosition())) {
                    contenu += pers.getNom() + " ";
                } 
            }
            if (contenu.isEmpty()) {
                return VERT + "LIBRE" + RESET;
            }
            return contenu;
        } else {
            for (Porte porte : salleCourante.getPortes()) {
                if (p.equals(porte.getPosition())) {
                    if (porte.estFermee()) {
                        return ROUGE + "Porte verrouille" + RESET;
                    }
                    return VERT + "Porte ouverte" + RESET;
                }
            }
            return ROUGE + "MUR" + RESET;
        }
    }


    public afficherRadar(Salle salleCourante, Heros heros){

        System.out.println("RADAR :");
        int haut = heros.getPosition().getY() + 1;
        int bas = heros.getPosition().getY() - 1;
        int droite = heros.getPosition().getX() + 1;
        int gauche = heros.getPosition().getX() - 1;
        
        System.out.println("HAUT : " + radar(salleCourante, new Position(heros.getPosition().getX(), haut)));
        System.out.println("BAS : " + radar(salleCourante, new Position(heros.getPosition().getX(), bas)));
        System.out.println("DROITE : " + radar(salleCourante, new Position(droite, heros.getPosition().getY())));
        System.out.println("GAUCHE : " + radar(salleCourante, new Position(gauche, heros.getPosition().getY())));
    }

}
