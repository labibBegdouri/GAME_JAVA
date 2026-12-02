package vue;

import java.util.List;
import java.util.Map;

import model.Model;
import model.Model.CaseRadar;
import model.maps.Direction;
import model.maps.Porte;
import model.maps.Salle;
import model.personnages.Allie;
import model.personnages.Heros;
import model.personnages.Monstre;
import model.personnages.Personnage;
import model.sac.Arme;
import model.sac.Cle;
import model.sac.Food;
import model.sac.Item;
import model.sac.Tresor;

public class VueConsole {

    private static final String RESET = "\u001B[0m";
    private static final String ROUGE = "\u001B[31m";
    private static final String VERT  = "\u001B[32m";

    private final Model model;
    private final Heros hero;

    public VueConsole(Model model) {
        this.model = model;
        this.hero  = model.getHeros();
    }

    // Panneaux d'information

    /** Bandeau de bienvenue. */
    public void afficherBienvenue() {
        System.out.println("WELCOME TO THE IMAG DUNGEON");
    }

    /** Infos de base : salle courante, position, PV, sac. */
    public void afficherInfo(Salle salle) {
        boite(new String[]{
            "Salle : " + salle.getSalleNom(),
            "Ta position actuelle : (" + hero.getPosition().getX()
                + "," + hero.getPosition().getY() + ")",
            "PV : " + hero.getPv() + " / " + hero.getPvInit(),
            "Sac : " + hero.getSac().getFullness() + " / " + hero.getSac().getCapacity()
        });
    }

    /** Liste objets + personnages de la salle. */
    public void decrireSalle(Salle salle) {
        List<Item>       objs = salle.getObjetsParSol();
        List<Personnage> pers = salle.getPersonnages();
        String[] lignes = new String[2 + objs.size() + pers.size()];
        int i = 0;
        lignes[i++] = "Objets visibles ici :";
        for (Item obj : objs)
            lignes[i++] = "- " + obj.getNom()
                + " , taille=" + obj.getSize()
                + " pos=(" + obj.getPosition().getX() + "," + obj.getPosition().getY() + ")";
        lignes[i++] = "Personnages dans la salle :";
        for (Personnage p : pers)
            lignes[i++] = "- " + p.getNom()
                + " en (" + p.getPosition().getX() + "," + p.getPosition().getY() + ")";
        boite(lignes);
    }

    /** Contenu du sac. */
    public void afficherSac() {
        List<Item> items = hero.getSac().getSAC();
        if (items.isEmpty()) {
            System.out.println("Votre sac est vide !!");
            return;
        }
        String[] lignes = new String[1 + items.size()];
        lignes[0] = "Votre sac contient :";
        for (int i = 0; i < items.size(); i++)
            lignes[i + 1] = (i + 1) + ". " + items.get(i).toString();
        boite(lignes);
    }

    /** Liste des alliés du héros. */
    public void afficherAllies() {
        List<Allie> allies = hero.getAllieHeros();
        String[] lignes = new String[1 + allies.size()];
        lignes[0] = "Vos allies :";
        for (int i = 0; i < allies.size(); i++) {
            Allie a = allies.get(i);
            String nomArme = (a.getArme() != null) ? a.getArme().getNom() : "Aucune";
            lignes[i + 1] = (i + 1) + "- " + a.getNom()
                + "  PV:" + a.getPv() + "/" + a.getPvInit()
                + "  Arme:" + nomArme;
        }
        boite(lignes);
    }

    /** Carte ASCII de la salle. */
    public void afficherSalle(Salle salle) {
        int h  = salle.getH(), l  = salle.getL();
        int x0 = salle.getPosInit().getX(), y0 = salle.getPosInit().getY();
        String[][] grille = new String[h + 2][l + 2];

        for (int ly = 0; ly <= h + 1; ly++)
            for (int lx = 0; lx <= l + 1; lx++)
                grille[ly][lx] = (lx == 0 || lx == l+1 || ly == 0 || ly == h+1) ? "#" : ".";

        for (Porte porte : salle.getPortes()) {
            int lx = porte.getPosition().getX() - x0;
            int ly = porte.getPosition().getY() - y0;
            if (lx >= 0 && lx <= l+1 && ly >= 0 && ly <= h+1)
                grille[ly][lx] = porte.estFermee() ? ROUGE+"P"+RESET : VERT+"P"+RESET;
        }
        for (Item item : salle.getObjetsParSol()) {
            int lx = item.getPosition().getX() - x0;
            int ly = item.getPosition().getY() - y0;
            if (lx >= 1 && lx <= l && ly >= 1 && ly <= h) {
                if      (item instanceof Cle)    grille[ly][lx] = "K";
                else if (item instanceof Arme)   grille[ly][lx] = "A";
                else if (item instanceof Food)   grille[ly][lx] = "F";
                else if (item instanceof Tresor) grille[ly][lx] = "T";
                else                             grille[ly][lx] = "I";
            }
        }
        for (Personnage p : salle.getPersonnages()) {
            int lx = p.getPosition().getX() - x0;
            int ly = p.getPosition().getY() - y0;
            if (lx >= 1 && lx <= l && ly >= 1 && ly <= h)
                grille[ly][lx] = (p instanceof Monstre) ? ROUGE+"M"+RESET : VERT+"L"+RESET;
        }
        if (hero.getPosition() != null) {
            int hx = hero.getPosition().getX() - x0;
            int hy = hero.getPosition().getY() - y0;
            if (hx >= 1 && hx <= l && hy >= 1 && hy <= h)
                grille[hy][hx] = VERT+"H"+RESET;
        }

        System.out.print("  y \\ x ");
        for (int lx = 0; lx <= l+1; lx++) System.out.printf("%2d ", x0 + lx);
        System.out.println();
        for (int ly = h+1; ly >= 0; ly--) {
            System.out.printf("  %3d | ", y0 + ly);
            for (int lx = 0; lx <= l+1; lx++) System.out.print(" " + grille[ly][lx] + " ");
            System.out.println();
        }
        System.out.println("Legende : [H] Heros | [M] Monstre | [L] Allie | [P] Porte "
                         + "| [K] Cle | [A] Arme | [F] Nourriture | [T] Tresor\n");
    }

    /** Affiche l'ensemble du tableau de bord de la salle courante. */
    public void afficherEtatSalle() {
        Salle salle = model.getSalleCourante();
        afficherInfo(salle);
        decrireSalle(salle);
        afficherSalle(salle);
        afficherRadar(model.analyserRadar());

        List<Item> sousPieds = model.getObjetsSousPieds();
        afficherObjetsSousPieds(sousPieds);
        afficherMenuActions(model.aDesAllies(), !sousPieds.isEmpty());
    }

    /** Radar des quatre cases adjacentes autour du héros. */
    public void afficherRadar(Map<Direction, CaseRadar> radar) {
        System.out.println("RADAR :");
        System.out.println("HAUT : "   + formaterCaseRadar(radar.get(Direction.HAUT)));
        System.out.println("BAS : "    + formaterCaseRadar(radar.get(Direction.BAS)));
        System.out.println("DROITE : " + formaterCaseRadar(radar.get(Direction.DROITE)));
        System.out.println("GAUCHE : " + formaterCaseRadar(radar.get(Direction.GAUCHE)));
    }

    private String formaterCaseRadar(CaseRadar cr) {
        switch (cr.type()) {
            case LIBRE:            return VERT  + "LIBRE" + RESET;
            case PORTE_VERROUILLEE:return ROUGE + "Porte verrouille" + RESET;
            case PORTE_OUVERTE:    return VERT  + "Porte ouverte" + RESET;
            case MUR:              return ROUGE + "MUR" + RESET;
            case OCCUPEE:
                StringBuilder sb = new StringBuilder();
                for (String nom : cr.noms()) sb.append(nom).append(" ");
                return sb.toString();
            default: return "";
        }
    }

    /** Objets posés sous les pieds du héros. */
    public void afficherObjetsSousPieds(List<Item> objets) {
        if (objets.isEmpty()) return;
        System.out.println(VERT + "SOUS TES PIEDS :" + RESET);
        for (Item obj : objets) System.out.println(VERT + obj.toString() + RESET);
        System.out.println();
    }

    /** Menu des actions disponibles. */
    public void afficherMenuActions(boolean avecAllie, boolean objetSol) {
        System.out.println("Actions possibles :");
        System.out.println("Z/ HAUT | S/ BAS | Q/ GAUCHE | D/ DROITE");
        System.out.println("L/ Afficher Sac | K/ Manger | P/ Deposer un objet");
        if (avecAllie) System.out.println("J/ Voir tes allies");
        if (objetSol)  System.out.println("H/ Ramasser objet");
    }

    // Événements de jeu — le Controller appelle ces méthodes, PAS des println

    public void demanderAction()                    { System.out.println("Quelle action choisis-tu ?"); }
    public void signalerActionInvalide()            { System.out.println("Action invalide, recommence."); }
    public void afficherAucunAllie()                { System.out.println("Tu n'as aucun allie pour le moment."); }
    public void afficherMur()                       { System.out.println("Tu t'avances contre un mur !"); }

    // Rencontres
    public void afficherAllieRejoint(String nom)    { System.out.println(VERT + nom + " rejoint vos rangs !" + RESET); }
    public void afficherAttaqueMonstre(String nom)  { System.out.println("Attention ! " + nom + " vous attaque !"); }
    public void afficherTrahisons(List<String> noms){
        System.out.print("Vous etes trahi par : ");
        noms.forEach(n -> System.out.print(n + " "));
        System.out.println();
    }

    // Ramasser
    public void afficherRienARamasser()             { System.out.println(ROUGE + "Il n'y a rien a ramasser sur cette case." + RESET); }
    public void afficherSacPlein()                  { System.out.println(ROUGE + "Sac rempli" + RESET); }
    public void afficherObjetAjouteSac()            { System.out.println(VERT  + "Objet ajoute au Sac" + RESET); }
    public void afficherTresorRecupere()            {
        System.out.println(VERT + "Felicitation ! Tu as recupere le Tresor et maintenant tu dois chercher la sortie !" + RESET);
    }

    // Déposer
    public void afficherSacVidePourDeposer()        { System.out.println("Ton sac est vide, rien a deposer."); }
    public void demanderChoixDeposer()              { System.out.println("Choisis le numero de l'objet a deposer au sol (ou -1 pour annuler) :"); }
    public void signalerNumeroInvalide()            { System.out.println("Numero invalide."); }
    public void signalerSaisieInvalide()            { System.out.println("Saisie invalide."); }
    public void afficherImpossibleJeterDerniereArme(){ System.out.println("Impossible de jeter cette arme : c'est la seule arme qu'il te reste !"); }
    public void afficherObjetDepose(String nom)     { System.out.println("Tu as depose " + nom + " au sol."); }

    // Manger (hors combat)
    public void afficherAucuneNourriture()          { System.out.println("Tu n'as aucune nourriture dans ton sac."); }
    public void demanderChoixConsommer()            { System.out.println("Choisis le numero de l'objet a consommer (ou -1 pour annuler) :"); }
    public void signalerNumeroInvalideConsommer()   { System.out.println("Numero invalide. Choisis un indice affiche dans le sac."); }
    public void signalerPasComestible()             { System.out.println("Choisis bien qlq chose de mangeable"); }
    public void afficherConsommation(String nom, int pv) {
        System.out.println("Tu as consomme " + nom + ". Tes PV : " + pv);
    }

    // Portes
    public void afficherPorteOuverteAvecTresor()    {
        System.out.println(VERT + "Le Tresor scintille... La porte scellee s'ouvre devant toi !" + RESET);
    }
    public void afficherPorteScellee()              {
        System.out.println(ROUGE + "Cette porte est scellee par une magie ancienne. Seul le Tresor peut la deverrouiller !" + RESET);
    }
    public void afficherPorteVerrouillee()          {
        System.out.println(ROUGE + "La porte est verrouillee ! Tu n'as pas la bonne cle." + RESET);
    }
    public void afficherPorteOuverteCle(String nom) {
        System.out.println(VERT + "Porte ouverte avec succes avec la cle " + nom + " !" + RESET);
    }

    // Fin de partie
    public void afficherVictoire() {
        System.out.println(VERT + "======================================================================" + RESET);
        System.out.println(VERT + " VICTOIRE ! Tu as ouvert la porte avec le Tresor et tu t'es echappe !" + RESET);
        System.out.println(VERT + "======================================================================" + RESET);
    }
    public void afficherGameOver()                  { System.out.println(ROUGE + "GAME OVER TRY AGAIN" + RESET); }

    // Utilitaire privé

    private void boite(String[] lignes) {
        if (lignes == null || lignes.length == 0) return;
        int max = 0;
        for (String l : lignes) if (l.length() > max) max = l.length();
        int width = Math.max(1, max);
        String bord = "=".repeat(width + 8);
        System.out.println(bord);
        for (String l : lignes) System.out.printf("||  %-" + width + "s  ||\n", l);
        System.out.println(bord);
    }
}
