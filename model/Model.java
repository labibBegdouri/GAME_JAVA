package model;

import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;

import model.maps.Direction;
import model.maps.Maison;
import model.maps.Porte;
import model.maps.Salle;
import model.personnages.Allie;
import model.personnages.Heros;
import model.personnages.Monstre;
import model.personnages.Personnage;
import model.position.Position;
import model.sac.Arme;
import model.sac.Cle;
import model.sac.Food;
import model.sac.Item;
import model.sac.Sac;
import model.sac.Tresor;

/**
 * Modèle principal du jeu (couche <strong>Model</strong> du pattern MVC).
 *
 * <p>Encapsule l'état complet de la partie ({@link Heros}, {@link Maison}, {@link Salle} courante)
 * ainsi que toutes les règles métier (déplacements, portes, inventaire, rencontres, radar).
 * Aucune entrée/sortie console n'est effectuée ici.</p>
 */
public class Model {

    public enum StatutDeplacement {
        DEPLACE,
        TRAVERSE,
        PORTE_OUVERTE_CLE,
        PORTE_OUVERTE_TRESOR,
        PORTE_VERROUILLEE,
        PORTE_SCELLEE,
        MUR
    }

    public static class ResultatDeplacement {
        private StatutDeplacement statut;
        private String detail;

        public ResultatDeplacement(StatutDeplacement statut, String detail) {
            this.statut = statut;
            this.detail = detail;
        }

        public StatutDeplacement statut() {
            return statut;
        }

        public String detail() {
            return detail;
        }
    }

    public enum StatutRamassage {
        SUCCES,
        TRESOR_RECUPERE,
        RIEN_SUR_CASE,
        SAC_PLEIN
    }

    public enum StatutDepot {
        SUCCES,
        SAC_VIDE,
        INDICE_INVALIDE,
        DERNIERE_ARME
    }

    public static class ResultatDepot {
        private StatutDepot statut;
        private String nomObjet;

        public ResultatDepot(StatutDepot statut, String nomObjet) {
            this.statut = statut;
            this.nomObjet = nomObjet;
        }

        public StatutDepot statut() {
            return statut;
        }

        public String nomObjet() {
            return nomObjet;
        }
    }

    public enum StatutConsommation {
        SUCCES,
        AUCUNE_NOURRITURE,
        INDICE_INVALIDE,
        PAS_COMESTIBLE
    }

    public static class ResultatConsommation {
        private StatutConsommation statut;
        private String nomAliment;
        private int pvRestants;

        public ResultatConsommation(StatutConsommation statut, String nomAliment, int pvRestants) {
            this.statut = statut;
            this.nomAliment = nomAliment;
            this.pvRestants = pvRestants;
        }

        public StatutConsommation statut() {
            return statut;
        }

        public String nomAliment() {
            return nomAliment;
        }

        public int pvRestants() {
            return pvRestants;
        }
    }

    public enum TypeCaseRadar {
        LIBRE,
        OCCUPEE,
        PORTE_OUVERTE,
        PORTE_VERROUILLEE,
        MUR
    }

    public static class CaseRadar {
        private TypeCaseRadar type;
        private List<String> noms;

        public CaseRadar(TypeCaseRadar type, List<String> noms) {
            this.type = type;
            this.noms = noms;
        }

        public TypeCaseRadar type() {
            return type;
        }

        public List<String> noms() {
            return noms;
        }
    }

    public static class PreparationCombat {
        private Monstre monstre;
        private CombatModel combatModel;
        private List<String> nomsTraitres;

        public PreparationCombat(Monstre monstre, CombatModel combatModel, List<String> nomsTraitres) {
            this.monstre = monstre;
            this.combatModel = combatModel;
            this.nomsTraitres = nomsTraitres;
        }

        public Monstre monstre() {
            return monstre;
        }

        public CombatModel combatModel() {
            return combatModel;
        }

        public List<String> nomsTraitres() {
            return nomsTraitres;
        }
    }

     ── État du jeu ──────────────────────────────────────────────────────────

    private Heros  heros;
    private Maison maison;
    private Salle  salleCourante;

    /**
     * Crée le modèle principal à partir du héros configuré et de la maison chargée.
     *
     * @param heros  héros incarné par le joueur
     * @param maison maison explorée
     */
    public Model(Heros heros, Maison maison) {
        this.heros         = heros;
        this.maison        = maison;
        this.salleCourante = maison.getSalleReveil();
    }


    public Heros getHeros() {
        return heros;
    }

    public Maison getMaison() {
        return maison;
    }

    public Salle getSalleCourante() {
        return salleCourante;
    }

    public boolean estPartiePerdue() {
        return heros.getEstMort();
    }

    public boolean estPartieGagnee() {
        return "Sortie".equals(salleCourante.getSalleNom());
    }

    public boolean aDesAllies() {
        return !heros.getAllieHeros().isEmpty();
    }

    public boolean sacEstVide() {
        return heros.getSac().getSAC().isEmpty();
    }

    public boolean aDeLaNourriture() {
        return !heros.getFoodDuSac().isEmpty();
    }

    public List<Item> getObjetsSousPieds() {
        List<Item> sousPieds = new ArrayList<>();
        for (Item obj : salleCourante.getObjetsParSol()) {
            if (heros.getPosition().equals(obj.getPosition())) {
                sousPieds.add(obj);
            }
        }
        return sousPieds;
    }


    /**
     * Recrute tous les alliés non encore intégrés présents sur la position du héros.
     *
     * @return liste des alliés nouvellement recrutés
     */
    public List<Allie> recruterAlliesSurCase() {
        List<Allie> recrutes = new ArrayList<>();
        for (Personnage pers : new ArrayList<>(salleCourante.getPersonnages())) {
            if (pers instanceof Allie
                    && pers.getPosition().equals(heros.getPosition())
                    && !heros.getAllieHeros().contains(pers)) {
                Allie a = (Allie) pers;
                heros.addAllie(a, salleCourante);
                recrutes.add(a);
            }
        }
        return recrutes;
    }

    /**
     * Prépare un combat si un monstre occupe actuellement la même case que le héros.
     *
     * @return la préparation de combat, ou {@code null} s'il n'y a pas de monstre sur la case
     */
    public PreparationCombat preparerCombatSiMonstreSurCase() {
        for (Personnage pers : new ArrayList<>(salleCourante.getPersonnages())) {
            if (pers instanceof Monstre && pers.getPosition().equals(heros.getPosition())) {
                Monstre m = (Monstre) pers;
                int numT = 1;
                List<Allie>  vrais        = new ArrayList<>();
                List<Allie>  traitres     = new ArrayList<>();
                List<String> nomsTraitres = new ArrayList<>();

                for (Allie a : heros.getAllieHeros()) {
                    if (a.getTrahison()) {
                        a.setNom("Traitre " + numT++);
                        traitres.add(a);
                        nomsTraitres.add(a.getNom());
                    } else {
                        vrais.add(a);
                    }
                }
                heros.getAllieHeros().removeAll(traitres);

                CombatModel combatModel = new CombatModel(heros, m, traitres, vrais);
                return new PreparationCombat(m, combatModel, nomsTraitres);
            }
        }
        return null;
    }

    /**
     * Applique les conséquences de fin de combat sur la salle courante et le groupe du héros.
     *
     * @param combatModel modèle du combat qui vient de s'achever
     */
    public void terminerCombat(CombatModel combatModel) {
        combatModel.finaliser();
        if (combatModel.getMonstre().getEstMort()) {
            salleCourante.supprimerPersonnage(combatModel.getMonstre());
        }
    }


    public StatutRamassage ramasserObjet() {
        Item obj = null;
        for (Item o : salleCourante.getObjetsParSol()) {
            if (heros.getPosition().equals(o.getPosition())) {
                obj = o;
                break;
            }
        }
        if (obj == null) {
            return StatutRamassage.RIEN_SUR_CASE;
        }
        if (!heros.getSac().collect(obj)) {
            return StatutRamassage.SAC_PLEIN;
        }
        salleCourante.prendreObjet(obj);
        return (obj instanceof Tresor)
                ? StatutRamassage.TRESOR_RECUPERE
                : StatutRamassage.SUCCES;
    }

    public ResultatDepot deposerObjet(int index1Based) {
        Sac sac = heros.getSac();
        List<Item> items = sac.getSAC();
        if (items.isEmpty()) {
            return new ResultatDepot(StatutDepot.SAC_VIDE, null);
        }
        if (index1Based < 1 || index1Based > items.size()) {
            return new ResultatDepot(StatutDepot.INDICE_INVALIDE, null);
        }
        Item obj = items.get(index1Based - 1);
        if (obj instanceof Arme && heros.getArmesDuSac().size() <= 1) {
            return new ResultatDepot(StatutDepot.DERNIERE_ARME, obj.getNom());
        }
        sac.remove(obj);
        obj.setPosition(heros.getPosition().getX(), heros.getPosition().getY());
        salleCourante.deposerObjet(obj);
        return new ResultatDepot(StatutDepot.SUCCES, obj.getNom());
    }

    public ResultatConsommation consommerAliment(int index1Based) {
        if (heros.getFoodDuSac().isEmpty()) {
            return new ResultatConsommation(StatutConsommation.AUCUNE_NOURRITURE, null, heros.getPv());
        }
        List<Item> items = heros.getSac().getSAC();
        if (index1Based < 1 || index1Based > items.size()) {
            return new ResultatConsommation(StatutConsommation.INDICE_INVALIDE, null, heros.getPv());
        }
        Item obj = items.get(index1Based - 1);
        if (!(obj instanceof Food)) {
            return new ResultatConsommation(StatutConsommation.PAS_COMESTIBLE, null, heros.getPv());
        }
        Food food = (Food) obj;
        heros.consommer(food);
        return new ResultatConsommation(StatutConsommation.SUCCES, food.getNom(), heros.getPv());
    }

    public ResultatDeplacement deplacer(Direction dir) {
        int xC = heros.getPosition().getX();
        int yC = heros.getPosition().getY();
        switch (dir) {
            case HAUT:   yC++; break;
            case BAS:    yC--; break;
            case GAUCHE: xC--; break;
            case DROITE: xC++; break;
        }

        int x0 = salleCourante.getPosInit().getX(), y0 = salleCourante.getPosInit().getY();
        int l  = salleCourante.getL(),              h  = salleCourante.getH();

        if (x0 < xC && xC <= x0 + l && y0 < yC && yC <= y0 + h) {
            heros.setPosition(xC, yC);
            syncAllies();
            return new ResultatDeplacement(StatutDeplacement.DEPLACE, null);
        }

        Position cible = new Position(xC, yC);
        for (Porte porte : salleCourante.getPortes()) {
            if (!cible.equals(porte.getPosition())) continue;

            StatutDeplacement statut = StatutDeplacement.TRAVERSE;
            String detail = null;

            if (porte.estFermee()) {
                if (porte.necessiteTresor()) {
                    if (!heros.possedeTresor()) {
                        return new ResultatDeplacement(StatutDeplacement.PORTE_SCELLEE, null);
                    }
                    porte.ouvrirAvecTresor();
                    statut = StatutDeplacement.PORTE_OUVERTE_TRESOR;
                } else {
                    Cle cle = null;
                    for (Item it : heros.getSac().getSAC()) {
                        if (it instanceof Cle && porte.ouvrirPorte(((Cle) it).getCleId())) {
                            cle = (Cle) it;
                            break;
                        }
                    }
                    if (cle == null) {
                        return new ResultatDeplacement(StatutDeplacement.PORTE_VERROUILLEE, null);
                    }
                    heros.getSac().remove(cle);
                    statut = StatutDeplacement.PORTE_OUVERTE_CLE;
                    detail = cle.getNom();
                }
            }

            switch (dir) {
                case HAUT:   yC++; break;
                case BAS:    yC--; break;
                case GAUCHE: xC--; break;
                case DROITE: xC++; break;
            }
            Salle autre = porte.getAutreSalle(salleCourante);
            if (autre == null) {
                return new ResultatDeplacement(StatutDeplacement.MUR, null);
            }
            heros.setPosition(xC, yC);
            syncAllies();
            salleCourante = autre;
            return new ResultatDeplacement(statut, detail);
        }

        return new ResultatDeplacement(StatutDeplacement.MUR, null);
    }


    public Map<Direction, CaseRadar> analyserRadar() {
        int px = heros.getPosition().getX();
        int py = heros.getPosition().getY();
        Map<Direction, CaseRadar> resultat = new EnumMap<>(Direction.class);
        resultat.put(Direction.HAUT,   observerCase(new Position(px, py + 1)));
        resultat.put(Direction.BAS,    observerCase(new Position(px, py - 1)));
        resultat.put(Direction.DROITE, observerCase(new Position(px + 1, py)));
        resultat.put(Direction.GAUCHE, observerCase(new Position(px - 1, py)));
        return resultat;
    }

    private CaseRadar observerCase(Position p) {
        int x  = p.getX(), y  = p.getY();
        int x0 = salleCourante.getPosInit().getX(), y0 = salleCourante.getPosInit().getY();
        int l  = salleCourante.getL(),              h  = salleCourante.getH();

        if (x0 < x && x <= x0 + l && y0 < y && y <= y0 + h) {
            List<String> noms = new ArrayList<>();
            for (Item obj : salleCourante.getObjetsParSol()) {
                if (p.equals(obj.getPosition())) noms.add(obj.getNom());
            }
            for (Personnage pers : salleCourante.getPersonnages()) {
                if (p.equals(pers.getPosition())) noms.add(pers.getNom());
            }
            return noms.isEmpty()
                    ? new CaseRadar(TypeCaseRadar.LIBRE, noms)
                    : new CaseRadar(TypeCaseRadar.OCCUPEE, noms);
        }

        for (Porte porte : salleCourante.getPortes()) {
            if (p.equals(porte.getPosition())) {
                return porte.estFermee()
                        ? new CaseRadar(TypeCaseRadar.PORTE_VERROUILLEE, List.of())
                        : new CaseRadar(TypeCaseRadar.PORTE_OUVERTE, List.of());
            }
        }
        return new CaseRadar(TypeCaseRadar.MUR, List.of());
    }

    private void syncAllies() {
        int x = heros.getPosition().getX(), y = heros.getPosition().getY();
        for (Allie a : heros.getAllieHeros()) {
            a.setPosition(x, y);
        }
    }
}