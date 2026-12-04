package controleur;

import java.awt.event.KeyEvent;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.Set;
import javax.swing.SwingUtilities;
import javax.swing.Timer;

import model.CombatModel;
import model.CombatModel.ActionAllie;
import model.CombatModel.ActionAttaqueHero;
import model.CombatModel.ActionEnnemi;
import model.CombatModel.ActionSoin;
import model.Model;
import model.Model.PreparationCombat;
import model.Model.ResultatConsommation;
import model.Model.ResultatDeplacement;
import model.Model.ResultatDepot;
import model.Model.StatutRamassage;
import model.maps.Direction;
import model.maps.LecteurMaison;
import model.maps.Maison;
import model.maps.Porte;
import model.maps.Salle;
import model.personnages.Allie;
import model.personnages.Heros;
import model.personnages.Monstre;
import model.personnages.Personnage;
import model.position.Position;
import model.sac.Arme;
import model.sac.Food;
import model.sac.Item;
import vue.FenetreJeu;
import vue.FenetreJeu.Ecran;
import vue.FenetreJeu.ModeSac;
import vue.PanneauCombat.EtatCombatUI;
import vue.ThemeDungeon;

/**
 * Contrôleur principal temps réel de l'interface graphique 2D (couche <strong>Controller</strong> MVC).
 * Gère les déplacements fluides 60 FPS dans toutes les directions sur toute la surface de la salle,
 * les interactions clavier/souris et l'enchaînement animé des combats.
 */
public class GuiGameController {

    private static final float HERO_RADIUS     = 0.22f;
    private static final float MOVE_SPEED      = 3.45f; // cases/sec
    private static final long  KEY_DEBOUNCE_NS = 35_000_000L; // anti-rebond auto-repeat X11

    private static final int ACT_UP    = 1;
    private static final int ACT_DOWN  = 2;
    private static final int ACT_LEFT  = 3;
    private static final int ACT_RIGHT = 4;

    private final FenetreJeu fenetre;
    private final Timer loopTimer;

    private Model model;
    private ModeSac modeSac = ModeSac.NORMAL;

    // État physique 2D fluide
    private float heroX, heroY;
    private float velX, velY;
    private float camX, camY;
    private boolean heroMirror = false;
    private float walkPhase = 0f;
    private Arme heroWeapon;

    private boolean mouseWalkActive = false;
    private float mouseTargetX, mouseTargetY;

    private int lastGridX = Integer.MIN_VALUE;
    private int lastGridY = Integer.MIN_VALUE;
    private long lastTickNs = System.nanoTime();
    private long doorToastCooldownMs = 0L;
    private long doorCrossCooldownMs = 0L;

    private final List<float[]> allyPositions = new ArrayList<>();
    private final List<Boolean> allyMirrors = new ArrayList<>();

    // Clavier temps réel
    private final Set<Integer> activeMoves = new HashSet<>();
    private final Map<Integer, Long> pendingMoveReleases = new HashMap<>();
    private final Set<Integer> heldDiscreteKeys = new HashSet<>();
    private final Map<Integer, Long> pendingDiscreteReleases = new HashMap<>();

    // Combat
    private CombatModel combatActif;

    public GuiGameController() {
        this.fenetre = new FenetreJeu();
        this.loopTimer = new Timer(16, e -> tick());
        wireEvents();
    }

    public void lancer() {
        fenetre.afficherEcran(Ecran.SETUP);
        fenetre.setVisible(true);
    }

    private void wireEvents() {
        fenetre.getPanneauSetup().setSetupListener(this::demarrerPartie);

        fenetre.setFocusLostListener(this::clearAllHeldKeys);

        fenetre.getPanneauExplore().setMouseWalkListener((active, tx, ty) -> {
            mouseWalkActive = active;
            mouseTargetX = tx;
            mouseTargetY = ty;
        });

        fenetre.setExplorationListener(new FenetreJeu.ExplorationListener() {
            @Override
            public void onActionLettre(char touche) {
                traiterActionExploration(touche);
            }

            @Override
            public void onChoixSac(int index1Based) {
                traiterChoixSac(index1Based);
            }

            @Override
            public void onAnnulerModeSac() {
                modeSac = ModeSac.NORMAL;
                fenetre.rafraichirExploration(model, modeSac);
            }

            @Override
            public void onNouvellePartie() {
                revenirSetup();
            }
        });

        fenetre.getPanneauCombat().setCombatActionListener(new vue.PanneauCombat.CombatActionListener() {
            @Override
            public void onChoisirMenu(int choix) {
                traiterMenuCombat(choix);
            }

            @Override
            public void onChoisirOption(int index) {
                traiterOptionCombat(index);
            }

            @Override
            public void onAnnulerSousMenu() {
                if (combatActif != null && !fenetre.getPanneauCombat().isAnimating()
                        && fenetre.getPanneauCombat().getEtatUI() != EtatCombatUI.TERMINE) {
                    fenetre.getPanneauCombat().setEtatUI(EtatCombatUI.MENU);
                }
            }

            @Override
            public void onTerminerCombat() {
                finaliserCombatCourant();
            }
        });

        fenetre.setKeyHandler(this::handleGlobalKey);
    }

    private void clearAllHeldKeys() {
        activeMoves.clear();
        pendingMoveReleases.clear();
        heldDiscreteKeys.clear();
        pendingDiscreteReleases.clear();
        mouseWalkActive = false;
    }

    private int mapMovementAction(KeyEvent e, char lettre) {
        if (lettre == 'Z' || e.getKeyCode() == KeyEvent.VK_UP)    return ACT_UP;
        if (lettre == 'S' || e.getKeyCode() == KeyEvent.VK_DOWN)  return ACT_DOWN;
        if (lettre == 'Q' || e.getKeyCode() == KeyEvent.VK_LEFT)  return ACT_LEFT;
        if (lettre == 'D' || e.getKeyCode() == KeyEvent.VK_RIGHT) return ACT_RIGHT;
        return 0;
    }

    private boolean handleGlobalKey(KeyEvent e, char lettre, int chiffre) {
        long now = System.nanoTime();
        flushExpiredReleases(now);

        int id = e.getID();
        int kc = e.getKeyCode();

        if (id == KeyEvent.KEY_RELEASED) {
            int act = mapMovementAction(e, lettre);
            if (act != 0) pendingMoveReleases.put(act, now);
            pendingDiscreteReleases.put(kc, now);
            return false;
        }

        if (fenetre.getEcranCourant() == Ecran.EXPLORATION) {
            int act = mapMovementAction(e, lettre);
            if (act != 0) {
                pendingMoveReleases.remove(act);
                activeMoves.add(act);
                if (modeSac != ModeSac.NORMAL) {
                    modeSac = ModeSac.NORMAL;
                    fenetre.rafraichirExploration(model, modeSac);
                }
                return true;
            }
        }

        pendingDiscreteReleases.remove(kc);
        if (heldDiscreteKeys.contains(kc)) return true;
        heldDiscreteKeys.add(kc);

        return switch (fenetre.getEcranCourant()) {
            case SETUP -> {
                if (chiffre >= 1 && chiffre <= 4) {
                    fenetre.getPanneauSetup().selectionnerMaison(chiffre);
                    yield true;
                }
                if (kc == KeyEvent.VK_ENTER) {
                    fenetre.getPanneauSetup().soumettre();
                    yield true;
                }
                yield false;
            }
            case EXPLORATION -> {
                if (kc == KeyEvent.VK_ESCAPE && modeSac != ModeSac.NORMAL) {
                    modeSac = ModeSac.NORMAL;
                    fenetre.ajouterLog("Action annulee.", ThemeDungeon.TEXT_MUTED);
                    fenetre.rafraichirExploration(model, modeSac);
                    yield true;
                }
                if (modeSac != ModeSac.NORMAL && chiffre >= 1 && chiffre <= 9) {
                    traiterChoixSac(chiffre);
                    yield true;
                }
                if (lettre != '\0') {
                    yield traiterActionExploration(lettre);
                }
                yield false;
            }
            case COMBAT -> {
                if (combatActif == null || fenetre.getPanneauCombat().isAnimating()) yield false;
                EtatCombatUI etat = fenetre.getPanneauCombat().getEtatUI();
                if (etat == EtatCombatUI.TERMINE) {
                    if (kc == KeyEvent.VK_ENTER || kc == KeyEvent.VK_SPACE) {
                        finaliserCombatCourant();
                        yield true;
                    }
                    yield false;
                }
                if (kc == KeyEvent.VK_ESCAPE && etat != EtatCombatUI.MENU) {
                    fenetre.getPanneauCombat().setEtatUI(EtatCombatUI.MENU);
                    yield true;
                }
                if (etat == EtatCombatUI.MENU && chiffre >= 1 && chiffre <= 3) {
                    traiterMenuCombat(chiffre);
                    yield true;
                }
                if (etat != EtatCombatUI.MENU && etat != EtatCombatUI.ANIMATION && chiffre >= 0 && chiffre <= 9) {
                    traiterOptionCombat(chiffre);
                    yield true;
                }
                yield false;
            }
            case FIN -> {
                if (kc == KeyEvent.VK_ENTER) {
                    revenirSetup();
                    yield true;
                }
                yield false;
            }
        };
    }

    private void revenirSetup() {
        loopTimer.stop();
        fenetre.getPanneauCombat().stopTimers();
        clearAllHeldKeys();
        model = null;
        combatActif = null;
        modeSac = ModeSac.NORMAL;
        fenetre.afficherEcran(Ecran.SETUP);
    }

    private void demarrerPartie(String cheminCarte, int pvHeros, int pvMonstres, int cap) {
        if (pvHeros <= 0 || pvMonstres <= 0 || cap <= 0) {
            fenetre.getPanneauSetup().afficherErreur("Veuillez entrer des valeurs strictement positives.");
            return;
        }
        if (cheminCarte == null || cheminCarte.isEmpty()) {
            fenetre.getPanneauSetup().afficherErreur("Veuillez indiquer le chemin vers une carte.");
            return;
        }

        Monstre.resetCompteur();
        Allie.resetCompteur();
        Monstre.setPvCommuns(pvMonstres);

        try {
            Maison maison = new LecteurMaison().chargerDepuisFichier(cheminCarte);
            if (maison.getSalleReveil() == null || maison.getPosReveil() == null) {
                fenetre.getPanneauSetup().afficherErreur(
                        "Carte invalide : aucun point de reveil (REVEIL) defini dans le fichier.");
                return;
            }

            Heros heros = new Heros(pvHeros, cap);
            Arme dagueInit = new Arme("Dague rouillee", 0, 3);
            heros.getSac().collect(dagueInit);
            heros.setPosition(maison.getPosReveil().getX(), maison.getPosReveil().getY());

            this.model = new Model(heros, maison);
            this.modeSac = ModeSac.NORMAL;
            this.combatActif = null;
            this.heroWeapon = dagueInit;
            this.allyPositions.clear();
            this.allyMirrors.clear();
            clearAllHeldKeys();

            this.heroX = heros.getPosition().getX() + 0.5f;
            this.heroY = heros.getPosition().getY() + 0.5f;
            this.velX = 0f;
            this.velY = 0f;
            this.camX = heroX;
            this.camY = heroY;
            this.lastGridX = heros.getPosition().getX();
            this.lastGridY = heros.getPosition().getY();

            fenetre.viderJournal();
            fenetre.ajouterLog("WELCOME TO THE IMAG DUNGEON !", ThemeDungeon.ACCENT_GOLD);
            fenetre.ajouterLog("Deplacement fluide : Z/S/Q/D, Fleches ou Maintenir Clic Souris",
                    ThemeDungeon.TEXT_MUTED);
            fenetre.ajouterLog("Actions : H ramasser | K manger | P deposer | L sac | J allies",
                    ThemeDungeon.TEXT_MUTED);

            fenetre.afficherEcran(Ecran.EXPLORATION);
            verifierRencontresEtEtat();
            if (fenetre.getEcranCourant() == Ecran.EXPLORATION) {
                lastTickNs = System.nanoTime();
                pushExploreState(0.016f, false);
                loopTimer.start();
            }
        } catch (RuntimeException ex) {
            fenetre.getPanneauSetup().afficherErreur("Erreur de chargement de la carte : " + ex.getMessage());
        }
    }

    private void flushExpiredReleases(long nowNs) {
        Iterator<Map.Entry<Integer, Long>> itM = pendingMoveReleases.entrySet().iterator();
        while (itM.hasNext()) {
            Map.Entry<Integer, Long> entry = itM.next();
            if (nowNs - entry.getValue() >= KEY_DEBOUNCE_NS) {
                activeMoves.remove(entry.getKey());
                itM.remove();
            }
        }
        Iterator<Map.Entry<Integer, Long>> itD = pendingDiscreteReleases.entrySet().iterator();
        while (itD.hasNext()) {
            Map.Entry<Integer, Long> entry = itD.next();
            if (nowNs - entry.getValue() >= KEY_DEBOUNCE_NS) {
                heldDiscreteKeys.remove(entry.getKey());
                itD.remove();
            }
        }
    }

    private void tick() {
        long now = System.nanoTime();
        flushExpiredReleases(now);

        float dt = (now - lastTickNs) / 1_000_000_000.0f;
        lastTickNs = now;
        if (dt <= 0f || dt > 0.06f) dt = 0.016f;

        if (model == null || fenetre.getEcranCourant() != Ecran.EXPLORATION) {
            return;
        }

        // Direction désirée : clavier (Z/S/Q/D + diagonales) ou souris maintenue
        float dirX = (activeMoves.contains(ACT_RIGHT) ? 1f : 0f) - (activeMoves.contains(ACT_LEFT) ? 1f : 0f);
        float dirY = (activeMoves.contains(ACT_UP)    ? 1f : 0f) - (activeMoves.contains(ACT_DOWN) ? 1f : 0f);

        if (dirX == 0f && dirY == 0f && mouseWalkActive) {
            float mdx = mouseTargetX - heroX;
            float mdy = mouseTargetY - heroY;
            float md = (float) Math.sqrt(mdx * mdx + mdy * mdy);
            if (md > 0.14f) {
                dirX = mdx / md;
                dirY = mdy / md;
            }
        } else if (dirX != 0f || dirY != 0f) {
            float len = (float) Math.sqrt(dirX * dirX + dirY * dirY);
            dirX /= len;
            dirY /= len;
        }

        // Lissage fluide de la vitesse (accélération + arrêt souple)
        float targetVx = dirX * MOVE_SPEED;
        float targetVy = dirY * MOVE_SPEED;
        float accelBlend = 1.0f - (float) Math.exp(-18.0 * dt);
        velX += (targetVx - velX) * accelBlend;
        velY += (targetVy - velY) * accelBlend;

        boolean moving = (velX * velX + velY * velY) > 0.04f;
        if (moving) {
            if (velX < -0.20f) heroMirror = true;
            else if (velX > 0.20f) heroMirror = false;
            float speed = (float) Math.sqrt(velX * velX + velY * velY);
            walkPhase += dt * (speed * 3.5f);
            moveAndCollide(velX * dt, velY * dt);
        }

        // Caméra fluide qui suit le héros en douceur
        float camBlend = 1.0f - (float) Math.exp(-7.5 * dt);
        camX += (heroX - camX) * camBlend;
        camY += (heroY - camY) * camBlend;

        updateAllySmoothFollow(dt);
        pushExploreState(dt, moving);
    }

    private void updateAllySmoothFollow(float dt) {
        List<Allie> allies = model.getHeros().getAllieHeros();
        while (allyPositions.size() < allies.size()) {
            float off = (allyPositions.size() + 1) * 0.55f;
            allyPositions.add(new float[]{heroX - (heroMirror ? -off : off), heroY - 0.1f});
            allyMirrors.add(heroMirror);
        }
        while (allyPositions.size() > allies.size()) {
            allyPositions.remove(allyPositions.size() - 1);
            allyMirrors.remove(allyMirrors.size() - 1);
        }

        float blend = 1.0f - (float) Math.exp(-7.0 * dt);
        Salle s = model.getSalleCourante();
        float minX = s.getPosInit().getX() + 1.18f;
        float maxX = s.getPosInit().getX() + s.getL() + 0.82f;
        float minY = s.getPosInit().getY() + 1.18f;
        float maxY = s.getPosInit().getY() + s.getH() + 0.82f;

        for (int i = 0; i < allyPositions.size(); i++) {
            float leadX = (i == 0) ? heroX : allyPositions.get(i - 1)[0];
            float leadY = (i == 0) ? heroY : allyPositions.get(i - 1)[1];
            float[] pos = allyPositions.get(i);
            float dx = pos[0] - leadX;
            float dy = pos[1] - leadY;
            float d = (float) Math.sqrt(dx * dx + dy * dy);
            float desired = 0.64f;
            if (d > desired + 0.04f) {
                float tx = leadX + (dx / d) * desired;
                float ty = leadY + (dy / d) * desired;
                float stepX = (tx - pos[0]) * blend;
                float stepY = (ty - pos[1]) * blend;
                if (stepX < -0.004f) allyMirrors.set(i, true);
                else if (stepX > 0.004f) allyMirrors.set(i, false);
                pos[0] = clamp(pos[0] + stepX, minX, maxX);
                pos[1] = clamp(pos[1] + stepY, minY, maxY);
            } else {
                allyMirrors.set(i, heroX < pos[0]);
            }
        }
    }

    private void pushExploreState(float dt, boolean moving) {
        if (model == null) return;
        // S'assurer que l'arme tenue reste valide si le joueur en a déposé une
        List<Arme> armes = model.getHeros().getArmesDuSac();
        if (heroWeapon == null || !armes.contains(heroWeapon)) {
            heroWeapon = !armes.isEmpty() ? armes.get(0) : null;
        }
        fenetre.getPanneauExplore().updateSceneState(
                model,
                heroX, heroY,
                camX, camY,
                heroMirror, moving, walkPhase,
                heroWeapon,
                allyPositions,
                allyMirrors,
                dt);
    }

    private void moveAndCollide(float dx, float dy) {
        Salle salle = model.getSalleCourante();
        int x0 = salle.getPosInit().getX();
        int y0 = salle.getPosInit().getY();
        int l  = salle.getL();
        int h  = salle.getH();

        float minWallX = x0 + 1.0f + HERO_RADIUS;
        float maxWallX = x0 + l + 1.0f - HERO_RADIUS;
        float minWallY = y0 + 1.0f + HERO_RADIUS;
        float maxWallY = y0 + h + 1.0f - HERO_RADIUS;

        // 1. Axe X + détection porte Ouest / Est
        float candX = heroX + dx;
        if (candX < minWallX) {
            int rowY = clamp((int) Math.floor(heroY), y0 + 1, y0 + h);
            Porte p = findPorteAt(salle, x0, rowY);
            if (p != null && Math.abs(heroY - (rowY + 0.5f)) < 0.46f) {
                if (candX <= x0 + 1.12f) {
                    if (tenterPorte(p, Direction.GAUCHE, x0 + 1, rowY)) return;
                    candX = x0 + 1.14f;
                    velX = 0f;
                }
            } else {
                candX = minWallX;
                velX = 0f;
            }
        } else if (candX > maxWallX) {
            int rowY = clamp((int) Math.floor(heroY), y0 + 1, y0 + h);
            Porte p = findPorteAt(salle, x0 + l + 1, rowY);
            if (p != null && Math.abs(heroY - (rowY + 0.5f)) < 0.46f) {
                if (candX >= x0 + l + 0.88f) {
                    if (tenterPorte(p, Direction.DROITE, x0 + l, rowY)) return;
                    candX = x0 + l + 0.86f;
                    velX = 0f;
                }
            } else {
                candX = maxWallX;
                velX = 0f;
            }
        }
        heroX = candX;

        // 2. Axe Y + détection porte Sud / Nord
        float candY = heroY + dy;
        if (candY < minWallY) {
            int colX = clamp((int) Math.floor(heroX), x0 + 1, x0 + l);
            Porte p = findPorteAt(salle, colX, y0);
            if (p != null && Math.abs(heroX - (colX + 0.5f)) < 0.46f) {
                if (candY <= y0 + 1.12f) {
                    if (tenterPorte(p, Direction.BAS, colX, y0 + 1)) return;
                    candY = y0 + 1.14f;
                    velY = 0f;
                }
            } else {
                candY = minWallY;
                velY = 0f;
            }
        } else if (candY > maxWallY) {
            int colX = clamp((int) Math.floor(heroX), x0 + 1, x0 + l);
            Porte p = findPorteAt(salle, colX, y0 + h + 1);
            if (p != null && Math.abs(heroX - (colX + 0.5f)) < 0.46f) {
                if (candY >= y0 + h + 0.88f) {
                    if (tenterPorte(p, Direction.HAUT, colX, y0 + h)) return;
                    candY = y0 + h + 0.86f;
                    velY = 0f;
                }
            } else {
                candY = maxWallY;
                velY = 0f;
            }
        }
        heroY = candY;

        int gx = clamp((int) Math.floor(heroX), x0 + 1, x0 + l);
        int gy = clamp((int) Math.floor(heroY), y0 + 1, y0 + h);
        model.getHeros().setPosition(gx, gy);

        if (gx != lastGridX || gy != lastGridY) {
            lastGridX = gx;
            lastGridY = gy;
            fenetre.rafraichirExploration(model, modeSac);
        }

        verifierProximiteRencontres();
    }

    private boolean tenterPorte(Porte porte, Direction dir, int adjX, int adjY) {
        long now = System.currentTimeMillis();
        if (now < doorCrossCooldownMs) return false;

        model.getHeros().setPosition(adjX, adjY);
        ResultatDeplacement res = model.deplacer(dir);
        switch (res.statut()) {
            case PORTE_OUVERTE_TRESOR -> {
                String msg = "Le Tresor scintille... La porte scellee s'ouvre devant toi !";
                fenetre.ajouterLog(msg, ThemeDungeon.ACCENT_GREEN);
                fenetre.getPanneauExplore().showToast(msg, ThemeDungeon.ACCENT_GOLD, 2500);
            }
            case PORTE_OUVERTE_CLE -> {
                String msg = "Porte ouverte avec la cle " + res.detail() + " !";
                fenetre.ajouterLog(msg, ThemeDungeon.ACCENT_GREEN);
                fenetre.getPanneauExplore().showToast(msg, ThemeDungeon.ACCENT_GREEN, 2200);
            }
            case PORTE_SCELLEE -> {
                if (now > doorToastCooldownMs) {
                    String msg = "Porte scellee : il faut le Tresor pour l'ouvrir !";
                    fenetre.ajouterLog(msg, ThemeDungeon.ACCENT_RED);
                    fenetre.getPanneauExplore().showToast(msg, ThemeDungeon.ACCENT_GOLD, 1800);
                    doorToastCooldownMs = now + 1500;
                }
                return false;
            }
            case PORTE_VERROUILLEE -> {
                if (now > doorToastCooldownMs) {
                    String msg = "Porte verrouillee ! Tu n'as pas la bonne cle.";
                    fenetre.ajouterLog(msg, ThemeDungeon.ACCENT_RED);
                    fenetre.getPanneauExplore().showToast(msg, ThemeDungeon.ACCENT_RED, 1800);
                    doorToastCooldownMs = now + 1500;
                }
                return false;
            }
            case MUR -> {
                return false;
            }
            case TRAVERSE -> fenetre.ajouterLog("Tu entres dans : " + model.getSalleCourante().getSalleNom(),
                    ThemeDungeon.ACCENT_BLUE);
            case DEPLACE -> { }
        }

        doorCrossCooldownMs = now + 450;
        Position p = model.getHeros().getPosition();
        heroX = p.getX() + 0.5f;
        heroY = p.getY() + 0.5f;
        camX = heroX;
        camY = heroY;
        lastGridX = p.getX();
        lastGridY = p.getY();

        for (int i = 0; i < allyPositions.size(); i++) {
            allyPositions.get(i)[0] = heroX;
            allyPositions.get(i)[1] = heroY;
        }

        verifierRencontresEtEtat();
        return true;
    }

    private void verifierProximiteRencontres() {
        Salle salle = model.getSalleCourante();
        if (salle == null) return;

        for (Personnage pers : new ArrayList<>(salle.getPersonnages())) {
            Position p = pers.getPosition();
            if (p == null) continue;
            float dx = (p.getX() + 0.5f) - heroX;
            float dy = (p.getY() + 0.5f) - heroY;
            float distSq = dx * dx + dy * dy;

            if (pers instanceof Allie && distSq < 0.65f * 0.65f) {
                model.getHeros().setPosition(p.getX(), p.getY());
                verifierRencontresEtEtat();
                return;
            }
            if (pers instanceof Monstre && distSq < 0.62f * 0.62f) {
                model.getHeros().setPosition(p.getX(), p.getY());
                verifierRencontresEtEtat();
                return;
            }
        }
    }

    private boolean traiterActionExploration(char touche) {
        if (model == null || model.estPartiePerdue() || model.estPartieGagnee()) return false;

        switch (touche) {
            case 'H' -> { modeSac = ModeSac.NORMAL; ramasser();               return true; }
            case 'L' -> { modeSac = ModeSac.NORMAL; afficherSacLog();         return true; }
            case 'J' -> { modeSac = ModeSac.NORMAL; afficherAlliesLog();      return true; }
            case 'K' -> { demarrerModeManger();                               return true; }
            case 'P' -> { demarrerModeDeposer();                              return true; }
            default  -> { return false; }
        }
    }

    private void ramasser() {
        Position savedPos = model.getHeros().getPosition();
        List<Item> avant = new ArrayList<>(model.getSalleCourante().getObjetsParSol());
        StatutRamassage statut = model.ramasserObjet();

        if (statut == StatutRamassage.RIEN_SUR_CASE) {
            Item nearest = findNearestItem(0.88f);
            if (nearest != null) {
                model.getHeros().setPosition(nearest.getPosition().getX(), nearest.getPosition().getY());
                statut = model.ramasserObjet();
                model.getHeros().setPosition(savedPos.getX(), savedPos.getY());
            }
        }

        switch (statut) {
            case RIEN_SUR_CASE -> {
                fenetre.ajouterLog("Il n'y a rien a ramasser ici.", ThemeDungeon.ACCENT_RED);
                fenetre.getPanneauExplore().showToast("Rien a ramasser ici", ThemeDungeon.ACCENT_AMBER, 1200);
            }
            case SAC_PLEIN -> {
                fenetre.ajouterLog("Sac rempli ! Impossible de ramasser cet objet.", ThemeDungeon.ACCENT_RED);
                fenetre.getPanneauExplore().showToast("Sac rempli !", ThemeDungeon.ACCENT_RED, 1500);
            }
            case TRESOR_RECUPERE -> {
                String msg = "Felicitation ! Tu as recupere le Tresor ! Cherche la sortie !";
                fenetre.ajouterLog(msg, ThemeDungeon.ACCENT_GOLD);
                fenetre.getPanneauExplore().showToast("TRESOR RECUPERE !", ThemeDungeon.ACCENT_GOLD, 2500);
            }
            case SUCCES -> {
                // Si une nouvelle arme plus forte est ramassée, l'équiper visuellement en main
                for (Item it : model.getHeros().getSac().getSAC()) {
                    if (it instanceof Arme a && !avant.contains(a)
                            && (heroWeapon == null || a.getDegat() > heroWeapon.getDegat())) {
                        heroWeapon = a;
                    }
                }
                fenetre.ajouterLog("Objet ajoute au Sac.", ThemeDungeon.ACCENT_GREEN);
                fenetre.getPanneauExplore().showToast("Objet ajoute au Sac", ThemeDungeon.ACCENT_GREEN, 1200);
            }
        }
        fenetre.rafraichirExploration(model, modeSac);
    }

    private Item findNearestItem(float maxDist) {
        Item best = null;
        float bestDistSq = maxDist * maxDist;
        for (Item item : model.getSalleCourante().getObjetsParSol()) {
            Position p = item.getPosition();
            if (p == null) continue;
            float dx = (p.getX() + 0.5f) - heroX;
            float dy = (p.getY() + 0.5f) - heroY;
            float d2 = dx * dx + dy * dy;
            if (d2 <= bestDistSq) {
                bestDistSq = d2;
                best = item;
            }
        }
        return best;
    }

    private void afficherSacLog() {
        List<Item> items = model.getHeros().getSac().getSAC();
        if (items.isEmpty()) {
            fenetre.ajouterLog("Votre sac est vide !!", ThemeDungeon.TEXT_MUTED);
        } else {
            fenetre.ajouterLog("Votre sac contient :", ThemeDungeon.ACCENT_GOLD);
            for (int i = 0; i < items.size(); i++) {
                fenetre.ajouterLog("  " + (i + 1) + ". " + items.get(i), ThemeDungeon.TEXT_LIGHT);
            }
        }
        fenetre.rafraichirExploration(model, modeSac);
    }

    private void afficherAlliesLog() {
        if (!model.aDesAllies()) {
            fenetre.ajouterLog("Tu n'as aucun allie pour le moment.", ThemeDungeon.TEXT_MUTED);
        } else {
            fenetre.ajouterLog("Vos allies :", ThemeDungeon.ACCENT_GREEN);
            List<Allie> allies = model.getHeros().getAllieHeros();
            for (int i = 0; i < allies.size(); i++) {
                Allie a = allies.get(i);
                String nomArme = (a.getArme() != null) ? a.getArme().getNom() : "Aucune";
                fenetre.ajouterLog("  " + (i + 1) + "- " + a.getNom()
                        + "  PV:" + a.getPv() + "/" + a.getPvInit()
                        + "  Arme:" + nomArme, ThemeDungeon.ACCENT_GREEN);
            }
        }
        fenetre.rafraichirExploration(model, modeSac);
    }

    private void demarrerModeManger() {
        if (!model.aDeLaNourriture()) {
            fenetre.ajouterLog("Tu n'as aucune nourriture dans ton sac.", ThemeDungeon.ACCENT_AMBER);
            modeSac = ModeSac.NORMAL;
        } else {
            modeSac = ModeSac.MANGER;
            fenetre.ajouterLog("Choisis le numero (1..N) de l'aliment a consommer (ou Echap pour annuler).",
                    ThemeDungeon.ACCENT_GREEN);
        }
        fenetre.rafraichirExploration(model, modeSac);
    }

    private void demarrerModeDeposer() {
        if (model.sacEstVide()) {
            fenetre.ajouterLog("Ton sac est vide, rien a deposer.", ThemeDungeon.ACCENT_AMBER);
            modeSac = ModeSac.NORMAL;
        } else {
            modeSac = ModeSac.DEPOSER;
            fenetre.ajouterLog("Choisis le numero (1..N) de l'objet a deposer au sol (ou Echap pour annuler).",
                    ThemeDungeon.ACCENT_AMBER);
        }
        fenetre.rafraichirExploration(model, modeSac);
    }

    private void traiterChoixSac(int index1Based) {
        if (model == null) return;
        if (modeSac == ModeSac.MANGER) {
            ResultatConsommation res = model.consommerAliment(index1Based);
            switch (res.statut()) {
                case AUCUNE_NOURRITURE -> {
                    fenetre.ajouterLog("Tu n'as aucune nourriture dans ton sac.", ThemeDungeon.ACCENT_AMBER);
                    modeSac = ModeSac.NORMAL;
                }
                case INDICE_INVALIDE -> fenetre.ajouterLog(
                        "Numero invalide. Choisis un indice affiche dans le sac.", ThemeDungeon.ACCENT_RED);
                case PAS_COMESTIBLE -> fenetre.ajouterLog(
                        "Choisis bien quelque chose de mangeable !", ThemeDungeon.ACCENT_RED);
                case SUCCES -> {
                    fenetre.ajouterLog(
                            "Tu as consomme " + res.nomAliment() + ". Tes PV : " + res.pvRestants(),
                            ThemeDungeon.ACCENT_GREEN);
                    modeSac = ModeSac.NORMAL;
                }
            }
        } else if (modeSac == ModeSac.DEPOSER) {
            ResultatDepot res = model.deposerObjet(index1Based);
            switch (res.statut()) {
                case SAC_VIDE -> {
                    fenetre.ajouterLog("Ton sac est vide, rien a deposer.", ThemeDungeon.ACCENT_AMBER);
                    modeSac = ModeSac.NORMAL;
                }
                case INDICE_INVALIDE -> {
                    fenetre.ajouterLog("Numero invalide.", ThemeDungeon.ACCENT_RED);
                    modeSac = ModeSac.NORMAL;
                }
                case DERNIERE_ARME -> {
                    fenetre.ajouterLog(
                            "Impossible de jeter cette arme : c'est la seule arme qu'il te reste !",
                            ThemeDungeon.ACCENT_RED);
                    modeSac = ModeSac.NORMAL;
                }
                case SUCCES -> {
                    fenetre.ajouterLog("Tu as depose " + res.nomObjet() + " au sol.", ThemeDungeon.ACCENT_BLUE);
                    modeSac = ModeSac.NORMAL;
                }
            }
        }
        fenetre.rafraichirExploration(model, modeSac);
    }

    private void verifierRencontresEtEtat() {
        for (Allie allie : model.recruterAlliesSurCase()) {
            fenetre.ajouterLog(allie.getNom() + " rejoint vos rangs !", ThemeDungeon.ACCENT_GREEN);
            fenetre.getPanneauExplore().showToast(allie.getNom() + " rejoint vos rangs !",
                    ThemeDungeon.ACCENT_GREEN, 1800);
        }

        PreparationCombat prep = model.preparerCombatSiMonstreSurCase();
        if (prep != null) {
            loopTimer.stop();
            clearAllHeldKeys();
            fenetre.ajouterLog("Attention ! " + prep.monstre().getNom() + " vous attaque !",
                    ThemeDungeon.ACCENT_RED);
            if (!prep.nomsTraitres().isEmpty()) {
                fenetre.ajouterLog("Vous etes trahi par : " + String.join(", ", prep.nomsTraitres()),
                        ThemeDungeon.ACCENT_RED);
            }
            lancerCombat(prep);
            return;
        }

        if (model.estPartiePerdue()) {
            loopTimer.stop();
            clearAllHeldKeys();
            fenetre.afficherFinDePartie(false, model.getHeros());
            return;
        }
        if (model.estPartieGagnee()) {
            loopTimer.stop();
            clearAllHeldKeys();
            fenetre.afficherFinDePartie(true, model.getHeros());
            return;
        }

        fenetre.rafraichirExploration(model, modeSac);
    }

    private void lancerCombat(PreparationCombat prep) {
        this.combatActif = prep.combatModel();

        // Synchroniser l'arme initiale de CombatModel (index 0) avec notre affichage
        List<Arme> armes = combatActif.getArmesDisponibles();
        Arme armeInit = !armes.isEmpty() ? armes.get(0) : null;
        this.heroWeapon = armeInit;

        fenetre.getPanneauCombat().initCombat(combatActif, armeInit, prep.nomsTraitres());
        fenetre.afficherEcran(Ecran.COMBAT);
    }

    private void traiterMenuCombat(int choix) {
        if (combatActif == null || fenetre.getPanneauCombat().isAnimating()
                || fenetre.getPanneauCombat().getEtatUI() != EtatCombatUI.MENU) {
            return;
        }

        switch (choix) {
            case 1 -> fenetre.getPanneauCombat().setEtatUI(EtatCombatUI.CHOIX_CIBLE);
            case 2 -> {
                if (combatActif.getArmesDisponibles().isEmpty()) {
                    fenetre.getPanneauCombat().ajouterLog("Aucune arme disponible.", ThemeDungeon.ACCENT_AMBER);
                    return;
                }
                fenetre.getPanneauCombat().setEtatUI(EtatCombatUI.CHOIX_ARME);
            }
            case 3 -> {
                if (combatActif.getNourrituresDisponibles().isEmpty()) {
                    fenetre.getPanneauCombat().ajouterLog(
                            "Tu n'as aucune nourriture dans ton sac !", ThemeDungeon.ACCENT_AMBER);
                    return;
                }
                fenetre.getPanneauCombat().setEtatUI(EtatCombatUI.CHOIX_NOURRITURE);
            }
        }
    }

    private void traiterOptionCombat(int index) {
        if (combatActif == null || fenetre.getPanneauCombat().isAnimating()) return;
        EtatCombatUI etat = fenetre.getPanneauCombat().getEtatUI();

        switch (etat) {
            case CHOIX_CIBLE -> {
                if (index < 0 || index >= combatActif.getContre().size()) {
                    fenetre.getPanneauCombat().ajouterLog(
                            "Choix invalide. Choisis entre 0 et " + (combatActif.getContre().size() - 1) + ".",
                            ThemeDungeon.ACCENT_RED);
                    return;
                }
                Personnage cible = combatActif.getContre().get(index);
                int pvAvant = cible.getPv();
                ActionAttaqueHero atk = combatActif.attaquerEnnemi(index);
                int dmg = pvAvant - atk.pvRestant();
                String nomArme = (atk.arme() != null) ? atk.arme() : "mains nues";
                String log = "Tu attaques " + atk.cible() + " avec " + nomArme
                        + " ! (PV restant : " + atk.pvRestant() + ")";

                fenetre.getPanneauCombat().enqueueAttack(
                        "HERO", atk.cible(), heroWeapon, dmg, atk.vaincu(),
                        ThemeDungeon.ACCENT_BLUE, log, ThemeDungeon.ACCENT_BLUE);

                lancerSuiteDuTourCombat();
            }
            case CHOIX_ARME -> {
                List<Arme> armes = combatActif.getArmesDisponibles();
                if (index < 0 || index >= armes.size()) {
                    fenetre.getPanneauCombat().ajouterLog("Indice d'arme invalide.", ThemeDungeon.ACCENT_RED);
                    return;
                }
                Arme choisie = armes.get(index);
                String nomArme = combatActif.equiperArme(index);
                this.heroWeapon = choisie;
                fenetre.getPanneauCombat().setArmeEquipee(choisie);
                fenetre.getPanneauCombat().ajouterLog("Tu t'equipes de : " + nomArme, ThemeDungeon.ACCENT_GOLD);
                fenetre.getPanneauCombat().setEtatUI(EtatCombatUI.MENU);
            }
            case CHOIX_NOURRITURE -> {
                List<Food> foods = combatActif.getNourrituresDisponibles();
                if (index < 0 || index >= foods.size()) {
                    fenetre.getPanneauCombat().ajouterLog("Indice de nourriture invalide.", ThemeDungeon.ACCENT_RED);
                    return;
                }
                ActionSoin soin = combatActif.manger(index);
                String log = "Tu as consomme " + soin.aliment() + ". Tes PV : " + soin.pvRestant();
                fenetre.getPanneauCombat().enqueueHeal(soin.aliment(), soin.pvRestant(), log);

                lancerSuiteDuTourCombat();
            }
            default -> { }
        }
    }

    private void lancerSuiteDuTourCombat() {
        // Alliés loyaux (si des ennemis restent)
        if (!combatActif.ennemisElimines()) {
            Map<String, Arme> armesAllies = new HashMap<>();
            for (Personnage p : combatActif.getAvec()) {
                if (p instanceof Allie a) armesAllies.put(a.getNom(), a.getArme());
            }
            for (ActionAllie a : combatActif.executerTourAllies()) {
                Arme armeAllie = armesAllies.get(a.allie());
                int dmg = (armeAllie != null) ? armeAllie.getDegat() : 0;
                String log = "Ton allie " + a.allie() + " attaque " + a.cible() + " !";
                fenetre.getPanneauCombat().enqueueAttack(
                        a.allie(), a.cible(), armeAllie, dmg, a.cibleMorte(),
                        ThemeDungeon.ACCENT_GREEN, log, ThemeDungeon.ACCENT_GREEN);
            }
        }

        // Ennemis (si des ennemis restent)
        if (!combatActif.ennemisElimines()) {
            Map<String, Arme> armesEnnemis = new HashMap<>();
            for (Personnage p : combatActif.getContre()) {
                if (p instanceof Monstre m) armesEnnemis.put(m.getNom(), m.getArme());
                else if (p instanceof Allie a) armesEnnemis.put(a.getNom(), a.getArme());
            }
            for (ActionEnnemi e : combatActif.executerTourEnnemis()) {
                Arme armeEnnemi = armesEnnemis.get(e.ennemi());
                int dmg = (armeEnnemi != null) ? armeEnnemi.getDegat() : 0;
                String log = e.ennemi() + " attaque " + e.cible() + " (PV : " + e.pvRestant() + ")";
                fenetre.getPanneauCombat().enqueueAttack(
                        e.ennemi(), e.cible(), armeEnnemi, dmg, e.cibleTombee(),
                        ThemeDungeon.ACCENT_RED, log, ThemeDungeon.ACCENT_RED);
            }
        }

        fenetre.getPanneauCombat().playSequence(() -> {
            if (combatActif == null) return;
            if (combatActif.estTermine()) {
                fenetre.getPanneauCombat().ajouterLog(
                        combatActif.heroEstVivant()
                                ? "Victoire ! Appuie sur Entree pour continuer."
                                : "Tu es tombe au combat... Appuie sur Entree.",
                        combatActif.heroEstVivant() ? ThemeDungeon.ACCENT_GREEN : ThemeDungeon.ACCENT_RED);
                fenetre.getPanneauCombat().setEtatUI(EtatCombatUI.TERMINE);
            } else {
                fenetre.getPanneauCombat().setEtatUI(EtatCombatUI.MENU);
            }
        });
    }

    private void finaliserCombatCourant() {
        if (combatActif == null) return;
        fenetre.getPanneauCombat().stopTimers();
        model.terminerCombat(combatActif);
        boolean heroVivant = combatActif.heroEstVivant();
        combatActif = null;
        clearAllHeldKeys();

        if (!heroVivant || model.estPartiePerdue()) {
            fenetre.afficherFinDePartie(false, model.getHeros());
            return;
        }

        fenetre.ajouterLog("Combat remporte ! L'exploration continue.", ThemeDungeon.ACCENT_GREEN);
        fenetre.afficherEcran(Ecran.EXPLORATION);
        verifierRencontresEtEtat();
        if (fenetre.getEcranCourant() == Ecran.EXPLORATION) {
            lastTickNs = System.nanoTime();
            pushExploreState(0.016f, false);
            loopTimer.start();
        }
    }

    private Porte findPorteAt(Salle salle, int wx, int wy) {
        Position p = new Position(wx, wy);
        for (Porte porte : salle.getPortes()) {
            if (p.equals(porte.getPosition())) return porte;
        }
        return null;
    }

    private static int clamp(int v, int min, int max) {
        return Math.max(min, Math.min(max, v));
    }

    private static float clamp(float v, float min, float max) {
        return Math.max(min, Math.min(max, v));
    }

    public static void lancerAsync() {
        SwingUtilities.invokeLater(() -> new GuiGameController().lancer());
    }
}
