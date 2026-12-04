package vue;

import java.awt.BorderLayout;
import java.awt.CardLayout;
import java.awt.Color;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.GridLayout;
import java.awt.KeyEventDispatcher;
import java.awt.KeyboardFocusManager;
import java.awt.event.KeyEvent;
import java.awt.event.WindowAdapter;
import java.awt.event.WindowEvent;
import java.util.List;
import java.util.Map;
import javax.swing.BorderFactory;
import javax.swing.Box;
import javax.swing.BoxLayout;
import javax.swing.JButton;
import javax.swing.JFrame;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JProgressBar;
import javax.swing.JScrollPane;
import javax.swing.JTextPane;
import javax.swing.SwingConstants;
import javax.swing.text.BadLocationException;
import javax.swing.text.JTextComponent;
import javax.swing.text.SimpleAttributeSet;
import javax.swing.text.StyleConstants;
import javax.swing.text.StyledDocument;

import model.Model;
import model.Model.CaseRadar;
import model.maps.Direction;
import model.maps.Salle;
import model.personnages.Allie;
import model.personnages.Heros;
import model.sac.Arme;
import model.sac.Cle;
import model.sac.Food;
import model.sac.Item;
import model.sac.Tresor;

/**
 * Fenêtre principale Swing regroupant les écrans de configuration, d'exploration 2D fluide,
 * de combat animé et de fin de partie.
 */
public class FenetreJeu extends JFrame {

    public enum Ecran {
        SETUP,
        EXPLORATION,
        COMBAT,
        FIN
    }

    public enum ModeSac {
        NORMAL,
        MANGER,
        DEPOSER
    }

    public interface ExplorationListener {
        void onActionLettre(char touche);
        void onChoixSac(int index1Based);
        void onAnnulerModeSac();
        void onNouvellePartie();
    }

    public interface KeyHandler {
        boolean onKey(KeyEvent e, char lettre, int chiffre);
    }

    private final SpriteManager sprites = new SpriteManager();
    private final CardLayout cardLayout = new CardLayout();
    private final JPanel cards = new JPanel(cardLayout);

    private final PanneauSetup         panneauSetup   = new PanneauSetup(sprites);
    private final PanneauExploration2D panneauExplore = new PanneauExploration2D(sprites);
    private final PanneauCombat        panneauCombat  = new PanneauCombat(sprites);

    // Composants de l'écran d'exploration
    private final JLabel lblSalle      = new JLabel("Salle : -");
    private final JLabel lblPos        = new JLabel("Position : (-,-)");
    private final JLabel lblTresor     = new JLabel("Tresor : Non trouve");
    private final JProgressBar barPv   = new JProgressBar();
    private final JProgressBar barSac  = new JProgressBar();

    private final JLabel lblRadarHaut   = new JLabel();
    private final JLabel lblRadarBas    = new JLabel();
    private final JLabel lblRadarGauche = new JLabel();
    private final JLabel lblRadarDroite = new JLabel();

    private final JPanel panelSousPieds = new JPanel();
    private final JPanel panelSac       = new JPanel();
    private final JPanel panelAllies    = new JPanel();
    private final JLabel lblModeSac     = new JLabel(" ");
    private final JTextPane logPane     = new JTextPane();

    // Composants de l'écran de fin
    private final JLabel lblFinIcone = new JLabel("", SwingConstants.CENTER);
    private final JLabel lblFinTitre = new JLabel("", SwingConstants.CENTER);
    private final JLabel lblFinDesc  = new JLabel("", SwingConstants.CENTER);

    private Ecran ecranCourant = Ecran.SETUP;
    private ExplorationListener explorationListener;
    private KeyHandler keyHandler;
    private Runnable focusLostListener;

    public FenetreJeu() {
        super("IMAG DUNGEON - Aventure 2D");
        setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);
        setMinimumSize(new Dimension(1080, 740));
        setPreferredSize(new Dimension(1260, 830));

        cards.setBackground(ThemeDungeon.BG_DARK);
        cards.add(panneauSetup, Ecran.SETUP.name());
        cards.add(buildExplorationPanel(), Ecran.EXPLORATION.name());
        cards.add(panneauCombat, Ecran.COMBAT.name());
        cards.add(buildEndPanel(), Ecran.FIN.name());

        setContentPane(cards);
        pack();
        setLocationRelativeTo(null);

        addWindowFocusListener(new WindowAdapter() {
            @Override
            public void windowLostFocus(WindowEvent e) {
                if (focusLostListener != null) focusLostListener.run();
            }
        });

        installGlobalKeyDispatcher();
    }

    public SpriteManager        getSprites()        { return sprites; }
    public PanneauSetup         getPanneauSetup()   { return panneauSetup; }
    public PanneauExploration2D getPanneauExplore() { return panneauExplore; }
    public PanneauCombat        getPanneauCombat()  { return panneauCombat; }
    public Ecran                getEcranCourant()   { return ecranCourant; }

    public void setExplorationListener(ExplorationListener listener) {
        this.explorationListener = listener;
    }

    public void setKeyHandler(KeyHandler keyHandler) {
        this.keyHandler = keyHandler;
    }

    public void setFocusLostListener(Runnable focusLostListener) {
        this.focusLostListener = focusLostListener;
    }

    public void afficherEcran(Ecran ecran) {
        this.ecranCourant = ecran;
        cardLayout.show(cards, ecran.name());
        cards.revalidate();
        cards.repaint();
    }

    private JPanel buildExplorationPanel() {
        JPanel root = new JPanel(new BorderLayout(10, 10));
        root.setBackground(ThemeDungeon.BG_DARK);
        root.setBorder(BorderFactory.createEmptyBorder(10, 12, 10, 12));

        // ── Barre supérieure ──────────────────────────────────────────────────
        JPanel topBar = new JPanel(new BorderLayout(12, 0));
        topBar.setBackground(ThemeDungeon.BG_PANEL);
        topBar.setBorder(ThemeDungeon.panelBorder("HUD"));

        JPanel leftInfos = new JPanel(new FlowLayout(FlowLayout.LEFT, 18, 2));
        leftInfos.setOpaque(false);
        lblSalle.setFont(ThemeDungeon.FONT_HEADER);
        lblSalle.setForeground(ThemeDungeon.ACCENT_GOLD);
        lblPos.setFont(ThemeDungeon.FONT_BODY);
        lblPos.setForeground(ThemeDungeon.TEXT_LIGHT);
        lblTresor.setFont(ThemeDungeon.FONT_BOLD);
        lblTresor.setForeground(ThemeDungeon.TEXT_MUTED);
        lblTresor.setIcon(sprites.getIcon("tresor", 22));
        leftInfos.add(lblSalle);
        leftInfos.add(lblPos);
        leftInfos.add(lblTresor);

        JButton btnRestart = ThemeDungeon.createButton("Nouvelle partie",
                ThemeDungeon.BG_CARD_ALT, ThemeDungeon.TEXT_LIGHT);
        btnRestart.setFocusable(false);
        btnRestart.addActionListener(e -> {
            if (explorationListener != null) explorationListener.onNouvellePartie();
        });

        topBar.add(leftInfos, BorderLayout.CENTER);
        topBar.add(btnRestart, BorderLayout.EAST);
        root.add(topBar, BorderLayout.NORTH);

        // ── Centre : Vue 2D fluide sans quadrillage ───────────────────────────
        JPanel mapWrap = new JPanel(new BorderLayout());
        mapWrap.setBackground(ThemeDungeon.BG_DARK);
        mapWrap.setBorder(BorderFactory.createLineBorder(ThemeDungeon.BORDER_STONE, 1));
        mapWrap.add(panneauExplore, BorderLayout.CENTER);
        root.add(mapWrap, BorderLayout.CENTER);

        // ── Barre latérale droite ─────────────────────────────────────────────
        JPanel sidebar = new JPanel();
        sidebar.setLayout(new BoxLayout(sidebar, BoxLayout.Y_AXIS));
        sidebar.setBackground(ThemeDungeon.BG_DARK);
        sidebar.setPreferredSize(new Dimension(330, 0));

        sidebar.add(buildHeroCard());
        sidebar.add(Box.createVerticalStrut(8));
        sidebar.add(buildRadarCard());
        sidebar.add(Box.createVerticalStrut(8));
        sidebar.add(buildSousPiedsCard());
        sidebar.add(Box.createVerticalStrut(8));
        sidebar.add(buildSacCard());
        sidebar.add(Box.createVerticalStrut(8));
        sidebar.add(buildAlliesCard());

        JScrollPane sideScroll = new JScrollPane(sidebar);
        sideScroll.setBorder(null);
        sideScroll.setPreferredSize(new Dimension(346, 0));
        sideScroll.getViewport().setBackground(ThemeDungeon.BG_DARK);
        sideScroll.getVerticalScrollBar().setUnitIncrement(14);
        root.add(sideScroll, BorderLayout.EAST);

        // ── Bas : commandes clavier + journal ─────────────────────────────────
        JPanel bottom = new JPanel(new BorderLayout(8, 8));
        bottom.setOpaque(false);
        bottom.setPreferredSize(new Dimension(0, 155));

        bottom.add(buildControlsBar(), BorderLayout.NORTH);

        logPane.setEditable(false);
        logPane.setFocusable(false);
        logPane.setBackground(new Color(16, 18, 25));
        logPane.setForeground(ThemeDungeon.TEXT_LIGHT);
        logPane.setFont(ThemeDungeon.FONT_MONO);
        JScrollPane logScroll = new JScrollPane(logPane);
        logScroll.setBorder(BorderFactory.createLineBorder(ThemeDungeon.BORDER_STONE, 1));
        bottom.add(logScroll, BorderLayout.CENTER);

        root.add(bottom, BorderLayout.SOUTH);
        return root;
    }

    private JPanel buildHeroCard() {
        JPanel card = new JPanel(new BorderLayout(10, 6));
        card.setBackground(ThemeDungeon.BG_PANEL);
        card.setBorder(ThemeDungeon.cardBorder(ThemeDungeon.ACCENT_BLUE));
        card.setMaximumSize(new Dimension(Integer.MAX_VALUE, 90));

        card.add(new JLabel(sprites.getIcon("hero", 54)), BorderLayout.WEST);

        JPanel bars = new JPanel(new GridLayout(2, 1, 0, 6));
        bars.setOpaque(false);

        barPv.setStringPainted(true);
        barPv.setForeground(ThemeDungeon.ACCENT_GREEN);
        barPv.setBackground(ThemeDungeon.BG_DARK);
        barPv.setFont(ThemeDungeon.FONT_SMALL);

        barSac.setStringPainted(true);
        barSac.setForeground(ThemeDungeon.ACCENT_GOLD);
        barSac.setBackground(ThemeDungeon.BG_DARK);
        barSac.setFont(ThemeDungeon.FONT_SMALL);

        bars.add(barPv);
        bars.add(barSac);
        card.add(bars, BorderLayout.CENTER);
        return card;
    }

    private JPanel buildRadarCard() {
        JPanel card = new JPanel(new BorderLayout(4, 6));
        card.setBackground(ThemeDungeon.BG_PANEL);
        card.setBorder(ThemeDungeon.cardBorder(ThemeDungeon.BORDER_STONE));
        card.setMaximumSize(new Dimension(Integer.MAX_VALUE, 118));

        JLabel title = new JLabel("RADAR (alentours)");
        title.setFont(ThemeDungeon.FONT_BOLD);
        title.setForeground(ThemeDungeon.ACCENT_GOLD);
        card.add(title, BorderLayout.NORTH);

        JPanel grid = new JPanel(new GridLayout(4, 1, 2, 2));
        grid.setOpaque(false);
        for (JLabel lbl : new JLabel[]{lblRadarHaut, lblRadarBas, lblRadarGauche, lblRadarDroite}) {
            lbl.setFont(ThemeDungeon.FONT_SMALL);
            lbl.setForeground(ThemeDungeon.TEXT_LIGHT);
            grid.add(lbl);
        }
        card.add(grid, BorderLayout.CENTER);
        return card;
    }

    private JPanel buildSousPiedsCard() {
        JPanel card = new JPanel(new BorderLayout(4, 6));
        card.setBackground(ThemeDungeon.BG_PANEL);
        card.setBorder(ThemeDungeon.cardBorder(ThemeDungeon.BORDER_STONE));
        card.setMaximumSize(new Dimension(Integer.MAX_VALUE, 118));

        JLabel title = new JLabel("SOUS TES PIEDS ([H] Ramasser)");
        title.setFont(ThemeDungeon.FONT_BOLD);
        title.setForeground(ThemeDungeon.ACCENT_GOLD);
        card.add(title, BorderLayout.NORTH);

        panelSousPieds.setLayout(new BoxLayout(panelSousPieds, BoxLayout.Y_AXIS));
        panelSousPieds.setOpaque(false);
        card.add(panelSousPieds, BorderLayout.CENTER);
        return card;
    }

    private JPanel buildSacCard() {
        JPanel card = new JPanel(new BorderLayout(4, 6));
        card.setBackground(ThemeDungeon.BG_PANEL);
        card.setBorder(ThemeDungeon.cardBorder(ThemeDungeon.BORDER_STONE));

        JPanel top = new JPanel(new GridLayout(2, 1, 0, 2));
        top.setOpaque(false);
        JLabel title = new JLabel("SAC ([L] Voir | [K] Manger | [P] Deposer)");
        title.setFont(ThemeDungeon.FONT_BOLD);
        title.setForeground(ThemeDungeon.ACCENT_GOLD);
        lblModeSac.setFont(ThemeDungeon.FONT_SMALL);
        lblModeSac.setForeground(ThemeDungeon.ACCENT_AMBER);
        top.add(title);
        top.add(lblModeSac);

        panelSac.setLayout(new BoxLayout(panelSac, BoxLayout.Y_AXIS));
        panelSac.setOpaque(false);

        card.add(top, BorderLayout.NORTH);
        card.add(panelSac, BorderLayout.CENTER);
        return card;
    }

    private JPanel buildAlliesCard() {
        JPanel card = new JPanel(new BorderLayout(4, 6));
        card.setBackground(ThemeDungeon.BG_PANEL);
        card.setBorder(ThemeDungeon.cardBorder(ThemeDungeon.BORDER_STONE));

        JLabel title = new JLabel("ALLIES ([J] Voir)");
        title.setFont(ThemeDungeon.FONT_BOLD);
        title.setForeground(ThemeDungeon.ACCENT_GREEN);
        card.add(title, BorderLayout.NORTH);

        panelAllies.setLayout(new BoxLayout(panelAllies, BoxLayout.Y_AXIS));
        panelAllies.setOpaque(false);
        card.add(panelAllies, BorderLayout.CENTER);
        return card;
    }

    private JPanel buildControlsBar() {
        JPanel bar = new JPanel(new FlowLayout(FlowLayout.CENTER, 8, 4));
        bar.setBackground(ThemeDungeon.BG_PANEL);
        bar.setBorder(BorderFactory.createLineBorder(ThemeDungeon.BORDER_STONE, 1));

        JLabel moveHint = new JLabel("Marcher (toutes directions) : Z / S / Q / D, Fleches ou Maintenir Clic Souris");
        moveHint.setFont(ThemeDungeon.FONT_SMALL);
        moveHint.setForeground(ThemeDungeon.ACCENT_GOLD);
        bar.add(moveHint);

        addKeyBtn(bar, 'H', "H: Ramasser", new Color(46, 126, 78));
        addKeyBtn(bar, 'K', "K: Manger", new Color(160, 112, 36));
        addKeyBtn(bar, 'P', "P: Deposer", new Color(138, 72, 62));
        addKeyBtn(bar, 'L', "L: Sac", ThemeDungeon.BG_CARD_ALT);
        addKeyBtn(bar, 'J', "J: Allies", ThemeDungeon.BG_CARD_ALT);
        return bar;
    }

    private void addKeyBtn(JPanel parent, char key, String label, Color bg) {
        JButton btn = ThemeDungeon.createButton(label, bg, Color.WHITE);
        btn.setFont(ThemeDungeon.FONT_SMALL);
        btn.setFocusable(false);
        btn.addActionListener(e -> {
            if (explorationListener != null) explorationListener.onActionLettre(key);
        });
        parent.add(btn);
    }

    private JPanel buildEndPanel() {
        JPanel p = new JPanel(new BorderLayout(16, 16));
        p.setBackground(ThemeDungeon.BG_DARK);
        p.setBorder(BorderFactory.createEmptyBorder(60, 60, 60, 60));

        JPanel center = new JPanel();
        center.setLayout(new BoxLayout(center, BoxLayout.Y_AXIS));
        center.setBackground(ThemeDungeon.BG_PANEL);
        center.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createLineBorder(ThemeDungeon.BORDER_GOLD, 2),
                BorderFactory.createEmptyBorder(32, 32, 32, 32)));

        lblFinIcone.setAlignmentX(CENTER_ALIGNMENT);
        lblFinTitre.setFont(new java.awt.Font("SansSerif", java.awt.Font.BOLD, 30));
        lblFinTitre.setAlignmentX(CENTER_ALIGNMENT);
        lblFinDesc.setFont(ThemeDungeon.FONT_HEADER);
        lblFinDesc.setForeground(ThemeDungeon.TEXT_LIGHT);
        lblFinDesc.setAlignmentX(CENTER_ALIGNMENT);

        JPanel btns = new JPanel(new FlowLayout(FlowLayout.CENTER, 16, 8));
        btns.setOpaque(false);
        JButton btnReplay = ThemeDungeon.createButton("Rejouer [Entree]",
                new Color(44, 134, 82), Color.WHITE);
        btnReplay.setFocusable(false);
        btnReplay.addActionListener(e -> {
            if (explorationListener != null) explorationListener.onNouvellePartie();
        });
        JButton btnQuit = ThemeDungeon.createButton("Quitter",
                new Color(148, 48, 56), Color.WHITE);
        btnQuit.setFocusable(false);
        btnQuit.addActionListener(e -> System.exit(0));
        btns.add(btnReplay);
        btns.add(btnQuit);

        center.add(Box.createVerticalGlue());
        center.add(lblFinIcone);
        center.add(Box.createVerticalStrut(16));
        center.add(lblFinTitre);
        center.add(Box.createVerticalStrut(10));
        center.add(lblFinDesc);
        center.add(Box.createVerticalStrut(24));
        center.add(btns);
        center.add(Box.createVerticalGlue());

        p.add(center, BorderLayout.CENTER);
        return p;
    }

    public void afficherFinDePartie(boolean victoire, Heros hero) {
        if (victoire) {
            lblFinIcone.setIcon(sprites.getIcon("tresor", 112));
            lblFinTitre.setText("VICTOIRE !");
            lblFinTitre.setForeground(ThemeDungeon.ACCENT_GREEN);
            lblFinDesc.setText("Tu as ouvert la porte scellee avec le Tresor et tu t'es echappe ! (PV restants : "
                    + hero.getPv() + "/" + hero.getPvInit() + ")");
        } else {
            lblFinIcone.setIcon(sprites.getIcon("monstre_minotaur", 112));
            lblFinTitre.setText("GAME OVER");
            lblFinTitre.setForeground(ThemeDungeon.ACCENT_RED);
            lblFinDesc.setText("Le heros est tombe dans le donjon... Essaie encore !");
        }
        afficherEcran(Ecran.FIN);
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

    public void rafraichirExploration(Model model, ModeSac modeSac) {
        if (model == null) return;

        Salle salle = model.getSalleCourante();
        Heros hero = model.getHeros();

        lblSalle.setText("Salle : " + salle.getSalleNom());
        lblPos.setText("Position : (" + hero.getPosition().getX() + "," + hero.getPosition().getY() + ")");
        if (hero.possedeTresor()) {
            lblTresor.setText("Tresor : Recupere !");
            lblTresor.setForeground(ThemeDungeon.ACCENT_GOLD);
        } else {
            lblTresor.setText("Tresor : Non trouve");
            lblTresor.setForeground(ThemeDungeon.TEXT_MUTED);
        }

        barPv.setMaximum(Math.max(1, hero.getPvInit()));
        barPv.setValue(hero.getPv());
        barPv.setString("PV : " + hero.getPv() + " / " + hero.getPvInit());

        barSac.setMaximum(Math.max(1, hero.getSac().getCapacity()));
        barSac.setValue(hero.getSac().getFullness());
        barSac.setString("Sac : " + hero.getSac().getFullness() + " / " + hero.getSac().getCapacity());

        // Radar
        Map<Direction, CaseRadar> radar = model.analyserRadar();
        setRadarLabel(lblRadarHaut,   "HAUT [Z]",   radar.get(Direction.HAUT));
        setRadarLabel(lblRadarBas,    "BAS [S]",    radar.get(Direction.BAS));
        setRadarLabel(lblRadarGauche, "GAUCHE [Q]", radar.get(Direction.GAUCHE));
        setRadarLabel(lblRadarDroite, "DROITE [D]", radar.get(Direction.DROITE));

        // Sous tes pieds
        panelSousPieds.removeAll();
        List<Item> sousPieds = model.getObjetsSousPieds();
        if (sousPieds.isEmpty()) {
            JLabel none = new JLabel("Aucun objet sur cette case.");
            none.setFont(ThemeDungeon.FONT_SMALL);
            none.setForeground(ThemeDungeon.TEXT_MUTED);
            panelSousPieds.add(none);
        } else {
            for (Item it : sousPieds) {
                JLabel itemLbl = new JLabel(formatItemCourt(it),
                        sprites.getIcon(sprites.keyForItem(it), 22), SwingConstants.LEFT);
                itemLbl.setFont(ThemeDungeon.FONT_SMALL);
                itemLbl.setForeground(ThemeDungeon.ACCENT_GREEN);
                panelSousPieds.add(itemLbl);
            }
            JButton btnTake = ThemeDungeon.createButton("[H] Ramasser", new Color(46, 126, 78), Color.WHITE);
            btnTake.setFont(ThemeDungeon.FONT_SMALL);
            btnTake.setFocusable(false);
            btnTake.addActionListener(e -> {
                if (explorationListener != null) explorationListener.onActionLettre('H');
            });
            panelSousPieds.add(Box.createVerticalStrut(4));
            panelSousPieds.add(btnTake);
        }

        // Sac
        panelSac.removeAll();
        if (modeSac == ModeSac.MANGER) {
            lblModeSac.setText("MANGER : appuie 1..N (ou clique), Echap pour annuler");
            lblModeSac.setForeground(ThemeDungeon.ACCENT_GREEN);
        } else if (modeSac == ModeSac.DEPOSER) {
            lblModeSac.setText("DEPOSER : appuie 1..N (ou clique), Echap pour annuler");
            lblModeSac.setForeground(ThemeDungeon.ACCENT_AMBER);
        } else {
            lblModeSac.setText(" ");
        }

        List<Item> sacItems = hero.getSac().getSAC();
        if (sacItems.isEmpty()) {
            JLabel vide = new JLabel("Sac vide.");
            vide.setFont(ThemeDungeon.FONT_SMALL);
            vide.setForeground(ThemeDungeon.TEXT_MUTED);
            panelSac.add(vide);
        } else {
            for (int i = 0; i < sacItems.size(); i++) {
                final int idx1 = i + 1;
                Item it = sacItems.get(i);
                JPanel row = new JPanel(new BorderLayout(6, 0));
                row.setBackground(ThemeDungeon.BG_CARD);
                row.setBorder(BorderFactory.createEmptyBorder(3, 6, 3, 6));
                row.setMaximumSize(new Dimension(Integer.MAX_VALUE, 32));

                String text = idx1 + ". " + formatItemCourt(it);
                if (modeSac != ModeSac.NORMAL) {
                    boolean actionable = (modeSac == ModeSac.DEPOSER) || (it instanceof Food);
                    JButton actBtn = ThemeDungeon.createButton(text,
                            actionable ? new Color(56, 98, 152) : ThemeDungeon.BG_CARD,
                            actionable ? Color.WHITE : ThemeDungeon.TEXT_MUTED);
                    actBtn.setHorizontalAlignment(SwingConstants.LEFT);
                    actBtn.setIcon(sprites.getIcon(sprites.keyForItem(it), 20));
                    actBtn.setFont(ThemeDungeon.FONT_SMALL);
                    actBtn.setFocusable(false);
                    actBtn.addActionListener(e -> {
                        if (explorationListener != null) explorationListener.onChoixSac(idx1);
                    });
                    row.add(actBtn, BorderLayout.CENTER);
                } else {
                    JLabel lbl = new JLabel(text, sprites.getIcon(sprites.keyForItem(it), 20), SwingConstants.LEFT);
                    lbl.setFont(ThemeDungeon.FONT_SMALL);
                    lbl.setForeground(ThemeDungeon.TEXT_LIGHT);
                    row.add(lbl, BorderLayout.CENTER);
                }
                panelSac.add(row);
                panelSac.add(Box.createVerticalStrut(3));
            }
            if (modeSac != ModeSac.NORMAL) {
                JButton cancel = ThemeDungeon.createButton("[Echap] Annuler",
                        ThemeDungeon.BG_CARD_ALT, ThemeDungeon.TEXT_LIGHT);
                cancel.setFont(ThemeDungeon.FONT_SMALL);
                cancel.setFocusable(false);
                cancel.addActionListener(e -> {
                    if (explorationListener != null) explorationListener.onAnnulerModeSac();
                });
                panelSac.add(cancel);
            }
        }

        // Alliés
        panelAllies.removeAll();
        List<Allie> allies = hero.getAllieHeros();
        if (allies.isEmpty()) {
            JLabel aucun = new JLabel("Aucun allie pour le moment.");
            aucun.setFont(ThemeDungeon.FONT_SMALL);
            aucun.setForeground(ThemeDungeon.TEXT_MUTED);
            panelAllies.add(aucun);
        } else {
            for (Allie a : allies) {
                String armeNom = (a.getArme() != null)
                        ? a.getArme().getNom() + " (" + a.getArme().getDegat() + " dmg)"
                        : "Aucune";
                JLabel lbl = new JLabel(a.getNom() + " | PV: " + a.getPv() + "/" + a.getPvInit() + " | " + armeNom,
                        sprites.getIcon("allie", 20), SwingConstants.LEFT);
                lbl.setFont(ThemeDungeon.FONT_SMALL);
                lbl.setForeground(ThemeDungeon.TEXT_LIGHT);
                panelAllies.add(lbl);
                panelAllies.add(Box.createVerticalStrut(3));
            }
        }

        revalidate();
        repaint();
    }

    private void setRadarLabel(JLabel lbl, String prefix, CaseRadar cr) {
        if (cr == null) return;
        switch (cr.type()) {
            case LIBRE -> {
                lbl.setText(prefix + " : LIBRE");
                lbl.setForeground(ThemeDungeon.ACCENT_GREEN);
            }
            case PORTE_OUVERTE -> {
                lbl.setText(prefix + " : Porte ouverte");
                lbl.setForeground(ThemeDungeon.ACCENT_GREEN);
            }
            case PORTE_VERROUILLEE -> {
                lbl.setText(prefix + " : Porte verrouillee");
                lbl.setForeground(ThemeDungeon.ACCENT_RED);
            }
            case MUR -> {
                lbl.setText(prefix + " : MUR");
                lbl.setForeground(ThemeDungeon.TEXT_MUTED);
            }
            case OCCUPEE -> {
                lbl.setText(prefix + " : " + String.join(", ", cr.noms()));
                lbl.setForeground(ThemeDungeon.ACCENT_AMBER);
            }
        }
    }

    private String formatItemCourt(Item it) {
        if (it instanceof Food f)  return f.getNom() + " (+" + f.getBonus() + " PV, taille " + f.getSize() + ")";
        if (it instanceof Arme a)  return a.getNom() + " (" + a.getDegat() + " dmg, taille " + a.getSize() + ")";
        if (it instanceof Cle c)   return c.getNom() + " (cle " + c.getCleId() + ", taille " + c.getSize() + ")";
        if (it instanceof Tresor)  return "TRESOR (taille " + it.getSize() + ")";
        return it.getNom();
    }

    private void installGlobalKeyDispatcher() {
        KeyboardFocusManager.getCurrentKeyboardFocusManager().addKeyEventDispatcher(new KeyEventDispatcher() {
            @Override
            public boolean dispatchKeyEvent(KeyEvent e) {
                int id = e.getID();
                if ((id != KeyEvent.KEY_PRESSED && id != KeyEvent.KEY_RELEASED) || !isActive()) {
                    return false;
                }
                if (keyHandler == null) return false;

                java.awt.Component focusOwner = KeyboardFocusManager.getCurrentKeyboardFocusManager().getFocusOwner();
                if (id == KeyEvent.KEY_PRESSED
                        && focusOwner instanceof JTextComponent
                        && e.getKeyCode() != KeyEvent.VK_ESCAPE) {
                    return false;
                }

                char lettre = resolveLettre(e);
                int chiffre = resolveChiffre(e);
                return keyHandler.onKey(e, lettre, chiffre);
            }
        });
    }

    private char resolveLettre(KeyEvent e) {
        char c = Character.toUpperCase(e.getKeyChar());
        if (c >= 'A' && c <= 'Z') {
            return c;
        }
        return switch (e.getKeyCode()) {
            case KeyEvent.VK_Z -> 'Z';
            case KeyEvent.VK_S -> 'S';
            case KeyEvent.VK_Q -> 'Q';
            case KeyEvent.VK_D -> 'D';
            case KeyEvent.VK_H -> 'H';
            case KeyEvent.VK_K -> 'K';
            case KeyEvent.VK_P -> 'P';
            case KeyEvent.VK_L -> 'L';
            case KeyEvent.VK_J -> 'J';
            default -> '\0';
        };
    }

    private int resolveChiffre(KeyEvent e) {
        char c = e.getKeyChar();
        if (c >= '0' && c <= '9') {
            return c - '0';
        }
        int kc = e.getKeyCode();
        if (kc >= KeyEvent.VK_0 && kc <= KeyEvent.VK_9) {
            return kc - KeyEvent.VK_0;
        }
        if (kc >= KeyEvent.VK_NUMPAD0 && kc <= KeyEvent.VK_NUMPAD9) {
            return kc - KeyEvent.VK_NUMPAD0;
        }
        return switch (c) {
            case '&' -> 1;
            case 'é' -> 2;
            case '"' -> 3;
            case '\'' -> 4;
            case '(' -> 5;
            case '-' -> 6;
            case 'è' -> 7;
            case '_' -> 8;
            case 'ç' -> 9;
            case 'à' -> 0;
            default -> -1;
        };
    }
}
