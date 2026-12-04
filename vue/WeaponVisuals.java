package vue;

import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.Polygon;
import java.awt.geom.AffineTransform;
import java.awt.geom.Arc2D;
import java.util.Locale;

import model.sac.Arme;

/**
 * Rendu stylisé et animé des armes dans les mains des personnages et des arcs de frappe.
 */
public final class WeaponVisuals {

    private WeaponVisuals() {}

    public enum TypeArme {
        DAGUE_ROUILLEE,
        DAGUE,
        EPEE,
        ESPADON,
        GOURDIN,
        MASSUE,
        HACHE,
        FLEAU
    }

    public static TypeArme detecterType(Arme arme) {
        if (arme == null || arme.getNom() == null) return TypeArme.DAGUE;
        String low = arme.getNom().toLowerCase(Locale.ROOT);
        if (low.contains("rouille")) return TypeArme.DAGUE_ROUILLEE;
        if (low.contains("espadon")) return TypeArme.ESPADON;
        if (low.contains("epee"))    return TypeArme.EPEE;
        if (low.contains("hache"))   return TypeArme.HACHE;
        if (low.contains("massue"))  return TypeArme.MASSUE;
        if (low.contains("fleau"))   return TypeArme.FLEAU;
        if (low.contains("gourdin")) return TypeArme.GOURDIN;
        if (low.contains("dague") || low.contains("poignard")) return TypeArme.DAGUE;
        return TypeArme.EPEE;
    }

    /**
     * Dessine l'arme tenue en main à la position (handX, handY), pivotée autour de la poignée.
     * En orientation par défaut (angle=0), la pointe de l'arme pointe vers le haut-droite.
     */
    public static void drawWeaponInHand(Graphics2D g2, Arme arme,
                                        double handX, double handY,
                                        double swingAngleRad, boolean facingLeft,
                                        double scale) {
        if (arme == null) return;
        TypeArme type = detecterType(arme);

        AffineTransform saved = g2.getTransform();
        g2.translate(handX, handY);
        if (facingLeft) {
            g2.scale(-1.0, 1.0);
        }
        // Angle de repos orienté vers l'avant (+30°) + rotation de frappe
        g2.rotate(0.52 + swingAngleRad);
        g2.scale(scale, scale);

        switch (type) {
            case DAGUE_ROUILLEE -> drawDagger(g2, new Color(156, 128, 112), new Color(112, 82, 68), new Color(138, 96, 52));
            case DAGUE          -> drawDagger(g2, new Color(228, 240, 252), new Color(150, 174, 198), new Color(230, 184, 62));
            case EPEE           -> drawSword(g2, 36, 6, new Color(234, 244, 255), new Color(148, 174, 204), new Color(236, 186, 58));
            case ESPADON        -> drawSword(g2, 48, 8, new Color(246, 250, 255), new Color(158, 188, 224), new Color(246, 198, 68));
            case GOURDIN        -> drawClub(g2);
            case MASSUE         -> drawMace(g2);
            case HACHE          -> drawAxe(g2);
            case FLEAU          -> drawFlail(g2);
        }

        g2.setTransform(saved);
    }

    /**
     * Dessine un arc lumineux de coup d'arme lors d'une attaque.
     */
    public static void drawSlashArc(Graphics2D g2, double cx, double cy, double radius,
                                    boolean facingLeft, Color coreColor, float progress) {
        if (progress <= 0f || progress >= 1f) return;
        float alpha = (float) Math.sin(progress * Math.PI);
        int aOuter = Math.max(0, Math.min(255, Math.round(alpha * 130)));
        int aCore  = Math.max(0, Math.min(255, Math.round(alpha * 235)));

        double startDeg = facingLeft ? 115.0 : -55.0;
        double sweepDeg = facingLeft ? 130.0 : 130.0;
        double curStart = facingLeft
                ? startDeg + (1.0 - progress) * 25.0
                : startDeg + (1.0 - progress) * 25.0;

        Arc2D arc = new Arc2D.Double(cx - radius, cy - radius, radius * 2, radius * 2,
                curStart, sweepDeg * Math.min(1.0, progress * 1.4), Arc2D.OPEN);

        g2.setColor(new Color(coreColor.getRed(), coreColor.getGreen(), coreColor.getBlue(), aOuter));
        g2.setStroke(new BasicStroke((float) (radius * 0.24), BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
        g2.draw(arc);

        g2.setColor(new Color(255, 255, 245, aCore));
        g2.setStroke(new BasicStroke((float) (radius * 0.09), BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
        g2.draw(arc);
        g2.setStroke(new BasicStroke(1f));
    }

    private static void drawDagger(Graphics2D g2, Color bladeLight, Color bladeDark, Color guardCol) {
        // Pommeau & poignée
        g2.setColor(new Color(18, 16, 22));
        g2.fillRoundRect(-3, 0, 6, 11, 2, 2);
        g2.setColor(new Color(110, 62, 34));
        g2.fillRect(-2, 1, 4, 8);
        // Garde
        g2.setColor(new Color(18, 16, 22));
        g2.fillRoundRect(-8, -2, 16, 5, 3, 3);
        g2.setColor(guardCol);
        g2.fillRoundRect(-7, -1, 14, 3, 2, 2);
        // Lame
        Polygon blade = new Polygon(new int[]{-4, 0, 4, 3, -3}, new int[]{-2, -24, -2, -2, -2}, 5);
        g2.setColor(new Color(18, 16, 22));
        g2.setStroke(new BasicStroke(3f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
        g2.draw(blade);
        g2.setColor(bladeLight);
        g2.fill(blade);
        // Ombre moitié droite de la lame
        Polygon half = new Polygon(new int[]{0, 4, 0}, new int[]{-24, -2, -2}, 3);
        g2.setColor(bladeDark);
        g2.fill(half);
        g2.setStroke(new BasicStroke(1f));
    }

    private static void drawSword(Graphics2D g2, int len, int halfW,
                                  Color bladeLight, Color bladeDark, Color guardCol) {
        // Poignée + pommeau rubis
        g2.setColor(new Color(18, 16, 22));
        g2.fillRoundRect(-3, 0, 6, 13, 3, 3);
        g2.setColor(new Color(118, 66, 36));
        g2.fillRect(-2, 1, 4, 9);
        g2.setColor(guardCol);
        g2.fillOval(-4, 9, 8, 6);
        g2.setColor(new Color(210, 48, 68));
        g2.fillOval(-2, 10, 4, 4);

        // Garde large
        int gw = halfW + 7;
        g2.setColor(new Color(18, 16, 22));
        g2.fillRoundRect(-gw - 1, -3, (gw + 1) * 2, 6, 4, 4);
        g2.setColor(guardCol);
        g2.fillRoundRect(-gw, -2, gw * 2, 4, 3, 3);

        // Lame longue
        Polygon blade = new Polygon(
                new int[]{-halfW, -halfW + 1, 0, halfW - 1, halfW},
                new int[]{-3, -len + 8, -len, -len + 8, -3}, 5);
        g2.setColor(new Color(18, 16, 22));
        g2.setStroke(new BasicStroke(3f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
        g2.draw(blade);
        g2.setColor(bladeLight);
        g2.fill(blade);

        Polygon shade = new Polygon(
                new int[]{0, halfW - 1, halfW, 0},
                new int[]{-len, -len + 8, -3, -3}, 4);
        g2.setColor(bladeDark);
        g2.fill(shade);

        // Reflet central
        g2.setColor(new Color(255, 255, 255, 190));
        g2.drawLine(-1, -6, -1, -len + 9);
        g2.setStroke(new BasicStroke(1f));
    }

    private static void drawClub(Graphics2D g2) {
        Polygon club = new Polygon(
                new int[]{-2, -6, -5, 5, 6, 2},
                new int[]{8, -28, -34, -34, -28, 8}, 6);
        g2.setColor(new Color(18, 14, 14));
        g2.setStroke(new BasicStroke(3f));
        g2.draw(club);
        g2.setColor(new Color(138, 86, 44));
        g2.fill(club);
        g2.setColor(new Color(98, 56, 28));
        g2.fillRect(0, -32, 5, 34);

        // Pointes en fer
        g2.setColor(new Color(200, 212, 226));
        g2.fillPolygon(new int[]{-6, -11, -5}, new int[]{-20, -22, -24}, 3);
        g2.fillPolygon(new int[]{-6, -11, -5}, new int[]{-28, -30, -32}, 3);
        g2.fillPolygon(new int[]{6, 11, 5}, new int[]{-22, -24, -26}, 3);
        g2.fillPolygon(new int[]{5, 10, 4}, new int[]{-30, -32, -34}, 3);
        g2.setStroke(new BasicStroke(1f));
    }

    private static void drawMace(Graphics2D g2) {
        // Manche fer/bois
        g2.setColor(new Color(18, 16, 22));
        g2.fillRect(-3, -28, 6, 38);
        g2.setColor(new Color(102, 74, 48));
        g2.fillRect(-2, -27, 4, 36);

        // Tête étoilée en fer
        int cy = -31;
        g2.setColor(new Color(18, 18, 24));
        g2.fillOval(-10, cy - 10, 20, 20);
        g2.setColor(new Color(136, 148, 166));
        g2.fillOval(-8, cy - 8, 16, 16);
        g2.setColor(new Color(216, 226, 240));
        g2.fillOval(-6, cy - 6, 7, 7);

        // Pointes autour
        g2.setColor(new Color(196, 208, 222));
        g2.fillPolygon(new int[]{-3, 0, 3}, new int[]{cy - 9, cy - 16, cy - 9}, 3);
        g2.fillPolygon(new int[]{-9, -16, -9}, new int[]{cy - 3, cy, cy + 3}, 3);
        g2.fillPolygon(new int[]{9, 16, 9}, new int[]{cy - 3, cy, cy + 3}, 3);
    }

    private static void drawAxe(Graphics2D g2) {
        // Long manche
        g2.setColor(new Color(18, 14, 14));
        g2.fillRect(-3, -38, 6, 48);
        g2.setColor(new Color(118, 72, 38));
        g2.fillRect(-2, -37, 4, 46);

        // Double lame en croissant
        Polygon leftBlade = new Polygon(
                new int[]{-2, -16, -18, -14, -2},
                new int[]{-24, -18, -29, -40, -34}, 5);
        Polygon rightBlade = new Polygon(
                new int[]{2, 16, 18, 14, 2},
                new int[]{-24, -18, -29, -40, -34}, 5);

        g2.setColor(new Color(18, 18, 24));
        g2.setStroke(new BasicStroke(3f));
        g2.draw(leftBlade);
        g2.draw(rightBlade);

        g2.setColor(new Color(164, 178, 198));
        g2.fill(leftBlade);
        g2.fill(rightBlade);

        g2.setColor(new Color(236, 244, 255));
        g2.drawLine(-16, -20, -17, -30);
        g2.drawLine(-17, -30, -14, -38);
        g2.drawLine(16, -20, 17, -30);
        g2.drawLine(17, -30, 14, -38);
        g2.setStroke(new BasicStroke(1f));
    }

    private static void drawFlail(Graphics2D g2) {
        // Manche
        g2.setColor(new Color(18, 14, 14));
        g2.fillRect(-3, -20, 6, 30);
        g2.setColor(new Color(112, 68, 36));
        g2.fillRect(-2, -19, 4, 28);

        // Chaîne + boule à pointes
        g2.setColor(new Color(176, 186, 204));
        g2.setStroke(new BasicStroke(2.2f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND, 1f, new float[]{3f, 3f}, 0f));
        g2.drawLine(0, -20, 8, -34);
        g2.setStroke(new BasicStroke(1f));

        int bx = 8, by = -36;
        g2.setColor(new Color(18, 18, 24));
        g2.fillOval(bx - 8, by - 8, 16, 16);
        g2.setColor(new Color(128, 140, 158));
        g2.fillOval(bx - 6, by - 6, 12, 12);
        g2.setColor(new Color(216, 226, 242));
        g2.fillPolygon(new int[]{bx - 2, bx, bx + 2}, new int[]{by - 7, by - 13, by - 7}, 3);
        g2.fillPolygon(new int[]{bx + 7, bx + 13, bx + 7}, new int[]{by - 2, by, by + 2}, 3);
        g2.fillPolygon(new int[]{bx - 7, bx - 13, bx - 7}, new int[]{by - 2, by, by + 2}, 3);
    }
}
