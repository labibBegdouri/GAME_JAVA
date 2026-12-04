package vue;

import java.awt.Color;
import java.awt.Cursor;
import java.awt.Font;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.border.Border;

/**
 * Palette et composants visuels partagés de l'interface graphique dungeon crawler.
 */
public final class ThemeDungeon {

    private ThemeDungeon() {}

    public static final Color BG_DARK      = new Color(20, 22, 30);
    public static final Color BG_PANEL     = new Color(30, 33, 44);
    public static final Color BG_CARD      = new Color(40, 44, 58);
    public static final Color BG_CARD_ALT  = new Color(48, 53, 70);
    public static final Color BORDER_STONE = new Color(76, 84, 108);
    public static final Color BORDER_GOLD  = new Color(214, 168, 58);

    public static final Color TEXT_LIGHT   = new Color(238, 240, 246);
    public static final Color TEXT_MUTED   = new Color(164, 172, 192);
    public static final Color ACCENT_GOLD  = new Color(246, 200, 76);
    public static final Color ACCENT_GREEN = new Color(76, 204, 122);
    public static final Color ACCENT_RED   = new Color(224, 76, 84);
    public static final Color ACCENT_BLUE  = new Color(86, 166, 246);
    public static final Color ACCENT_AMBER = new Color(236, 148, 54);

    public static final Font FONT_TITLE    = new Font("SansSerif", Font.BOLD, 22);
    public static final Font FONT_HEADER   = new Font("SansSerif", Font.BOLD, 14);
    public static final Font FONT_BODY     = new Font("SansSerif", Font.PLAIN, 13);
    public static final Font FONT_BOLD     = new Font("SansSerif", Font.BOLD, 13);
    public static final Font FONT_SMALL    = new Font("SansSerif", Font.PLAIN, 11);
    public static final Font FONT_MONO     = new Font("Monospaced", Font.PLAIN, 12);

    public static Border panelBorder(String title) {
        return BorderFactory.createCompoundBorder(
                BorderFactory.createLineBorder(BORDER_STONE, 1),
                BorderFactory.createEmptyBorder(8, 10, 8, 10));
    }

    public static Border cardBorder(Color accent) {
        return BorderFactory.createCompoundBorder(
                BorderFactory.createLineBorder(accent, 1),
                BorderFactory.createEmptyBorder(6, 8, 6, 8));
    }

    public static JButton createButton(String text, Color bg, Color fg) {
        JButton btn = new JButton(text);
        btn.setFont(FONT_BOLD);
        btn.setBackground(bg);
        btn.setForeground(fg);
        btn.setFocusPainted(false);
        btn.setOpaque(true);
        btn.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        btn.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createLineBorder(bg.brighter(), 1),
                BorderFactory.createEmptyBorder(6, 12, 6, 12)));
        return btn;
    }

    public static void drawHpBar(Graphics2D g2, int x, int y, int w, int h, int pv, int pvMax, Color fill) {
        g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g2.setColor(new Color(16, 18, 24, 220));
        g2.fillRoundRect(x, y, w, h, 4, 4);
        int max = Math.max(1, pvMax);
        int fillW = Math.max(0, (int) Math.round((double) Math.min(pv, max) / max * (w - 2)));
        g2.setColor(fill);
        if (fillW > 0) {
            g2.fillRoundRect(x + 1, y + 1, fillW, h - 2, 3, 3);
        }
        g2.setColor(new Color(220, 225, 240, 140));
        g2.drawRoundRect(x, y, w - 1, h - 1, 4, 4);
    }
}
