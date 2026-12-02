package controleur;

import java.util.List;
import java.util.Scanner;

import model.CombatModel;
import model.CombatModel.ActionAllie;
import model.CombatModel.ActionAttaqueHero;
import model.CombatModel.ActionEnnemi;
import model.CombatModel.ActionSoin;
import model.sac.Arme;
import model.sac.Food;
import vue.VueCombat;

/**
 * Contrôleur de combat.
 *
 * <p>Couche <strong>Controller</strong> du pattern MVC.
 * Lit les saisies via le {@link Scanner} partagé, appelle {@link CombatModel}
 * et met à jour l'affichage via {@link VueCombat}.</p>
 */
public class CombatController {

    private final CombatModel combatModel;
    private final VueCombat   vue;

    public CombatController(CombatModel combatModel) {
        this.combatModel = combatModel;
        this.vue         = new VueCombat();
    }

    // ── Lecture saisie ───────────────────────────────────────────────────────

    private int lireEntier(Scanner sc, int min, int max, int defautSiEof) {
        while (true) {
            if (!sc.hasNext()) {
                return defautSiEof;
            }
            if (sc.hasNextInt()) {
                int v = sc.nextInt();
                if (v >= min && v <= max) return v;
                vue.signalerChoixHorsBornes(min, max);
            } else {
                vue.signalerSaisieInvalide();
                sc.next();
            }
        }
    }

    // ── Point d'entrée ───────────────────────────────────────────────────────

    public void combattre(Scanner sc) {
        vue.annoncerCombat();

        while (!combatModel.estTermine()) {
            vue.afficherTour(combatModel.getAvec(), combatModel.getContre());

            // Tour du héros
            boolean actionFaite = false;
            while (!actionFaite) {
                vue.afficherMenuCombat();
                int choix = lireEntier(sc, 1, 3, -1);
                if (choix == -1) return;

                switch (choix) {
                    case 1: // Attaquer
                        vue.demanderCible(combatModel.getContre());
                        int idxCible = lireEntier(sc, 0, combatModel.getContre().size() - 1, -1);
                        if (idxCible == -1) return;

                        ActionAttaqueHero atk = combatModel.attaquerEnnemi(idxCible);
                        vue.afficherAttaqueHero(atk.cible(), atk.arme(), atk.pvRestant());
                        if (atk.vaincu()) {
                            vue.afficherEnnemiVaincu(atk.cible());
                        }
                        actionFaite = true;
                        break;

                    case 2: // Changer d'arme (ne consomme pas le tour)
                        List<Arme> armes = combatModel.getArmesDisponibles();
                        if (armes.isEmpty()) {
                            vue.afficherAucuneArme();
                            break;
                        }
                        vue.demanderArme(armes);
                        int idxArme = lireEntier(sc, -1, armes.size() - 1, -1);
                        if (idxArme != -1) {
                            String nomArme = combatModel.equiperArme(idxArme);
                            vue.afficherArmeEquipee(nomArme);
                        }
                        break;

                    case 3: // Manger
                        List<Food> foods = combatModel.getNourrituresDisponibles();
                        if (foods.isEmpty()) {
                            vue.afficherAucuneNourriture();
                            break;
                        }
                        vue.demanderNourriture(foods);
                        int idxFood = lireEntier(sc, -1, foods.size() - 1, -1);
                        if (idxFood != -1) {
                            ActionSoin soin = combatModel.manger(idxFood);
                            vue.afficherConsommation(soin.aliment(), soin.pvRestant());
                            actionFaite = true;
                        }
                        break;
                }
            }

            if (combatModel.ennemisElimines()) break;

            // Tour des alliés loyaux
            for (ActionAllie a : combatModel.executerTourAllies()) {
                vue.afficherAttaqueAllie(a.allie(), a.cible());
                if (a.cibleMorte()) {
                    vue.afficherMortAllie(a.cible());
                }
            }

            if (combatModel.ennemisElimines()) break;

            // Tour des ennemis
            for (ActionEnnemi e : combatModel.executerTourEnnemis()) {
                vue.afficherAttaqueEnnemi(e.ennemi(), e.cible(), e.pvRestant());
                if (e.cibleTombee()) {
                    vue.afficherPersonnageTombe(e.cible());
                }
            }
        }

        if (combatModel.heroEstVivant()) {
            vue.afficherVictoire();
        }
    }
}
