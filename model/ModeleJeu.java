import java.util.ArrayList;
import java.util.List;

import MAPS.*;
import SAC.*;
import Personnages.*;
import Position.Position;

class Observateur {
    //Labib 
}

public class ModeleJeu {
    private Maison maison;
    private Heros heros;
    private Combat combat;
    private List<Observateur> observateurs;
    private boolean partieTerminee;
    private boolean victoire;
    private Event dernierEvent;
    private Salle salleCourante;

    public ModeleJeu(){
        this.observateurs = new ArrayList<Observateur>();
        this.partieTerminee = false;
        this.victoire = false;
    }

    public Maison getMaison(){
        return maison;
    }

    public Heros getHeros(){
        return heros;
    }

    public Combat getCombat(){
        return combat;
    }

    public void setCombat(Combat combat){
        this.combat = combat;
    }

    public Event getDernierEvent(){
        return dernierEvent;
    }

    public void setPartieTerminee(boolean etat){
        this.partieTerminee = etat;
    }

    public void setVictoire(boolean etat){
        this.victoire = etat;
    }

    public Salle getSalleCourante(){
        return this.salleCourante;
    }

    public List<Observateur> getObservateurs(){
        return this.observateurs;
    }

    public void ajouterObservateur(Observateur obs){
        this.observateurs.add(obs);
    }

    public void retirerObservateur(Observateur obs){
        this.observateurs.remove(obs);
    }

    public void initialiserPartie(String carte, int pvH, int pvM, int capSac){
        LecteurMaison lecteur = new LecteurMaison();
        this.maison = lecteur.chargerDepuisFichier(carte);
        this.heros = new Heros(pvH, capSac);
        Monstre.setPvCommuns(pvM);
        this.salleCourante = maison.getSalleReveil();
    }

    /**
     * Place les alliés du héros à la position actuelle de celui-ci.
     * 
     * @param heros héros concerné
     */
    private void setPositionAllie() {
        int xCible = heros.getPosition().getX();
        int yCible = heros.getPosition().getY();
        for (Allie a : heros.getAllieHeros()) {
            a.setPosition(xCible, yCible);
        }
    }

    public Salle deplacement(Direction dir) {
        int xCible = heros.getPosition().getX();
        int yCible = heros.getPosition().getY();

        switch (dir) {
            case HAUT:
                yCible++;
                break;
            case BAS:
                yCible--;
                break;
            case GAUCHE:
                xCible--;
                break;
            case DROITE:
                xCible++;
                break;
        }

        int x0 = salleCourante.getPosInit().getX();
        int y0 = salleCourante.getPosInit().getY();
        int l = salleCourante.getL();
        int h = salleCourante.getH();

        if (x0 < xCible && xCible <= x0 + l && y0 < yCible && yCible <= y0 + h) {
            heros.setPosition(xCible, yCible);
            setPositionAllie();
            return salleCourante;
        }

        // Verification de passage par une porte
        Position posCible = new Position(xCible, yCible);
        for (Porte porte : salleCourante.getPortes()) {
            if (posCible.equals(porte.getPosition())) {
                if (porte.estFermee()) {
                    if (porte.necessiteTresor()) {
                        if (heros.possedeTresor()) {
                            porte.ouvrirAvecTresor();
                            dernierEvent = Event.sortieOuverte;
                        } else {
                            dernierEvent = Event.porteFermee;
                            return salleCourante;
                        }
                    } else {
                        Cle cleTrouvee = null;
                        for (Item obj : heros.getSac().getSAC()) {
                            if (obj instanceof Cle) {
                                Cle c = (Cle) obj;
                                if (porte.ouvrirPorte(c.getCleId())) {
                                    cleTrouvee = c;
                                    break;
                                }
                            }
                        }

                        if (cleTrouvee == null) {
                            dernierEvent = Event.porteFermee;
                            return salleCourante;
                        }
                        dernierEvent = Event.porteOuverte;
                        heros.getSac().remove(cleTrouvee);
                    }
                }

                switch (dir) {
                    case HAUT:
                        yCible++;
                        break;
                    case BAS:
                        yCible--;
                        break;
                    case GAUCHE:
                        xCible--;
                        break;
                    case DROITE:
                        xCible++;
                        break;
                }
                heros.setPosition(xCible, yCible);
                setPositionAllie();
                return porte.getAutreSalle(salleCourante);
            }
        }
        dernierEvent = Event.mur;
        return salleCourante;
    }

    /**
     * Ramasse l’objet situé sous le héros si le sac peut le contenir.
     */
    public void ramasser() {
        List<Item> objSalle = salleCourante.getObjetsParSol();
        Item objCible = null;

        for (Item obj : objSalle) {
            if (heros.getPosition().equals(obj.getPosition())) {
                objCible = obj;
                break;
            }
        }

        if (objCible != null) {
            if (heros.getSac().collect(objCible)) {
                salleCourante.prendreObjet(objCible);
                if (objCible instanceof Tresor) {
                    dernierEvent = Event.tresorTrouve ;
                }
                dernierEvent = Event.objetAjoute;
            } else {
                dernierEvent = Event.sacPlein;
            }
        } else {
            dernierEvent = Event.caseVide;
        }
    }

    /**
     * Permet au heros de choisir et deposer un objet de son sac dans la salle.
     */
    public void deposer(int indexSac) {
        Sac sac = heros.getSac();
        List<Item> items = sac.getSAC();
        if (items.isEmpty()) {
            dernierEvent = Event.sacVide;
            return;
        }

        if (indexSac == -1) {
            return;
        }

        if (indexSac < 1 || indexSac > items.size()) {
            dernierEvent = Event.saisiInvalide;
            return;
        }

        Item obj = items.get(indexSac - 1);

        if (obj instanceof Arme && heros.getArmesDuSac().size() <= 1) {
            dernierEvent = Event.seuleArme;
            return;
        }

        sac.remove(obj);
        obj.setPosition(heros.getPosition().getX(), heros.getPosition().getY());
        salleCourante.deposerObjet(obj);
        dernierEvent = Event.objetDepose;
    }

    /**
     * Permet au héros de choisir et consommer un aliment de son sac.
     */
    public void manger(int indexFood) {
        Sac sac = heros.getSac();
        List<Food> consommables = heros.getFoodDuSac();
        if (consommables.isEmpty()) {
            dernierEvent = Event.pasFood;
            return;
        }
        if (indexFood == -1) {
            return;
        }
        List<Item> items = sac.getSAC();
        if (indexFood < 1 || indexFood > items.size()) {
            dernierEvent = Event.saisiInvalide;
            return;
        }
        Item obj = sac.getSAC().get(indexFood - 1);
        if (obj instanceof Food) {
            Food f = (Food) obj;
            heros.consommer(f);
            dernierEvent = Event.foodConsomme;
            return;            
        } else {
            dernierEvent = Event.saisiInvalide;
        }
        
    }

    public boolean estCombat(){
        return !this.combat.estTermine();
    }

    public boolean estPartieTerminee(){
        return this.partieTerminee;
    }

    public boolean estVictoire(){
        return this.victoire;
    }

    public Combat getCombatActif(){
        return this.combat;
    }

    public void informer(){
        for (Observateur obs: observateurs){
            obs.miseAjour();
        }
    }
}
