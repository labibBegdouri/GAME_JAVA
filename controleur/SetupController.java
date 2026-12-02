package controleur;

import java.util.Scanner;

import model.Model;
import model.maps.LecteurMaison;
import model.maps.Maison;
import model.personnages.Allie;
import model.personnages.Heros;
import model.personnages.Monstre;
import model.sac.Arme;
import vue.VueSetup;

/**
 * Contrôleur d'initialisation de la partie.
 *
 * <p>Couche <strong>Controller</strong> du pattern MVC.
 * Lit les saisies de configuration, délègue tout affichage à {@link VueSetup},
 * puis instancie et retourne le {@link Model}.</p>
 */
public class SetupController {

    private final VueSetup vue;

    public SetupController() {
        this.vue = new VueSetup();
    }

    // ── Lecture saisie ───────────────────────────────────────────────────────

    private int demanderEntierPositif(Scanner sc, Runnable prompt) {
        while (true) {
            prompt.run();
            if (!sc.hasNext()) {
                return -1;
            }
            if (sc.hasNextInt()) {
                int v = sc.nextInt();
                if (v > 0) {
                    return v;
                }
                vue.signalerNombreNonPositif();
            } else {
                vue.signalerSaisieInvalide();
                sc.next();
            }
        }
    }

    private String choisirCheminCarte(Scanner sc) {
        vue.afficherMenuMaisons();

        int choixMaison = 0;
        while (choixMaison < 1 || choixMaison > 4) {
            vue.demanderChoixMaison();
            if (!sc.hasNext()) {
                return null;
            }
            if (sc.hasNextInt()) {
                choixMaison = sc.nextInt();
                if (choixMaison < 1 || choixMaison > 4) {
                    vue.signalerChoixMaisonInvalide();
                }
            } else {
                vue.signalerSaisieInvalide();
                sc.next();
            }
        }

        vue.afficherMaisonSelectionnee(choixMaison);
        switch (choixMaison) {
            case 1:  return "./maisons/MaisonFacile.txt";
            case 2:  return "./maisons/MaisonMoyenne.txt";
            case 3:  return "./maisons/MaisonDifficile.txt";
            default:
                vue.demanderCheminMaison();
                if (!sc.hasNext()) {
                    return null;
                }
                return sc.next().trim();
        }
    }

    // ── Point d'entrée ───────────────────────────────────────────────────────

    /**
     * Configure la partie et retourne le {@link Model} prêt à jouer,
     * ou {@code null} si l'entrée est interrompue (EOF).
     *
     * @param sc scanner unique partagé par l'application
     * @return le {@link Model} configuré, ou {@code null} en cas d'EOF
     */
    public Model demarrerPartie(Scanner sc) {
        vue.afficherBienvenue();

        while (true) {
            String cheminCarte = choisirCheminCarte(sc);
            if (cheminCarte == null) {
                return null;
            }

            vue.afficherEnteteConfiguration();
            int pvHeros = demanderEntierPositif(sc, vue::demanderPvHeros);
            if (pvHeros < 0) return null;

            int pvMonstres = demanderEntierPositif(sc, vue::demanderPvMonstres);
            if (pvMonstres < 0) return null;

            int cap = demanderEntierPositif(sc, vue::demanderCapaciteSac);
            if (cap < 0) return null;

            Monstre.resetCompteur();
            Allie.resetCompteur();
            Monstre.setPvCommuns(pvMonstres);

            try {
                Maison maison = new LecteurMaison().chargerDepuisFichier(cheminCarte);
                if (maison.getSalleReveil() == null || maison.getPosReveil() == null) {
                    vue.afficherCarteInvalideReveil();
                    continue;
                }

                Heros heros = new Heros(pvHeros, cap);
                heros.getSac().collect(new Arme("Dague rouillee", 0, 3));
                heros.setPosition(maison.getPosReveil().getX(), maison.getPosReveil().getY());

                vue.afficherDebutAventure();
                return new Model(heros, maison);
            } catch (RuntimeException e) {
                vue.afficherErreurChargementCarte(e.getMessage());
            }
        }
    }
}
