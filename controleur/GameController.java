package controleur;

import java.util.List;
import java.util.Scanner;

import model.Model;
import model.Model.PreparationCombat;
import model.Model.ResultatConsommation;
import model.Model.ResultatDeplacement;
import model.Model.ResultatDepot;
import model.Model.StatutRamassage;
import model.maps.Direction;
import model.personnages.Allie;
import vue.VueConsole;

/**
 * Contrôleur principal de l'aventure.
 *
 * <p>Couche <strong>Controller</strong> du pattern MVC.
 * Lit les saisies via le {@link Scanner} partagé, appelle les opérations métier de {@link Model},
 * puis met à jour l'affichage via {@link VueConsole}.</p>
 */
public class GameController {

    private static final List<String> OPTIONS = List.of(
            "L", "K", "J", "H", "P", "Z", "D", "S", "Q");

    private final Model      model;
    private final VueConsole vue;

    public GameController(Model model) {
        this.model = model;
        this.vue   = new VueConsole(model);
    }

    // ── Boucle principale ────────────────────────────────────────────────────

    /**
     * Exécute la boucle principale jusqu'à la victoire, la défaite ou la fin du flux d'entrée.
     *
     * @param sc scanner unique partagé avec les autres contrôleurs
     */
    public void jouer(Scanner sc) {
        while (!model.estPartiePerdue()) {

            // Rencontres sur la case du héros
            for (Allie allie : model.recruterAlliesSurCase()) {
                vue.afficherAllieRejoint(allie.getNom());
            }

            PreparationCombat prep;
            while ((prep = model.preparerCombatSiMonstreSurCase()) != null) {
                vue.afficherAttaqueMonstre(prep.monstre().getNom());
                if (!prep.nomsTraitres().isEmpty()) {
                    vue.afficherTrahisons(prep.nomsTraitres());
                }

                new CombatController(prep.combatModel()).combattre(sc);
                model.terminerCombat(prep.combatModel());

                if (model.estPartiePerdue()) break;
            }

            if (model.estPartiePerdue()) {
                vue.afficherGameOver();
                break;
            }

            if (model.estPartieGagnee()) {
                vue.afficherVictoire();
                break;
            }

            // Affichage de la vue courante
            vue.afficherEtatSalle();

            // Lecture de l'action utilisateur
            String choix = lireAction(sc);
            if (choix == null) {
                return;
            }

            // Exécution
            switch (choix) {
                case "L": vue.afficherSac();                  break;
                case "K": gererManger(sc);                    break;
                case "H": gererRamasser();                    break;
                case "P": gererDeposer(sc);                   break;
                case "J": gererAfficherAllies();              break;
                case "Z": gererDeplacement(Direction.HAUT);   break;
                case "S": gererDeplacement(Direction.BAS);    break;
                case "Q": gererDeplacement(Direction.GAUCHE); break;
                case "D": gererDeplacement(Direction.DROITE); break;
            }
        }
    }

    // ── Gestion des actions ──────────────────────────────────────────────────

    private String lireAction(Scanner sc) {
        while (true) {
            vue.demanderAction();
            if (!sc.hasNext()) {
                return null;
            }
            String choix = sc.next().trim().toUpperCase();
            if (OPTIONS.contains(choix)) {
                return choix;
            }
            vue.signalerActionInvalide();
        }
    }

    private void gererAfficherAllies() {
        if (!model.aDesAllies()) {
            vue.afficherAucunAllie();
        } else {
            vue.afficherAllies();
        }
    }

    private void gererRamasser() {
        StatutRamassage statut = model.ramasserObjet();
        switch (statut) {
            case RIEN_SUR_CASE:
                vue.afficherRienARamasser();
                break;
            case SAC_PLEIN:
                vue.afficherSacPlein();
                break;
            case TRESOR_RECUPERE:
                vue.afficherTresorRecupere();
                vue.afficherObjetAjouteSac();
                break;
            case SUCCES:
                vue.afficherObjetAjouteSac();
                break;
        }
    }

    private void gererDeposer(Scanner sc) {
        if (model.sacEstVide()) {
            vue.afficherSacVidePourDeposer();
            return;
        }

        vue.afficherSac();
        vue.demanderChoixDeposer();

        if (!sc.hasNext()) return;
        if (!sc.hasNextInt()) {
            vue.signalerSaisieInvalide();
            sc.next();
            return;
        }
        int choix = sc.nextInt();
        if (choix == -1) return;

        ResultatDepot res = model.deposerObjet(choix);
        switch (res.statut()) {
            case SAC_VIDE:         vue.afficherSacVidePourDeposer();         break;
            case INDICE_INVALIDE:  vue.signalerNumeroInvalide();            break;
            case DERNIERE_ARME:    vue.afficherImpossibleJeterDerniereArme(); break;
            case SUCCES:           vue.afficherObjetDepose(res.nomObjet()); break;
        }
    }

    private void gererManger(Scanner sc) {
        if (!model.aDeLaNourriture()) {
            vue.afficherAucuneNourriture();
            return;
        }
        while (true) {
            vue.afficherSac();
            vue.demanderChoixConsommer();
            if (!sc.hasNext()) return;
            if (!sc.hasNextInt()) {
                vue.signalerSaisieInvalide();
                sc.next();
                continue;
            }
            int choix = sc.nextInt();
            if (choix == -1) return;

            ResultatConsommation res = model.consommerAliment(choix);
            switch (res.statut()) {
                case AUCUNE_NOURRITURE:
                    vue.afficherAucuneNourriture();
                    return;
                case INDICE_INVALIDE:
                    vue.signalerNumeroInvalideConsommer();
                    break;
                case PAS_COMESTIBLE:
                    vue.signalerPasComestible();
                    break;
                case SUCCES:
                    vue.afficherConsommation(res.nomAliment(), res.pvRestants());
                    return;
            }
        }
    }

    private void gererDeplacement(Direction dir) {
        ResultatDeplacement res = model.deplacer(dir);
        switch (res.statut()) {
            case PORTE_OUVERTE_TRESOR: vue.afficherPorteOuverteAvecTresor();  break;
            case PORTE_SCELLEE:        vue.afficherPorteScellee();            break;
            case PORTE_OUVERTE_CLE:    vue.afficherPorteOuverteCle(res.detail()); break;
            case PORTE_VERROUILLEE:    vue.afficherPorteVerrouillee();        break;
            case MUR:                  vue.afficherMur();                     break;
            case DEPLACE:
            case TRAVERSE:             break;
        }
    }
}
