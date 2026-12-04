package vue;

import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Component;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.GridBagConstraints;
import java.awt.GridBagLayout;
import java.awt.GridLayout;
import java.awt.Insets;
import java.io.File;
import javax.swing.BorderFactory;
import javax.swing.ButtonGroup;
import javax.swing.JButton;
import javax.swing.JFileChooser;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JRadioButton;
import javax.swing.JSpinner;
import javax.swing.JTextField;
import javax.swing.SpinnerNumberModel;
import javax.swing.SwingConstants;
import javax.swing.filechooser.FileNameExtensionFilter;

/**
 * Écran graphique de configuration de la partie (carte, PV du héros, PV des monstres, sac).
 */
public class PanneauSetup extends JPanel {

    public interface SetupListener {
        void onDemarrerPartie(String cheminCarte, int pvHeros, int pvMonstres, int capaciteSac);
    }

    private final SpriteManager sprites;
    private SetupListener listener;

    private final JRadioButton rbFacile    = new JRadioButton("1. Facile (Petite carte, 1 monstre, allie loyal)");
    private final JRadioButton rbMoyenne   = new JRadioButton("2. Moyenne (Carte standard, 2 monstres)");
    private final JRadioButton rbDifficile = new JRadioButton("3. Difficile (Labyrinthe, 3 monstres, trahison)");
    private final JRadioButton rbCustom    = new JRadioButton("4. Maison personnalisee (fichier .txt)");

    private final JTextField champChemin   = new JTextField("./maisons/MaisonFacile.txt", 24);
    private final JButton    btnParcourir  = ThemeDungeon.createButton("Parcourir...", ThemeDungeon.BG_CARD_ALT, ThemeDungeon.TEXT_LIGHT);

    private final JSpinner spPvHeros    = new JSpinner(new SpinnerNumberModel(40, 1, 9999, 5));
    private final JSpinner spPvMonstres = new JSpinner(new SpinnerNumberModel(20, 1, 9999, 5));
    private final JSpinner spSac        = new JSpinner(new SpinnerNumberModel(4, 1, 99, 1));

    private final JLabel lblErreur = new JLabel(" ", SwingConstants.CENTER);
    private final JButton btnStart = ThemeDungeon.createButton("Commencer l'aventure [Entree]",
            new Color(44, 134, 82), Color.WHITE);

    public PanneauSetup(SpriteManager sprites) {
        this.sprites = sprites;
        setLayout(new BorderLayout(16, 16));
        setBackground(ThemeDungeon.BG_DARK);
        setBorder(BorderFactory.createEmptyBorder(24, 36, 24, 36));

        add(buildHeader(), BorderLayout.NORTH);
        add(buildForm(), BorderLayout.CENTER);
        add(buildFooter(), BorderLayout.SOUTH);

        selectionnerMaison(1);
    }

    public void setSetupListener(SetupListener listener) {
        this.listener = listener;
    }

    private JPanel buildHeader() {
        JPanel p = new JPanel(new BorderLayout(12, 10));
        p.setOpaque(false);

        JPanel iconsRow = new JPanel(new FlowLayout(FlowLayout.CENTER, 20, 4));
        iconsRow.setOpaque(false);
        iconsRow.add(new JLabel(sprites.getIcon("hero", 64)));
        iconsRow.add(new JLabel(sprites.getIcon("porte_scellee", 64)));
        iconsRow.add(new JLabel(sprites.getIcon("tresor", 64)));
        iconsRow.add(new JLabel(sprites.getIcon("monstre_minotaur", 64)));

        JLabel title = new JLabel("IMAG DUNGEON", SwingConstants.CENTER);
        title.setFont(new java.awt.Font("SansSerif", java.awt.Font.BOLD, 30));
        title.setForeground(ThemeDungeon.ACCENT_GOLD);

        JLabel sub = new JLabel("Explorez le donjon, recrutez des allies, trouvez le Tresor et echappez-vous !",
                SwingConstants.CENTER);
        sub.setFont(ThemeDungeon.FONT_BODY);
        sub.setForeground(ThemeDungeon.TEXT_MUTED);

        JPanel texts = new JPanel(new GridLayout(2, 1, 0, 4));
        texts.setOpaque(false);
        texts.add(title);
        texts.add(sub);

        p.add(iconsRow, BorderLayout.NORTH);
        p.add(texts, BorderLayout.CENTER);
        return p;
    }

    private JPanel buildForm() {
        JPanel centerWrap = new JPanel(new GridBagLayout());
        centerWrap.setOpaque(false);

        JPanel card = new JPanel(new GridLayout(1, 2, 20, 0));
        card.setOpaque(false);
        card.setPreferredSize(new Dimension(780, 320));

        // Left: Choix de la maison
        JPanel mapPanel = new JPanel(new GridLayout(6, 1, 6, 8));
        mapPanel.setBackground(ThemeDungeon.BG_PANEL);
        mapPanel.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createLineBorder(ThemeDungeon.BORDER_STONE, 1),
                BorderFactory.createEmptyBorder(16, 18, 16, 18)));

        JLabel mapTitle = new JLabel("Choix de la Maison (touches 1 - 4)");
        mapTitle.setFont(ThemeDungeon.FONT_HEADER);
        mapTitle.setForeground(ThemeDungeon.ACCENT_GOLD);
        mapPanel.add(mapTitle);

        ButtonGroup grp = new ButtonGroup();
        JRadioButton[] radios = {rbFacile, rbMoyenne, rbDifficile, rbCustom};
        for (int i = 0; i < radios.length; i++) {
            final int idx = i + 1;
            JRadioButton rb = radios[i];
            rb.setOpaque(false);
            rb.setForeground(ThemeDungeon.TEXT_LIGHT);
            rb.setFont(ThemeDungeon.FONT_BODY);
            rb.setFocusPainted(false);
            grp.add(rb);
            rb.addActionListener(e -> selectionnerMaison(idx));
            mapPanel.add(rb);
        }

        JPanel customRow = new JPanel(new BorderLayout(8, 0));
        customRow.setOpaque(false);
        champChemin.setBackground(ThemeDungeon.BG_CARD);
        champChemin.setForeground(ThemeDungeon.TEXT_LIGHT);
        champChemin.setCaretColor(ThemeDungeon.TEXT_LIGHT);
        champChemin.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createLineBorder(ThemeDungeon.BORDER_STONE),
                BorderFactory.createEmptyBorder(4, 8, 4, 8)));
        btnParcourir.addActionListener(e -> choisirFichier());
        customRow.add(champChemin, BorderLayout.CENTER);
        customRow.add(btnParcourir, BorderLayout.EAST);
        mapPanel.add(customRow);

        // Right: Configuration des attributs
        JPanel statsPanel = new JPanel(new GridBagLayout());
        statsPanel.setBackground(ThemeDungeon.BG_PANEL);
        statsPanel.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createLineBorder(ThemeDungeon.BORDER_STONE, 1),
                BorderFactory.createEmptyBorder(16, 18, 16, 18)));

        GridBagConstraints gbc = new GridBagConstraints();
        gbc.insets = new Insets(8, 6, 8, 6);
        gbc.fill = GridBagConstraints.HORIZONTAL;
        gbc.weightx = 1.0;

        JLabel statsTitle = new JLabel("Attributs de la partie");
        statsTitle.setFont(ThemeDungeon.FONT_HEADER);
        statsTitle.setForeground(ThemeDungeon.ACCENT_GOLD);
        gbc.gridx = 0; gbc.gridy = 0; gbc.gridwidth = 2;
        statsPanel.add(statsTitle, gbc);

        addStatRow(statsPanel, gbc, 1, "hero", "Points de vie du Heros :", spPvHeros);
        addStatRow(statsPanel, gbc, 2, "monstre_orc", "Points de vie des Monstres :", spPvMonstres);
        addStatRow(statsPanel, gbc, 3, "tresor", "Capacite du Sac :", spSac);

        JLabel controlsHint = new JLabel(
                "<html><span style='color:#A4ACC0'>Controles en jeu : <b>Z/S/Q/D</b> deplacer, "
                + "<b>H</b> ramasser, <b>K</b> manger, <b>P</b> deposer, <b>L</b> sac, <b>J</b> allies</span></html>");
        controlsHint.setFont(ThemeDungeon.FONT_SMALL);
        gbc.gridx = 0; gbc.gridy = 4; gbc.gridwidth = 2;
        statsPanel.add(controlsHint, gbc);

        card.add(mapPanel);
        card.add(statsPanel);
        centerWrap.add(card);
        return centerWrap;
    }

    private void addStatRow(JPanel panel, GridBagConstraints gbc, int row,
                            String spriteKey, String label, JSpinner spinner) {
        gbc.gridwidth = 1;
        gbc.gridy = row;

        JPanel lblWrap = new JPanel(new FlowLayout(FlowLayout.LEFT, 8, 0));
        lblWrap.setOpaque(false);
        lblWrap.add(new JLabel(sprites.getIcon(spriteKey, 28)));
        JLabel lbl = new JLabel(label);
        lbl.setFont(ThemeDungeon.FONT_BODY);
        lbl.setForeground(ThemeDungeon.TEXT_LIGHT);
        lblWrap.add(lbl);

        gbc.gridx = 0; gbc.weightx = 0.7;
        panel.add(lblWrap, gbc);

        styleSpinner(spinner);
        gbc.gridx = 1; gbc.weightx = 0.3;
        panel.add(spinner, gbc);
    }

    private void styleSpinner(JSpinner spinner) {
        spinner.setPreferredSize(new Dimension(90, 32));
        Component editor = spinner.getEditor();
        if (editor instanceof JSpinner.DefaultEditor de) {
            de.getTextField().setBackground(ThemeDungeon.BG_CARD);
            de.getTextField().setForeground(ThemeDungeon.TEXT_LIGHT);
            de.getTextField().setCaretColor(ThemeDungeon.TEXT_LIGHT);
            de.getTextField().setFont(ThemeDungeon.FONT_BOLD);
        }
    }

    private JPanel buildFooter() {
        JPanel p = new JPanel(new BorderLayout(8, 10));
        p.setOpaque(false);

        lblErreur.setFont(ThemeDungeon.FONT_BOLD);
        lblErreur.setForeground(ThemeDungeon.ACCENT_RED);

        JPanel btnRow = new JPanel(new FlowLayout(FlowLayout.CENTER));
        btnRow.setOpaque(false);
        btnStart.setPreferredSize(new Dimension(280, 44));
        btnStart.addActionListener(e -> soumettre());
        btnRow.add(btnStart);

        p.add(lblErreur, BorderLayout.NORTH);
        p.add(btnRow, BorderLayout.CENTER);
        return p;
    }

    public void selectionnerMaison(int choix) {
        lblErreur.setText(" ");
        switch (choix) {
            case 1 -> {
                rbFacile.setSelected(true);
                champChemin.setText("./maisons/MaisonFacile.txt");
                champChemin.setEnabled(false);
                btnParcourir.setEnabled(false);
                spPvHeros.setValue(40);
                spPvMonstres.setValue(20);
                spSac.setValue(4);
            }
            case 2 -> {
                rbMoyenne.setSelected(true);
                champChemin.setText("./maisons/MaisonMoyenne.txt");
                champChemin.setEnabled(false);
                btnParcourir.setEnabled(false);
                spPvHeros.setValue(35);
                spPvMonstres.setValue(30);
                spSac.setValue(3);
            }
            case 3 -> {
                rbDifficile.setSelected(true);
                champChemin.setText("./maisons/MaisonDifficile.txt");
                champChemin.setEnabled(false);
                btnParcourir.setEnabled(false);
                spPvHeros.setValue(30);
                spPvMonstres.setValue(40);
                spSac.setValue(2);
            }
            default -> {
                rbCustom.setSelected(true);
                champChemin.setEnabled(true);
                btnParcourir.setEnabled(true);
            }
        }
    }

    private void choisirFichier() {
        JFileChooser fc = new JFileChooser(new File("./maisons"));
        fc.setFileFilter(new FileNameExtensionFilter("Fichiers carte (.txt)", "txt"));
        if (fc.showOpenDialog(this) == JFileChooser.APPROVE_OPTION) {
            champChemin.setText(fc.getSelectedFile().getAbsolutePath());
        }
    }

    public void soumettre() {
        if (listener == null) return;
        lblErreur.setText(" ");
        String chemin = champChemin.getText().trim();
        int pvHeros = ((Number) spPvHeros.getValue()).intValue();
        int pvMonstres = ((Number) spPvMonstres.getValue()).intValue();
        int cap = ((Number) spSac.getValue()).intValue();
        listener.onDemarrerPartie(chemin, pvHeros, pvMonstres, cap);
    }

    public void afficherErreur(String message) {
        lblErreur.setText(message);
    }
}
