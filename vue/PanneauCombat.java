package vue;

import java.awt.AlphaComposite;
import java.awt.BasicStroke;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Cursor;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.Font;
import java.awt.FontMetrics;
import java.awt.GradientPaint;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.RadialGradientPaint;
import java.awt.RenderingHints;
import java.awt.TexturePaint;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.awt.geom.AffineTransform;
import java.awt.geom.Rectangle2D;
import java.awt.image.BufferedImage;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTextPane;
import javax.swing.Timer;
import javax.swing.text.BadLocationException;
import javax.swing.text.SimpleAttributeSet;
import javax.swing.text.StyleConstants;
import javax.swing.text.StyledDocument;

import model.CombatModel;
import model.personnages.Allie;
import model.personnages.Heros;
import model.personnages.Monstre;
import model.personnages.Personnage;
import model.sac.Arme;
import model.sac.Food;

/**
 * Arène de combat 2D animée à 60 FPS : les combattants se font face avec leurs armes en main,
 * s'élancent, frappent avec arc d'attaque et particules, et encaissent les coups en direct.
 */
public class PanneauCombat extends JPanel {

    public enum EtatCombatUI {
        MENU,
        CHOIX_CIBLE,
        CHOIX_ARME,
        CHOIX_NOURRITURE,
        ANIMATION,
        TERMINE
    }

    public interface CombatActionListener {
        void onChoisirMenu(int choix);
        void onChoisirOption(int index);
        void onAnnulerSousMenu();
        void onTerminerCombat();
    }

    private static final class FighterVisual {
        final Personnage pers;
        final boolean isHeroTeam;
        final boolean isTraitor;
        final String spriteKey;
        Arme weapon;

        float homeNormX, homeNormY;
        float curX, curY; // coordonnées normalisées [0..1] sur l'arène
        int plannedPv;
        float displayPv;
        int targetPv;

        boolean alive = true;
        float fadeAlpha = 1.0f;
        float hitFlash = 0.0f;
        float shakeAmp = 0.0f;
        double weaponSwing = 0.0;
        int enemyIndex = -1; // index courant dans combatModel.getContre()
        int screenCx, screenCy, screenSize;

        FighterVisual(Personnage pers, boolean isHeroTeam, boolean isTraitor, String spriteKey, Arme weapon) {
            this.pers = pers;
            this.isHeroTeam = isHeroTeam;
            this.isTraitor = isTraitor;
            this.spriteKey = spriteKey;
            this.weapon = weapon;
            this.plannedPv = pers.getPv();
            this.displayPv = pers.getPv();
            this.targetPv  = pers.getPv();
        }
    }

    private static final class CombatStep {
        enum Kind { ATTACK, HEAL }
        Kind kind;
        FighterVisual attacker;
        FighterVisual target;
        Arme weapon;
        int damage;
        int newPv;
        boolean killed;
        Color slashColor;
        String foodKey;
        String logMsg;
        Color logColor;
        float elapsed;
        float duration;
        boolean impactTriggered;
    }

    private static final class FloatingText {
        float x, y, vy, life, maxLife;
        String text;
        Color color;
    }

    private static final class Spark {
        float x, y, vx, vy, life, maxLife, size;
        Color color;
    }

    private final SpriteManager sprites;
    private CombatActionListener listener;

    private CombatModel combatModel;
    private EtatCombatUI etat = EtatCombatUI.MENU;
    private String armeEquipeeLabel = "Mains nues";
    private Arme armeEquipeeObj;
    private List<String> nomsTraitres = List.of();
    private Runnable onSequenceFinished;

    private final Map<String, FighterVisual> visualsByName = new LinkedHashMap<>();
    private final List<FighterVisual> heroTeamVisuals = new ArrayList<>();
    private final List<FighterVisual> enemyTeamVisuals = new ArrayList<>();

    private final Deque<CombatStep> stepQueue = new ArrayDeque<>();
    private CombatStep activeStep;

    private final List<FloatingText> floatingTexts = new ArrayList<>();
    private final List<Spark> sparks = new ArrayList<>();

    private float cameraShake = 0f;
    private float weaponEquipGlow = 0f;
    private long lastTickNs = System.nanoTime();
    private final Timer animTimer;

    private int hoveredEnemyIdx = -1;
    private final ArenaCanvas arenaCanvas = new ArenaCanvas();
    private final JPanel panelCommandes = new JPanel();
    private final JTextPane logPane = new JTextPane();

    public PanneauCombat(SpriteManager sprites) {
        this.sprites = sprites;
        setLayout(new BorderLayout(8, 8));
        setBackground(ThemeDungeon.BG_DARK);
        setBorder(BorderFactory.createEmptyBorder(10, 12, 10, 12));

        add(arenaCanvas, BorderLayout.CENTER);
        add(buildBottomBar(), BorderLayout.SOUTH);

        this.animTimer = new Timer(16, e -> tickAnimation());
    }

    public void setCombatActionListener(CombatActionListener listener) {
        this.listener = listener;
    }

    private JPanel buildBottomBar() {
        JPanel bottom = new JPanel(new BorderLayout(10, 6));
        bottom.setOpaque(false);
        bottom.setPreferredSize(new Dimension(0, 138));

        panelCommandes.setLayout(new FlowLayout(FlowLayout.CENTER, 10, 8));
        panelCommandes.setBackground(ThemeDungeon.BG_PANEL);
        panelCommandes.setBorder(ThemeDungeon.panelBorder("Actions"));

        logPane.setEditable(false);
        logPane.setFocusable(false);
        logPane.setBackground(new Color(16, 18, 25));
        logPane.setForeground(ThemeDungeon.TEXT_LIGHT);
        logPane.setFont(ThemeDungeon.FONT_MONO);
        JScrollPane logScroll = new JScrollPane(logPane);
        logScroll.setBorder(BorderFactory.createLineBorder(ThemeDungeon.BORDER_STONE));
        logScroll.setPreferredSize(new Dimension(0, 74));

        bottom.add(panelCommandes, BorderLayout.NORTH);
        bottom.add(logScroll, BorderLayout.CENTER);
        return bottom;
    }

    public void startTimers() {
        lastTickNs = System.nanoTime();
        if (!animTimer.isRunning()) animTimer.start();
    }

    public void stopTimers() {
        if (animTimer.isRunning()) animTimer.stop();
    }

    public boolean isAnimating() {
        return activeStep != null || !stepQueue.isEmpty();
    }

    public void initCombat(CombatModel combat, Arme armeInit, List<String> traitres) {
        this.combatModel = combat;
        this.armeEquipeeObj = armeInit;
        this.armeEquipeeLabel = (armeInit != null)
                ? armeInit.getNom() + " (" + armeInit.getDegat() + " dmg)"
                : "Mains nues";
        this.nomsTraitres = (traitres != null) ? traitres : List.of();
        this.etat = EtatCombatUI.MENU;
        this.stepQueue.clear();
        this.activeStep = null;
        this.floatingTexts.clear();
        this.sparks.clear();
        this.cameraShake = 0f;
        this.weaponEquipGlow = 0f;
        this.hoveredEnemyIdx = -1;

        visualsByName.clear();
        heroTeamVisuals.clear();
        enemyTeamVisuals.clear();

        List<Personnage> avec = combat.getAvec();
        for (int i = 0; i < avec.size(); i++) {
            Personnage p = avec.get(i);
            boolean isHero = (p instanceof Heros);
            String key = isHero ? "hero" : "allie";
            Arme w = isHero ? armeInit : ((p instanceof Allie a) ? a.getArme() : null);
            FighterVisual fv = new FighterVisual(p, true, false, key, w);
            // Placer le héros devant, alliés en soutien légèrement décalés
            if (isHero) {
                fv.homeNormX = 0.27f;
                fv.homeNormY = 0.63f;
            } else {
                float slot = (i % 2 == 0) ? -1f : 1f;
                fv.homeNormX = 0.16f + (i % 2) * 0.03f;
                fv.homeNormY = Math.max(0.46f, Math.min(0.80f, 0.62f + slot * 0.14f - i * 0.02f));
            }
            fv.curX = fv.homeNormX;
            fv.curY = fv.homeNormY;
            heroTeamVisuals.add(fv);
            visualsByName.put(p.getNom(), fv);
        }

        List<Personnage> contre = combat.getContre();
        for (int i = 0; i < contre.size(); i++) {
            Personnage p = contre.get(i);
            boolean isMonstre = (p instanceof Monstre);
            String key = isMonstre ? sprites.keyForMonstre((Monstre) p) : "allie";
            Arme w = isMonstre ? ((Monstre) p).getArme()
                    : ((p instanceof Allie a) ? a.getArme() : null);
            FighterVisual fv = new FighterVisual(p, false, !isMonstre, key, w);
            fv.enemyIndex = i;
            if (contre.size() == 1) {
                fv.homeNormX = 0.72f;
                fv.homeNormY = 0.63f;
            } else {
                float frac = (float) i / Math.max(1, contre.size() - 1);
                fv.homeNormX = 0.70f + (i % 2) * 0.07f;
                fv.homeNormY = 0.50f + frac * 0.26f;
            }
            fv.curX = fv.homeNormX;
            fv.curY = fv.homeNormY;
            enemyTeamVisuals.add(fv);
            visualsByName.put(p.getNom(), fv);
        }

        viderJournal();
        ajouterLog("Un combat commence : Equipe HERO VS Equipe ENNEMIS !", ThemeDungeon.ACCENT_GOLD);
        if (!this.nomsTraitres.isEmpty()) {
            ajouterLog("TRAHISON ! " + String.join(", ", this.nomsTraitres) + " passent du cote ennemi !",
                    ThemeDungeon.ACCENT_RED);
        }

        rebuildCommands();
        startTimers();
        arenaCanvas.repaint();
    }

    public void setArmeEquipee(Arme arme) {
        this.armeEquipeeObj = arme;
        this.armeEquipeeLabel = (arme != null)
                ? arme.getNom() + " (" + arme.getDegat() + " dmg)"
                : "Mains nues";
        FighterVisual heroFv = visualsByName.get("HERO");
        if (heroFv != null) {
            heroFv.weapon = arme;
            weaponEquipGlow = 1.0f;
            spawnSparks(heroFv.screenCx + 24, heroFv.screenCy, ThemeDungeon.ACCENT_GOLD, 12);
        }
        rebuildCommands();
        arenaCanvas.repaint();
    }

    public void setEtatUI(EtatCombatUI nouvelEtat) {
        this.etat = nouvelEtat;
        syncEnemyIndices();
        rebuildCommands();
        arenaCanvas.repaint();
    }

    public EtatCombatUI getEtatUI() {
        return etat;
    }

    public void enqueueAttack(String attackerName, String targetName, Arme weapon,
                              int explicitDmg, boolean killed, Color slashColor,
                              String logMsg, Color logColor) {
        FighterVisual atk = visualsByName.get(attackerName);
        FighterVisual tgt = visualsByName.get(targetName);
        if (atk == null || tgt == null) return;

        int dmg = (explicitDmg >= 0) ? explicitDmg : (weapon != null ? weapon.getDegat() : 0);
        int after = Math.max(0, tgt.plannedPv - dmg);
        tgt.plannedPv = after;

        CombatStep step = new CombatStep();
        step.kind = CombatStep.Kind.ATTACK;
        step.attacker = atk;
        step.target = tgt;
        step.weapon = (weapon != null) ? weapon : atk.weapon;
        step.damage = dmg;
        step.newPv = after;
        step.killed = killed;
        step.slashColor = slashColor;
        step.logMsg = logMsg;
        step.logColor = logColor;
        step.duration = 0.70f;
        stepQueue.addLast(step);
    }

    public void enqueueHeal(String foodName, int newPv, String logMsg) {
        FighterVisual heroFv = visualsByName.get("HERO");
        if (heroFv == null) return;
        int gained = Math.max(0, newPv - heroFv.plannedPv);
        heroFv.plannedPv = newPv;

        CombatStep step = new CombatStep();
        step.kind = CombatStep.Kind.HEAL;
        step.attacker = heroFv;
        step.target = heroFv;
        step.damage = gained;
        step.newPv = newPv;
        step.foodKey = sprites.keyForFood(foodName);
        step.logMsg = logMsg;
        step.logColor = ThemeDungeon.ACCENT_GREEN;
        step.duration = 0.58f;
        stepQueue.addLast(step);
    }

    public void playSequence(Runnable onFinished) {
        this.onSequenceFinished = onFinished;
        this.etat = EtatCombatUI.ANIMATION;
        rebuildCommands();
        if (activeStep == null && !stepQueue.isEmpty()) {
            activeStep = stepQueue.pollFirst();
        } else if (activeStep == null && stepQueue.isEmpty() && onSequenceFinished != null) {
            Runnable cb = onSequenceFinished;
            onSequenceFinished = null;
            cb.run();
        }
    }

    private void syncEnemyIndices() {
        if (combatModel == null) return;
        List<Personnage> live = combatModel.getContre();
        for (FighterVisual fv : enemyTeamVisuals) {
            fv.enemyIndex = live.indexOf(fv.pers);
        }
    }

    private void tickAnimation() {
        long now = System.nanoTime();
        float dt = (now - lastTickNs) / 1_000_000_000.0f;
        lastTickNs = now;
        if (dt <= 0f || dt > 0.06f) dt = 0.016f;

        if (cameraShake > 0f) cameraShake = Math.max(0f, cameraShake - dt * 18f);
        if (weaponEquipGlow > 0f) weaponEquipGlow = Math.max(0f, weaponEquipGlow - dt * 2.2f);

        // Mettre à jour les animations individuelles des combattants
        for (FighterVisual fv : visualsByName.values()) {
            if (fv.hitFlash > 0f) fv.hitFlash = Math.max(0f, fv.hitFlash - dt * 3.8f);
            if (fv.shakeAmp > 0f) fv.shakeAmp = Math.max(0f, fv.shakeAmp - dt * 36f);
            if (!fv.alive && fv.fadeAlpha > 0f) {
                fv.fadeAlpha = Math.max(0f, fv.fadeAlpha - dt * 2.2f);
            }
            if (Math.abs(fv.displayPv - fv.targetPv) > 0.05f) {
                float speed = Math.max(12f, Math.abs(fv.targetPv - fv.displayPv) * 8f);
                if (fv.displayPv > fv.targetPv) {
                    fv.displayPv = Math.max(fv.targetPv, fv.displayPv - speed * dt);
                } else {
                    fv.displayPv = Math.min(fv.targetPv, fv.displayPv + speed * dt);
                }
            } else {
                fv.displayPv = fv.targetPv;
            }
        }

        // Mettre à jour l'étape d'animation en cours
        if (activeStep != null) {
            activeStep.elapsed += dt;
            float p = Math.min(1.0f, activeStep.elapsed / activeStep.duration);

            if (activeStep.kind == CombatStep.Kind.ATTACK) {
                FighterVisual atk = activeStep.attacker;
                FighterVisual tgt = activeStep.target;
                float stopOffset = atk.isHeroTeam ? -0.14f : 0.14f;
                float clashX = tgt.homeNormX + stopOffset;
                float clashY = tgt.homeNormY;

                if (p < 0.34f) {
                    float t = easeOut(p / 0.34f);
                    atk.curX = atk.homeNormX + (clashX - atk.homeNormX) * t;
                    atk.curY = atk.homeNormY + (clashY - atk.homeNormY) * t;
                    atk.weaponSwing = -1.1 * t;
                } else if (p < 0.68f) {
                    atk.curX = clashX;
                    atk.curY = clashY;
                    float st = (p - 0.34f) / 0.34f;
                    atk.weaponSwing = -0.8 + st * 2.3;

                    if (!activeStep.impactTriggered && st >= 0.25f) {
                        activeStep.impactTriggered = true;
                        tgt.targetPv = activeStep.newPv;
                        tgt.hitFlash = 1.0f;
                        tgt.shakeAmp = 10.0f;
                        cameraShake = 5.0f;
                        if (activeStep.killed) {
                            tgt.alive = false;
                        }
                        if (activeStep.logMsg != null) {
                            ajouterLog(activeStep.logMsg, activeStep.logColor);
                        }
                        spawnFloatingText(tgt.screenCx, tgt.screenCy - tgt.screenSize * 0.45f,
                                "-" + activeStep.damage + " PV", activeStep.slashColor);
                        if (activeStep.killed) {
                            spawnFloatingText(tgt.screenCx, tgt.screenCy - tgt.screenSize * 0.72f,
                                    "VAINCU !", ThemeDungeon.ACCENT_GOLD);
                        }
                        spawnSparks(tgt.screenCx, tgt.screenCy - 10, activeStep.slashColor, 18);
                    }
                } else {
                    float t = easeInOut((p - 0.68f) / 0.32f);
                    atk.curX = clashX + (atk.homeNormX - clashX) * t;
                    atk.curY = clashY + (atk.homeNormY - clashY) * t;
                    atk.weaponSwing = 1.5 * (1.0 - t);
                }
            } else if (activeStep.kind == CombatStep.Kind.HEAL) {
                FighterVisual tgt = activeStep.target;
                if (!activeStep.impactTriggered && p >= 0.35f) {
                    activeStep.impactTriggered = true;
                    tgt.targetPv = activeStep.newPv;
                    if (activeStep.logMsg != null) {
                        ajouterLog(activeStep.logMsg, activeStep.logColor);
                    }
                    spawnFloatingText(tgt.screenCx, tgt.screenCy - tgt.screenSize * 0.55f,
                            "+" + activeStep.damage + " PV", ThemeDungeon.ACCENT_GREEN);
                    spawnSparks(tgt.screenCx, tgt.screenCy - 10, ThemeDungeon.ACCENT_GREEN, 16);
                }
            }

            if (p >= 1.0f) {
                if (activeStep.attacker != null) {
                    activeStep.attacker.curX = activeStep.attacker.homeNormX;
                    activeStep.attacker.curY = activeStep.attacker.homeNormY;
                    activeStep.attacker.weaponSwing = 0.0;
                }
                activeStep = stepQueue.pollFirst();
                if (activeStep == null && onSequenceFinished != null) {
                    Runnable cb = onSequenceFinished;
                    onSequenceFinished = null;
                    cb.run();
                }
            }
        }

        // Textes flottants & étincelles
        Iterator<FloatingText> itFt = floatingTexts.iterator();
        while (itFt.hasNext()) {
            FloatingText ft = itFt.next();
            ft.life -= dt;
            ft.y += ft.vy * dt;
            if (ft.life <= 0f) itFt.remove();
        }
        Iterator<Spark> itSp = sparks.iterator();
        while (itSp.hasNext()) {
            Spark sp = itSp.next();
            sp.life -= dt;
            sp.x += sp.vx * dt;
            sp.y += sp.vy * dt;
            sp.vy += 260f * dt;
            if (sp.life <= 0f) itSp.remove();
        }

        arenaCanvas.repaint();
    }

    private void spawnFloatingText(float x, float y, String text, Color color) {
        FloatingText ft = new FloatingText();
        ft.x = x;
        ft.y = y;
        ft.vy = -48f;
        ft.maxLife = 1.05f;
        ft.life = ft.maxLife;
        ft.text = text;
        ft.color = color;
        floatingTexts.add(ft);
    }

    private void spawnSparks(float x, float y, Color color, int count) {
        for (int i = 0; i < count; i++) {
            Spark sp = new Spark();
            double ang = Math.random() * Math.PI * 2.0;
            float spd = 85f + (float) Math.random() * 190f;
            sp.x = x;
            sp.y = y;
            sp.vx = (float) Math.cos(ang) * spd;
            sp.vy = (float) Math.sin(ang) * spd - 60f;
            sp.maxLife = 0.35f + (float) Math.random() * 0.25f;
            sp.life = sp.maxLife;
            sp.size = 3.5f + (float) Math.random() * 3.5f;
            sp.color = color;
            sparks.add(sp);
        }
    }

    public void viderJournal() {
        logPane.setText("");
    }

    public void ajouterLog(String msg, Color couleur) {
        StyledDocument doc = logPane.getStyledDocument();
        SimpleAttributeSet attrs = new SimpleAttributeSet();
        StyleConstants.setForeground(attrs, couleur);
        try {
            doc.insertString(doc.getLength(), msg + "\n", attrs);
            logPane.setCaretPosition(doc.getLength());
        } catch (BadLocationException ignored) {
        }
    }

    private void rebuildCommands() {
        panelCommandes.removeAll();
        if (combatModel == null) return;

        switch (etat) {
            case ANIMATION -> {
                JLabel lbl = new JLabel("Action en cours...");
                lbl.setFont(ThemeDungeon.FONT_HEADER);
                lbl.setForeground(ThemeDungeon.ACCENT_GOLD);
                panelCommandes.add(lbl);
            }
            case MENU -> {
                JButton b1 = ThemeDungeon.createButton("[1] Attaquer", new Color(172, 46, 56), Color.WHITE);
                b1.setIcon(sprites.getIcon("arme", 20));
                b1.setFocusable(false);
                b1.addActionListener(e -> { if (listener != null) listener.onChoisirMenu(1); });

                JButton b2 = ThemeDungeon.createButton("[2] Changer d'arme", new Color(56, 98, 152), Color.WHITE);
                b2.setIcon(sprites.getIcon("arme", 20));
                b2.setFocusable(false);
                b2.addActionListener(e -> { if (listener != null) listener.onChoisirMenu(2); });

                JButton b3 = ThemeDungeon.createButton("[3] Manger (+PV)", new Color(46, 134, 82), Color.WHITE);
                b3.setIcon(sprites.getIcon("food_pomme", 20));
                b3.setFocusable(false);
                b3.addActionListener(e -> { if (listener != null) listener.onChoisirMenu(3); });

                panelCommandes.add(b1);
                panelCommandes.add(b2);
                panelCommandes.add(b3);
            }
            case CHOIX_CIBLE -> {
                JLabel lbl = new JLabel("Choisis ta cible (touche 0-"
                        + (combatModel.getContre().size() - 1) + " ou clique sur l'ennemi) :");
                lbl.setFont(ThemeDungeon.FONT_BOLD);
                lbl.setForeground(ThemeDungeon.ACCENT_GOLD);
                panelCommandes.add(lbl);

                List<Personnage> ennemis = combatModel.getContre();
                for (int i = 0; i < ennemis.size(); i++) {
                    final int idx = i;
                    Personnage ennemi = ennemis.get(i);
                    String key = (ennemi instanceof Monstre m) ? sprites.keyForMonstre(m) : "allie";
                    JButton b = ThemeDungeon.createButton("[" + i + "] " + ennemi.getNom()
                            + " (" + ennemi.getPv() + " PV)", new Color(172, 46, 56), Color.WHITE);
                    b.setIcon(sprites.getIcon(key, 20));
                    b.setFocusable(false);
                    b.addActionListener(e -> { if (listener != null) listener.onChoisirOption(idx); });
                    panelCommandes.add(b);
                }
                addCancelButton();
            }
            case CHOIX_ARME -> {
                JLabel lbl = new JLabel("Arme :");
                lbl.setFont(ThemeDungeon.FONT_BOLD);
                lbl.setForeground(ThemeDungeon.ACCENT_GOLD);
                panelCommandes.add(lbl);

                List<Arme> armes = combatModel.getArmesDisponibles();
                for (int i = 0; i < armes.size(); i++) {
                    final int idx = i;
                    Arme a = armes.get(i);
                    JButton b = ThemeDungeon.createButton("[" + i + "] " + a.getNom()
                            + " (+" + a.getDegat() + " dmg)", new Color(56, 98, 152), Color.WHITE);
                    b.setIcon(sprites.getIcon("arme", 20));
                    b.setFocusable(false);
                    b.addActionListener(e -> { if (listener != null) listener.onChoisirOption(idx); });
                    panelCommandes.add(b);
                }
                addCancelButton();
            }
            case CHOIX_NOURRITURE -> {
                JLabel lbl = new JLabel("Nourriture :");
                lbl.setFont(ThemeDungeon.FONT_BOLD);
                lbl.setForeground(ThemeDungeon.ACCENT_GOLD);
                panelCommandes.add(lbl);

                List<Food> foods = combatModel.getNourrituresDisponibles();
                for (int i = 0; i < foods.size(); i++) {
                    final int idx = i;
                    Food f = foods.get(i);
                    JButton b = ThemeDungeon.createButton("[" + i + "] " + f.getNom()
                            + " (+" + f.getBonus() + " PV)", new Color(46, 134, 82), Color.WHITE);
                    b.setIcon(sprites.getIcon(sprites.keyForFood(f.getNom()), 20));
                    b.setFocusable(false);
                    b.addActionListener(e -> { if (listener != null) listener.onChoisirOption(idx); });
                    panelCommandes.add(b);
                }
                addCancelButton();
            }
            case TERMINE -> {
                JLabel lbl = new JLabel(combatModel.heroEstVivant()
                        ? "Victoire ! Tous les ennemis sont vaincus."
                        : "Defaite...");
                lbl.setFont(ThemeDungeon.FONT_HEADER);
                lbl.setForeground(combatModel.heroEstVivant() ? ThemeDungeon.ACCENT_GREEN : ThemeDungeon.ACCENT_RED);
                panelCommandes.add(lbl);

                JButton cont = ThemeDungeon.createButton("Continuer [Entree]",
                        ThemeDungeon.ACCENT_GOLD, ThemeDungeon.BG_DARK);
                cont.setFocusable(false);
                cont.addActionListener(e -> { if (listener != null) listener.onTerminerCombat(); });
                panelCommandes.add(cont);
            }
        }
        panelCommandes.revalidate();
        panelCommandes.repaint();
    }

    private void addCancelButton() {
        JButton cancel = ThemeDungeon.createButton("[Echap] Annuler", ThemeDungeon.BG_CARD_ALT, ThemeDungeon.TEXT_LIGHT);
        cancel.setFocusable(false);
        cancel.addActionListener(e -> { if (listener != null) listener.onAnnulerSousMenu(); });
        panelCommandes.add(cancel);
    }

    private static float easeOut(float t) {
        return 1f - (1f - t) * (1f - t);
    }

    private static float easeInOut(float t) {
        return t < 0.5f ? 2f * t * t : 1f - (float) Math.pow(-2f * t + 2f, 2) / 2f;
    }

    // ── Canvas 2D animé de l'arène de combat ──────────────────────────────────

    private final class ArenaCanvas extends JPanel {

        ArenaCanvas() {
            setBackground(ThemeDungeon.BG_DARK);
            setBorder(BorderFactory.createLineBorder(ThemeDungeon.BORDER_STONE, 1));

            MouseAdapter ma = new MouseAdapter() {
                @Override
                public void mouseMoved(MouseEvent e) {
                    updateHover(e.getX(), e.getY());
                }

                @Override
                public void mouseClicked(MouseEvent e) {
                    if (etat == EtatCombatUI.CHOIX_CIBLE && listener != null) {
                        int idx = findEnemyAt(e.getX(), e.getY());
                        if (idx >= 0) listener.onChoisirOption(idx);
                    }
                }
            };
            addMouseMotionListener(ma);
            addMouseListener(ma);
        }

        private int findEnemyAt(int mx, int my) {
            for (FighterVisual fv : enemyTeamVisuals) {
                if (!fv.alive || fv.enemyIndex < 0) continue;
                int half = Math.max(42, fv.screenSize / 2 + 12);
                if (Math.abs(mx - fv.screenCx) <= half && Math.abs(my - fv.screenCy) <= half) {
                    return fv.enemyIndex;
                }
            }
            return -1;
        }

        private void updateHover(int mx, int my) {
            int found = (etat == EtatCombatUI.CHOIX_CIBLE) ? findEnemyAt(mx, my) : -1;
            if (found != hoveredEnemyIdx) {
                hoveredEnemyIdx = found;
                setCursor(found >= 0
                        ? Cursor.getPredefinedCursor(Cursor.HAND_CURSOR)
                        : Cursor.getDefaultCursor());
                repaint();
            }
        }

        @Override
        protected void paintComponent(Graphics g) {
            super.paintComponent(g);
            Graphics2D g2 = (Graphics2D) g.create();
            g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            g2.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
            g2.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BILINEAR);

            int w = Math.max(200, getWidth());
            int h = Math.max(200, getHeight());
            double timeSec = System.currentTimeMillis() / 1000.0;

            if (cameraShake > 0.1f) {
                int sx = Math.round((float) (Math.random() - 0.5) * cameraShake * 2f);
                int sy = Math.round((float) (Math.random() - 0.5) * cameraShake * 2f);
                g2.translate(sx, sy);
            }

            // 1. Fond donjon : mur du fond en haut + sol continu sans quadrillage en bas
            int horizonY = Math.round(h * 0.40f);
            int tileSz = Math.max(64, Math.min(104, h / 5));

            BufferedImage murImg = sprites.getScaled("mur", tileSz);
            if (murImg != null) {
                g2.setPaint(new TexturePaint(murImg, new Rectangle2D.Float(0, 0, tileSz, tileSz)));
                g2.fillRect(0, 0, w, horizonY);
            } else {
                g2.setColor(new Color(38, 44, 58));
                g2.fillRect(0, 0, w, horizonY);
            }
            g2.setPaint(new GradientPaint(0, 0, new Color(10, 12, 18, 175),
                    0, horizonY, new Color(10, 12, 18, 70)));
            g2.fillRect(0, 0, w, horizonY);

            BufferedImage solImg = sprites.getScaled("sol", tileSz);
            if (solImg != null) {
                g2.setPaint(new TexturePaint(solImg, new Rectangle2D.Float(0, horizonY, tileSz, tileSz)));
                g2.fillRect(0, horizonY, w, h - horizonY);
            } else {
                g2.setColor(new Color(48, 44, 40));
                g2.fillRect(0, horizonY, w, h - horizonY);
            }

            // Ombre sous le mur du fond + projecteur central d'arène
            g2.setPaint(new GradientPaint(0, horizonY, new Color(0, 0, 0, 185),
                    0, horizonY + 48, new Color(0, 0, 0, 0)));
            g2.fillRect(0, horizonY, w, 48);

            g2.setPaint(new RadialGradientPaint(w * 0.5f, h * 0.66f, w * 0.48f,
                    new float[]{0f, 1f},
                    new Color[]{new Color(255, 224, 150, 28), new Color(10, 12, 18, 130)}));
            g2.fillRect(0, horizonY, w, h - horizonY);

            // Torches sur le mur du fond
            drawArenaTorch(g2, Math.round(w * 0.20f), Math.round(horizonY * 0.58f), timeSec);
            drawArenaTorch(g2, Math.round(w * 0.50f), Math.round(horizonY * 0.54f), timeSec + 1.2);
            drawArenaTorch(g2, Math.round(w * 0.80f), Math.round(horizonY * 0.58f), timeSec + 2.4);

            // 2. En-tête stylisé
            drawArenaHeader(g2, w);

            // 3. Calculer les positions écran de tous les combattants puis trier en profondeur Y
            int spriteSz = Math.max(82, Math.min(138, Math.round(h * 0.25f)));
            List<FighterVisual> all = new ArrayList<>(heroTeamVisuals.size() + enemyTeamVisuals.size());
            all.addAll(heroTeamVisuals);
            all.addAll(enemyTeamVisuals);

            for (FighterVisual fv : all) {
                fv.screenSize = spriteSz;
                fv.screenCx = Math.round(fv.curX * w);
                fv.screenCy = Math.round(fv.curY * h);
            }
            all.sort((a, b) -> Integer.compare(a.screenCy, b.screenCy));

            for (FighterVisual fv : all) {
                if (fv.fadeAlpha <= 0.02f) continue;
                drawFighter(g2, fv, timeSec);
            }

            // 4. Effet d'attaque actif (arc d'arme + nourriture de soin)
            if (activeStep != null) {
                drawActiveStepEffects(g2);
            }

            // 5. Étincelles & nombres flottants
            for (Spark sp : sparks) {
                float a = Math.max(0f, Math.min(1f, sp.life / sp.maxLife));
                g2.setColor(new Color(sp.color.getRed(), sp.color.getGreen(), sp.color.getBlue(), Math.round(a * 255)));
                g2.fillOval(Math.round(sp.x - sp.size * 0.5f), Math.round(sp.y - sp.size * 0.5f),
                        Math.round(sp.size), Math.round(sp.size));
            }
            for (FloatingText ft : floatingTexts) {
                float a = Math.max(0f, Math.min(1f, ft.life / ft.maxLife));
                g2.setFont(new Font("SansSerif", Font.BOLD, 18));
                FontMetrics fm = g2.getFontMetrics();
                int tw = fm.stringWidth(ft.text);
                int tx = Math.round(ft.x - tw * 0.5f);
                int ty = Math.round(ft.y);
                g2.setColor(new Color(0, 0, 0, Math.round(a * 210)));
                g2.drawString(ft.text, tx + 2, ty + 2);
                g2.setColor(new Color(ft.color.getRed(), ft.color.getGreen(), ft.color.getBlue(), Math.round(a * 255)));
                g2.drawString(ft.text, tx, ty);
            }

            g2.dispose();
        }

        private void drawArenaTorch(Graphics2D g2, int tx, int ty, double t) {
            float fl = 0.92f + 0.08f * (float) Math.sin(t * 10.5);
            float r = 115f * fl;
            g2.setPaint(new RadialGradientPaint(tx, ty + 20, r,
                    new float[]{0f, 0.5f, 1f},
                    new Color[]{
                        new Color(255, 174, 68, 72),
                        new Color(224, 108, 36, 26),
                        new Color(224, 108, 36, 0)
                    }));
            g2.fillOval(Math.round(tx - r), Math.round(ty + 20 - r), Math.round(r * 2), Math.round(r * 2));

            g2.setColor(new Color(88, 56, 32));
            g2.fillRect(tx - 3, ty, 6, 16);
            g2.setColor(new Color(255, 138, 34));
            g2.fillOval(tx - 7, ty - 14, 14, 16);
            g2.setColor(new Color(255, 240, 148));
            g2.fillOval(tx - 4, ty - 10, 8, 10);
        }

        private void drawArenaHeader(Graphics2D g2, int w) {
            g2.setFont(new Font("SansSerif", Font.BOLD, 18));
            String title = "COMBAT DANS LE DONJON";
            FontMetrics fm = g2.getFontMetrics();
            int tw = fm.stringWidth(title);
            g2.setColor(new Color(14, 16, 24, 185));
            g2.fillRoundRect(w / 2 - tw / 2 - 22, 10, tw + 44, 34, 12, 12);
            g2.setColor(ThemeDungeon.BORDER_GOLD);
            g2.drawRoundRect(w / 2 - tw / 2 - 22, 10, tw + 44, 34, 12, 12);
            g2.setColor(ThemeDungeon.ACCENT_GOLD);
            g2.drawString(title, w / 2 - tw / 2, 33);

            String sub = !nomsTraitres.isEmpty()
                    ? "Trahison ! " + String.join(", ", nomsTraitres) + " vous attaquent | Arme : " + armeEquipeeLabel
                    : "Arme equipee : " + armeEquipeeLabel;
            g2.setFont(ThemeDungeon.FONT_BOLD);
            FontMetrics fm2 = g2.getFontMetrics();
            int sw = fm2.stringWidth(sub);
            g2.setColor(!nomsTraitres.isEmpty() ? ThemeDungeon.ACCENT_RED : ThemeDungeon.TEXT_LIGHT);
            g2.drawString(sub, w / 2 - sw / 2, 60);
        }

        private void drawFighter(Graphics2D g2, FighterVisual fv, double timeSec) {
            int sz = fv.screenSize;
            int shakeX = (fv.shakeAmp > 0.2f)
                    ? Math.round((float) Math.sin(timeSec * 65.0) * fv.shakeAmp)
                    : 0;
            float idleBob = fv.alive ? (float) Math.sin(timeSec * 3.4 + fv.homeNormY * 5.0) * 3.0f : 0f;
            int cx = fv.screenCx + shakeX;
            int cy = Math.round(fv.screenCy + idleBob);
            boolean faceLeft = !fv.isHeroTeam;

            AffineTransform oldTx = g2.getTransform();
            java.awt.Composite oldComp = g2.getComposite();
            if (fv.fadeAlpha < 0.99f) {
                g2.setComposite(AlphaComposite.getInstance(AlphaComposite.SRC_OVER, fv.fadeAlpha));
            }

            // Anneau de sélection cible en mode CHOIX_CIBLE
            if (!fv.isHeroTeam && fv.alive && etat == EtatCombatUI.CHOIX_CIBLE) {
                boolean hovered = (fv.enemyIndex == hoveredEnemyIdx);
                float pulse = 0.75f + 0.25f * (float) Math.sin(timeSec * 6.0);
                g2.setColor(hovered
                        ? new Color(255, 224, 86, 235)
                        : new Color(224, 76, 84, Math.round(160 * pulse)));
                g2.setStroke(new BasicStroke(hovered ? 3.5f : 2.0f));
                g2.drawOval(cx - Math.round(sz * 0.42f), fv.screenCy + Math.round(sz * 0.22f),
                        Math.round(sz * 0.84f), Math.round(sz * 0.26f));
                g2.setStroke(new BasicStroke(1f));
            }

            // Ombre au sol
            g2.setColor(new Color(0, 0, 0, 145));
            int shW = Math.round(sz * 0.72f);
            g2.fillOval(cx - shW / 2, fv.screenCy + Math.round(sz * 0.26f), shW, Math.max(12, shW / 3));

            // Aura si changement d'arme
            if (fv.isHeroTeam && "HERO".equals(fv.pers.getNom()) && weaponEquipGlow > 0.05f) {
                float r = sz * 0.65f;
                g2.setPaint(new RadialGradientPaint(cx, cy, r,
                        new float[]{0f, 1f},
                        new Color[]{
                            new Color(246, 200, 76, Math.round(weaponEquipGlow * 120)),
                            new Color(246, 200, 76, 0)
                        }));
                g2.fillOval(Math.round(cx - r), Math.round(cy - r), Math.round(r * 2), Math.round(r * 2));
            }

            // Sprite du personnage (orienté vers l'équipe adverse)
            int drawSz = "allie".equals(fv.spriteKey) ? Math.round(sz * 0.78f) : sz;
            BufferedImage img = sprites.getScaled(fv.spriteKey, drawSz);
            if (img != null) {
                AffineTransform spTx = new AffineTransform(oldTx);
                spTx.translate(cx, cy);
                if (faceLeft) spTx.scale(-1.0, 1.0);
                g2.setTransform(spTx);
                g2.drawImage(img, -drawSz / 2, -drawSz / 2, drawSz, drawSz, null);

                // Flash d'impact rouge/blanc si touché
                if (fv.hitFlash > 0.05f) {
                    g2.setColor(new Color(255, 110, 90, Math.round(fv.hitFlash * 115)));
                    g2.fillOval(-drawSz / 3, -drawSz / 3, (drawSz * 2) / 3, (drawSz * 2) / 3);
                }
                g2.setTransform(oldTx);
            }

            // Arme tenue en main (pivotée et animée pendant la frappe !)
            if (fv.weapon != null && fv.alive) {
                double handX = cx + (faceLeft ? -drawSz * 0.34 : drawSz * 0.34);
                double handY = cy + drawSz * 0.06;
                double idleSway = Math.sin(timeSec * 3.0 + fv.homeNormY * 4.0) * 0.07;
                WeaponVisuals.drawWeaponInHand(g2, fv.weapon, handX, handY,
                        fv.weaponSwing + idleSway, faceLeft, sz / 74.0);
            }

            // Barre de PV, nom et nom de l'arme sous/sur le combattant
            int barW = Math.max(82, Math.round(sz * 0.92f));
            int barY = cy - Math.round(sz * 0.62f);
            Color barCol = fv.isHeroTeam ? ThemeDungeon.ACCENT_GREEN : ThemeDungeon.ACCENT_RED;
            if ("HERO".equals(fv.pers.getNom())) barCol = ThemeDungeon.ACCENT_BLUE;

            ThemeDungeon.drawHpBar(g2, cx - barW / 2, barY, barW, 9,
                    Math.round(fv.displayPv), fv.pers.getPvInit(), barCol);

            String title = (!fv.isHeroTeam && fv.enemyIndex >= 0 && fv.alive)
                    ? "[" + fv.enemyIndex + "] " + fv.pers.getNom()
                    : fv.pers.getNom();
            g2.setFont(new Font("SansSerif", Font.BOLD, 12));
            FontMetrics fm = g2.getFontMetrics();
            int tw = fm.stringWidth(title);
            g2.setColor(new Color(14, 16, 24, 210));
            g2.fillRoundRect(cx - tw / 2 - 6, barY - 19, tw + 12, 16, 6, 6);
            g2.setColor(fv.isTraitor ? ThemeDungeon.ACCENT_RED : ThemeDungeon.TEXT_LIGHT);
            g2.drawString(title, cx - tw / 2, barY - 7);

            String hpTxt = Math.round(fv.displayPv) + "/" + fv.pers.getPvInit() + " PV"
                    + (fv.weapon != null ? " · " + fv.weapon.getNom() : "");
            g2.setFont(new Font("SansSerif", Font.PLAIN, 10));
            FontMetrics fmSub = g2.getFontMetrics();
            int sw = fmSub.stringWidth(hpTxt);
            int subY = fv.screenCy + Math.round(sz * 0.56f);
            g2.setColor(new Color(14, 16, 24, 195));
            g2.fillRoundRect(cx - sw / 2 - 5, subY - 11, sw + 10, 14, 6, 6);
            g2.setColor(ThemeDungeon.TEXT_MUTED);
            g2.drawString(hpTxt, cx - sw / 2, subY);

            g2.setComposite(oldComp);
            g2.setTransform(oldTx);
        }

        private void drawActiveStepEffects(Graphics2D g2) {
            float p = Math.min(1.0f, activeStep.elapsed / activeStep.duration);
            if (activeStep.kind == CombatStep.Kind.ATTACK) {
                if (p >= 0.34f && p <= 0.68f) {
                    float sp = (p - 0.34f) / 0.34f;
                    FighterVisual tgt = activeStep.target;
                    boolean hitOnLeftSide = activeStep.attacker.isHeroTeam;
                    WeaponVisuals.drawSlashArc(g2, tgt.screenCx, tgt.screenCy,
                            tgt.screenSize * 0.56, hitOnLeftSide, activeStep.slashColor, sp);
                }
            } else if (activeStep.kind == CombatStep.Kind.HEAL) {
                FighterVisual tgt = activeStep.target;
                BufferedImage foodImg = sprites.getScaled(activeStep.foodKey, 46);
                if (foodImg != null) {
                    float rise = (1.0f - p) * 28f;
                    float alpha = (float) Math.sin(p * Math.PI);
                    java.awt.Composite old = g2.getComposite();
                    g2.setComposite(AlphaComposite.getInstance(AlphaComposite.SRC_OVER, Math.max(0f, Math.min(1f, alpha))));
                    g2.drawImage(foodImg, tgt.screenCx - 23, Math.round(tgt.screenCy - 40 - rise), null);
                    g2.setComposite(old);
                }
            }
        }
    }
}
