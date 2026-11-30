package model;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Random;

import model.personnages.Allie;
import model.personnages.Heros;
import model.personnages.Monstre;
import model.personnages.Personnage;
import model.sac.Arme;
import model.sac.Food;

/**
 * Modèle de combat : encapsule l'état et les règles métier d'un affrontement
 * au tour par tour, sans aucune dépendance à l'I/O console.
 */
public class CombatModel {

    public record ActionAttaqueHero(String cible, String arme, int pvRestant, boolean vaincu) {}
    public record ActionSoin(String aliment, int pvRestant) {}
    public record ActionAllie(String allie, String cible, boolean cibleMorte) {}
    public record ActionEnnemi(String ennemi, String cible, int pvRestant, boolean cibleTombee) {}

    private final Heros            hero;
    private final Monstre          monstre;
    private final List<Allie>      allies;
    private final List<Personnage> avec;
    private final List<Personnage> contre;
    private final Random           rng;
    private       Arme             armeCourante;

    /**
     * Initialise un combat entre le héros/ses alliés loyaux et le monstre/traîtres.
     *
     * @param hero          héros joueur
     * @param monstre       monstre affronté
     * @param alliesTraitre alliés traîtres combattant contre le héros
     * @param allies        alliés loyaux combattant avec le héros
     */
    public CombatModel(Heros hero, Monstre monstre,
                       List<Allie> alliesTraitre, List<Allie> allies) {
        this.hero    = hero;
        this.monstre = monstre;
        this.allies  = new ArrayList<>(allies);
        this.avec    = new ArrayList<>(allies);
        this.avec.add(hero);
        this.contre  = new ArrayList<>(alliesTraitre);
        this.contre.add(monstre);
        this.rng     = new Random();

        List<Arme> armesSac = hero.getArmesDuSac();
        this.armeCourante = !armesSac.isEmpty() ? armesSac.get(0) : null;
    }

    // ── État du combat ───────────────────────────────────────────────────────

    public boolean estTermine() {
        return hero.getEstMort() || contre.isEmpty();
    }

    public boolean heroEstVivant() {
        return !hero.getEstMort();
    }

    public boolean ennemisElimines() {
        return contre.isEmpty();
    }

    public List<Personnage> getAvec() {
        return Collections.unmodifiableList(avec);
    }

    public List<Personnage> getContre() {
        return Collections.unmodifiableList(contre);
    }

    public List<Arme> getArmesDisponibles() {
        return hero.getArmesDuSac();
    }

    public List<Food> getNourrituresDisponibles() {
        return hero.getFoodDuSac();
    }

    // ── Actions du héros ─────────────────────────────────────────────────────

    public ActionAttaqueHero attaquerEnnemi(int indexCible) {
        Personnage victime = contre.get(indexCible);
        hero.attaquer(victime, armeCourante);
        String nomArme = (armeCourante != null) ? armeCourante.getNom() : null;
        boolean vaincu = victime.getEstMort();
        if (vaincu) {
            contre.remove(victime);
        }
        return new ActionAttaqueHero(victime.getNom(), nomArme, victime.getPv(), vaincu);
    }

    public String equiperArme(int indexArme) {
        List<Arme> armes = hero.getArmesDuSac();
        armeCourante = armes.get(indexArme);
        return armeCourante.getNom();
    }

    public ActionSoin manger(int indexFood) {
        List<Food> foods = hero.getFoodDuSac();
        Food food = foods.get(indexFood);
        hero.consommer(food);
        return new ActionSoin(food.getNom(), hero.getPv());
    }

    // ── Tours autonomes ──────────────────────────────────────────────────────

    public List<ActionAllie> executerTourAllies() {
        List<ActionAllie> actions = new ArrayList<>();
        for (Allie allie : allies) {
            if (allie.getEstMort() || contre.isEmpty()) continue;
            Personnage cible = contre.get(rng.nextInt(contre.size()));
            allie.attaquer(cible, allie.getArme());
            boolean morte = cible.getEstMort();
            if (morte) {
                contre.remove(cible);
            }
            actions.add(new ActionAllie(allie.getNom(), cible.getNom(), morte));
        }
        return actions;
    }

    public List<ActionEnnemi> executerTourEnnemis() {
        List<ActionEnnemi> actions = new ArrayList<>();
        for (Personnage ennemi : contre) {
            if (ennemi.getEstMort() || avec.isEmpty()) continue;
            Personnage cible = avec.get(rng.nextInt(avec.size()));
            Arme armeAttaque = (ennemi instanceof Monstre)
                    ? ((Monstre) ennemi).getArme()
                    : ((Allie)   ennemi).getArme();
            ennemi.attaquer(cible, armeAttaque);
            boolean tombee = cible.getEstMort();
            if (tombee) {
                avec.remove(cible);
            }
            actions.add(new ActionEnnemi(ennemi.getNom(), cible.getNom(), cible.getPv(), tombee));
            if (tombee && cible == hero) break;
        }
        return actions;
    }

    public void finaliser() {
        if (!hero.getEstMort()) {
            hero.getAllieHeros().removeIf(Personnage::getEstMort);
        }
    }

    public Monstre getMonstre() {
        return monstre;
    }
}
