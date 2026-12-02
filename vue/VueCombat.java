package vue;

import java.util.List;

import model.personnages.Personnage;
import model.sac.Arme;
import model.sac.Food;
public class VueCombat {

    private static final String RESET = "\u001B[0m";
    private static final String ROUGE = "\u001B[31m";
    private static final String VERT  = "\u001B[32m";

    // Affichages structurels

    /** Annonce le début du combat. */
    public void annoncerCombat() {
        System.out.println("Un combat commence : "
            + VERT + "Equipe HERO" + RESET
            + " VS "
            + ROUGE + "Equipe ENNEMIS" + RESET);
    }

    /** Affiche l'état des deux équipes en début de tour. */
    public void afficherTour(List<Personnage> avec, List<Personnage> contre) {
        System.out.println(VERT + "Equipe HERO" + RESET);
        boite(lignesEquipe(avec));
        System.out.println(ROUGE + "Equipe MONSTRE" + RESET);
        boite(lignesEquipe(contre));
    }

    private String[] lignesEquipe(List<Personnage> equipe) {
        String[] l = new String[equipe.size()];
        for (int i = 0; i < equipe.size(); i++) {
            Personnage p = equipe.get(i);
            l[i] = i + "- " + p.getNom() + "  PV:" + p.getPv() + "/" + p.getPvInit();
        }
        return l;
    }

    // Prompts de saisie (affiche, le Controller lit)

    public void afficherMenuCombat() {
        System.out.println("1 : Attaquer");
        System.out.println("2 : Changer d'arme");
        System.out.println("3 : Manger et recuperer des PV");
        System.out.println("Ton action :");
    }

    public void demanderCible(List<Personnage> contre) {
        System.out.println("Choisis ta cible :");
        for (int i = 0; i < contre.size(); i++)
            System.out.println(i + " : " + contre.get(i).getNom()
                + " (PV : " + contre.get(i).getPv() + ")");
        System.out.println("Cible :");
    }

    public void demanderArme(List<Arme> armes) {
        System.out.println("Choisis une arme (ou -1 pour annuler) :");
        for (int i = 0; i < armes.size(); i++)
            System.out.println(i + " : " + armes.get(i).getNom()
                + " (Degats : " + armes.get(i).getDegat() + ")");
        System.out.println("Arme :");
    }

    public void demanderNourriture(List<Food> foods) {
        System.out.println("Choisis ce que tu veux consommer (ou -1 pour annuler) :");
        for (int i = 0; i < foods.size(); i++)
            System.out.println(i + " : " + foods.get(i).getNom()
                + " (Soin : +" + foods.get(i).getBonus() + " PV)");
        System.out.println("Choix :");
    }

    public void signalerSaisieInvalide()  { System.out.println("Saisie invalide, entre un nombre entier."); }
    public void signalerChoixHorsBornes(int min, int max) {
        System.out.println("Choix invalide. Entre une valeur entre " + min + " et " + max + ".");
    }

    // Événements de combat

    public void afficherAucuneArme()                 { System.out.println("Aucune arme disponible."); }
    public void afficherAucuneNourriture()           { System.out.println("Tu n'as aucune nourriture dans ton sac !"); }

    public void afficherArmeEquipee(String nom)      { System.out.println("Tu t'equipes de : " + nom); }

    public void afficherAttaqueHero(String cible, String arme, int pvRestant) {
        String nomArme = (arme != null) ? arme : "mains nues";
        System.out.println("Tu as attaque " + cible + " avec " + nomArme + " ! PV restant : " + pvRestant);
    }
    public void afficherEnnemiVaincu(String nom)     { System.out.println(nom + " est vaincu !"); }

    public void afficherAttaqueAllie(String allie, String cible) {
        System.out.println("Ton allie " + allie + " a attaque " + cible);
    }
    public void afficherMortAllie(String nom)        { System.out.println(nom + " est mort !"); }

    public void afficherAttaqueEnnemi(String ennemi, String cible, int pv) {
        System.out.println(ennemi + " a attaque " + cible + " (PV : " + pv + ")");
    }
    public void afficherPersonnageTombe(String nom)  { System.out.println(nom + " est tombe au combat !"); }

    public void afficherConsommation(String nom, int pv) {
        System.out.println("Tu as consomme " + nom + ". Tes PV : " + pv);
    }

    public void afficherVictoire()                   { System.out.println(VERT + "Victoire !" + RESET); }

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
