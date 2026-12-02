package vue;

public class VueSetup {

    private static final String RESET = "\u001B[0m";
    private static final String ROUGE = "\u001B[31m";
    private static final String VERT  = "\u001B[32m";

    public void afficherBienvenue() {
        System.out.println("==========================================");
        System.out.println("       BIENVENUE DANS IMAG DUNGEON        ");
        System.out.println("==========================================");
    }

    public void afficherMenuMaisons() {
        System.out.println("\n--- Choix de la Maison ---");
        System.out.println("1 : Facile    (Petite carte, 1 monstre, allie loyal)");
        System.out.println("2 : Moyenne   (Carte standard, 2 monstres)");
        System.out.println("3 : Difficile (Labyrinthe, 3 monstres puissants, trahison)");
        System.out.println("4 : Maison au choix (format conforme au guide de jeu)");
    }

    public void demanderChoixMaison() {
        System.out.println("Choisis ta maison (1, 2, 3 ou 4) :");
    }

    public void signalerChoixMaisonInvalide() {
        System.out.println("Choix invalide. Entre 1, 2, 3 ou 4.");
    }

    public void signalerSaisieInvalide() {
        System.out.println("Erreur : saisissez un entier.");
    }

    public void afficherMaisonSelectionnee(int choix) {
        switch (choix) {
            case 1:
                System.out.println("\n[Maison Facile selectionnee]");
                System.out.println("(Conseil : PV Heros: 40 | PV Monstres: 20 | Sac: 4)");
                break;
            case 2:
                System.out.println("\n[Maison Moyenne selectionnee]");
                System.out.println("(Conseil : PV Heros: 35 | PV Monstres: 30 | Sac: 3)");
                break;
            case 3:
                System.out.println("\n[Maison Difficile selectionnee]");
                System.out.println("(Conseil : PV Heros: 30 | PV Monstres: 40 | Sac: 2)");
                break;
            default:
                System.out.println("\n[Maison personnalisee selectionnee]");
                break;
        }
    }

    public void demanderCheminMaison() {
        System.out.println("--- Chemin vers ta maison (ex: ./maisons/MaisonFacile.txt) ---");
    }

    public void afficherErreurChargementCarte(String message) {
        System.out.println(ROUGE + "Erreur de chargement de la carte : " + message + RESET);
    }

    public void afficherCarteInvalideReveil() {
        System.out.println(ROUGE + "Carte invalide : aucun point de reveil (REVEIL) defini dans le fichier." + RESET);
    }

    public void afficherEnteteConfiguration() {
        System.out.println("\n--- Configuration des attributs ---");
    }

    public void demanderPvHeros() {
        System.out.println("Entrez les points de vie du heros :");
    }

    public void demanderPvMonstres() {
        System.out.println("Entrez les points de vie des monstres (communs a tous) :");
    }

    public void demanderCapaciteSac() {
        System.out.println("Entrez la capacite du sac :");
    }

    public void signalerNombreNonPositif() {
        System.out.println("Veuillez entrer un nombre strictement positif.");
    }

    public void afficherDebutAventure() {
        System.out.println(VERT + "\nConfiguration terminee. L'aventure commence !\n" + RESET);
    }
}
