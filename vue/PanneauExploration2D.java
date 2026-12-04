package vue;

import java.awt.AlphaComposite;
import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Cursor;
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
import java.util.ArrayList;
import java.util.Comparator;
import java.util.Iterator;
import java.util.List;
import javax.swing.JPanel;

import model.Model;
import model.maps.Porte;
import model.maps.Salle;
import model.personnages.Allie;
import model.personnages.Heros;
import model.personnages.Monstre;
import model.personnages.Personnage;
import model.position.Position;
import model.sac.Arme;
import model.sac.Item;
import model.sac.Tresor;

/**
 * Vue d'exploration 2D fluide et organique : sol continu sans quadrillage,
 * éclairage aux torches, ombres douces, particules de pas, armes en main et déplacement libre.
 */
public class PanneauExploration2D extends JPanel {

    public interface MouseWalkListener {
        void onMouseWalkTarget(boolean active, float targetWorldX, float targetWorldY);
    }

    private static final class DustMote {
        float wx, wy, vx, vy, life, maxLife, radius;
        Color col;
    }

    private static final class DrawableEntity {
        float sortY;
        Runnable drawTask;
    }

    private final SpriteManager sprites;
    private MouseWalkListener mouseWalkListener;

    private Model model;
    private float heroX, heroY;
    private float camX, camY;
    private boolean heroMirror;
    private boolean heroMoving;
    private float walkPhase;
    private Arme heroWeapon;
    private final List<float[]> allySmoothPositions = new ArrayList<>();
    private final List<Boolean> allyMirrors = new ArrayList<>();

    private final List<DustMote> dustPuffs = new ArrayList<>();
    private float lastDustSpawnPhase = 0f;

    private String toastMessage;
    private Color  toastColor = ThemeDungeon.ACCENT_GOLD;
    private long   toastExpireMs;

    private boolean mouseHeld = false;
    private int mousePx, mousePy;
    private float lastOriginX, lastOriginY, lastScale = 76f;
    private int lastRoomH = 5, lastX0 = 0, lastY0 = 0;

    public PanneauExploration2D(SpriteManager sprites) {
        this.sprites = sprites;
        setBackground(new Color(14, 15, 22));
        setCursor(Cursor.getPredefinedCursor(Cursor.CROSSHAIR_CURSOR));

        MouseAdapter ma = new MouseAdapter() {
            @Override
            public void mousePressed(MouseEvent e) {
                if (e.getButton() == MouseEvent.BUTTON1) {
                    mouseHeld = true;
                    mousePx = e.getX();
                    mousePy = e.getY();
                    notifyMouseTarget();
                }
            }

            @Override
            public void mouseDragged(MouseEvent e) {
                if (mouseHeld) {
                    mousePx = e.getX();
                    mousePy = e.getY();
                    notifyMouseTarget();
                }
            }

            @Override
            public void mouseReleased(MouseEvent e) {
                if (mouseHeld) {
                    mouseHeld = false;
                    if (mouseWalkListener != null) {
                        mouseWalkListener.onMouseWalkTarget(false, 0f, 0f);
                    }
                }
            }
        };
        addMouseListener(ma);
        addMouseMotionListener(ma);
    }

    public void setMouseWalkListener(MouseWalkListener listener) {
        this.mouseWalkListener = listener;
    }

    private void notifyMouseTarget() {
        if (mouseWalkListener == null || !mouseHeld || lastScale <= 1f) return;
        float wx = lastX0 + (mousePx - lastOriginX) / lastScale;
        float wy = lastY0 + (lastRoomH + 2) - (mousePy - lastOriginY) / lastScale;
        mouseWalkListener.onMouseWalkTarget(true, wx, wy);
    }

    public void showToast(String msg, Color color, int durationMs) {
        this.toastMessage = msg;
        this.toastColor = color;
        this.toastExpireMs = System.currentTimeMillis() + durationMs;
    }

    public void updateSceneState(
            Model model,
            float heroX, float heroY,
            float camX, float camY,
            boolean heroMirror, boolean heroMoving, float walkPhase,
            Arme heroWeapon,
            List<float[]> allyPositions,
            List<Boolean> allyMirrors,
            float dt) {
        this.model = model;
        this.heroX = heroX;
        this.heroY = heroY;
        this.camX = camX;
        this.camY = camY;
        this.heroMirror = heroMirror;
        this.heroMoving = heroMoving;
        this.walkPhase = walkPhase;
        this.heroWeapon = heroWeapon;

        this.allySmoothPositions.clear();
        if (allyPositions != null) this.allySmoothPositions.addAll(allyPositions);
        this.allyMirrors.clear();
        if (allyMirrors != null) this.allyMirrors.addAll(allyMirrors);

        if (heroMoving && Math.abs(walkPhase - lastDustSpawnPhase) > 2.4f) {
            lastDustSpawnPhase = walkPhase;
            spawnFootstepDust(heroX, heroY - 0.12f);
        }
        updateDust(dt);
        if (mouseHeld) notifyMouseTarget();
        repaint();
    }

    private void spawnFootstepDust(float wx, float wy) {
        for (int i = 0; i < 2; i++) {
            DustMote m = new DustMote();
            m.wx = wx + (float) (Math.random() - 0.5) * 0.16f;
            m.wy = wy + (float) (Math.random() - 0.5) * 0.10f;
            m.vx = (float) (Math.random() - 0.5) * 0.32f;
            m.vy = 0.15f + (float) Math.random() * 0.25f;
            m.maxLife = 0.42f;
            m.life = m.maxLife;
            m.radius = 3.5f + (float) Math.random() * 3.0f;
            m.col = new Color(185, 178, 164);
            dustPuffs.add(m);
        }
    }

    private void updateDust(float dt) {
        Iterator<DustMote> it = dustPuffs.iterator();
        while (it.hasNext()) {
            DustMote m = it.next();
            m.life -= dt;
            if (m.life <= 0f) {
                it.remove();
            } else {
                m.wx += m.vx * dt;
                m.wy += m.vy * dt;
            }
        }
    }

    @Override
    protected void paintComponent(Graphics g) {
        super.paintComponent(g);
        if (model == null || model.getSalleCourante() == null) return;

        Graphics2D g2 = (Graphics2D) g.create();
        g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g2.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
        g2.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BILINEAR);

        Salle salle = model.getSalleCourante();
        int x0 = salle.getPosInit().getX();
        int y0 = salle.getPosInit().getY();
        int l  = salle.getL();
        int h  = salle.getH();
        int cols = l + 2;
        int rows = h + 2;

        int pw = Math.max(200, getWidth());
        int ph = Math.max(200, getHeight());
        double timeSec = System.currentTimeMillis() / 1000.0;

        // Échelle généreuse pour voir les sprites et armes nettement
        int pad = 26;
        float fitScale = Math.min((pw - pad * 2f) / cols, (ph - pad * 2f) / rows);
        float scale = Math.max(58f, Math.min(92f, fitScale));

        float roomPxW = cols * scale;
        float roomPxH = rows * scale;

        // Caméra fluide centrée si la salle tient dans la fenêtre, sinon suit le héros
        float originX = (roomPxW <= pw - pad)
                ? (pw - roomPxW) * 0.5f - (camX - (x0 + cols * 0.5f)) * scale * 0.14f
                : pw * 0.5f - (camX - x0) * scale;
        float originY = (roomPxH <= ph - pad)
                ? (ph - roomPxH) * 0.5f + (camY - (y0 + rows * 0.5f)) * scale * 0.14f
                : ph * 0.5f - (y0 + rows - camY) * scale;

        lastOriginX = originX;
        lastOriginY = originY;
        lastScale = scale;
        lastRoomH = h;
        lastX0 = x0;
        lastY0 = y0;

        int rx = Math.round(originX);
        int ry = Math.round(originY);
        int rw = Math.round(roomPxW);
        int rh = Math.round(roomPxH);

        // Ombre extérieure sous la salle
        g2.setColor(new Color(0, 0, 0, 145));
        g2.fillRoundRect(rx - 10, ry - 10, rw + 20, rh + 20, 16, 16);

        // 1. Sol continu sans quadrillage ni traits de case !
        int floorX = Math.round(originX + scale);
        int floorY = Math.round(originY + scale);
        int floorW = Math.round(l * scale);
        int floorH = Math.round(h * scale);

        String floorKey = "Sortie".equals(salle.getSalleNom()) ? "sortie" : "sol";
        BufferedImage floorImg = sprites.getScaled(floorKey, Math.max(32, Math.round(scale)));
        if (floorImg != null) {
            TexturePaint tp = new TexturePaint(
                    floorImg,
                    new Rectangle2D.Float(floorX, floorY, scale, scale));
            g2.setPaint(tp);
            g2.fillRect(floorX, floorY, floorW, floorH);
        } else {
            g2.setColor(new Color(52, 48, 44));
            g2.fillRect(floorX, floorY, floorW, floorH);
        }

        // Ombres portées des murs sur le sol (effet de profondeur 2D)
        g2.setPaint(new GradientPaint(floorX, floorY, new Color(0, 0, 0, 130),
                floorX, floorY + scale * 0.42f, new Color(0, 0, 0, 0)));
        g2.fillRect(floorX, floorY, floorW, Math.round(scale * 0.45f));

        g2.setPaint(new GradientPaint(floorX, floorY, new Color(0, 0, 0, 75),
                floorX + scale * 0.25f, floorY, new Color(0, 0, 0, 0)));
        g2.fillRect(floorX, floorY, Math.round(scale * 0.28f), floorH);

        g2.setPaint(new GradientPaint(floorX + floorW, floorY, new Color(0, 0, 0, 75),
                floorX + floorW - scale * 0.25f, floorY, new Color(0, 0, 0, 0)));
        g2.fillRect(floorX + floorW - Math.round(scale * 0.28f), floorY, Math.round(scale * 0.28f), floorH);

        // 2. Murs et Portes autour de la salle
        int tileInt = Math.max(24, Math.round(scale) + 1);
        BufferedImage murImg = sprites.getScaled("mur", tileInt);
        List<int[]> torchCoords = new ArrayList<>();

        for (int ly = 0; ly <= h + 1; ly++) {
            for (int lx = 0; lx <= l + 1; lx++) {
                boolean isBorder = (lx == 0 || lx == l + 1 || ly == 0 || ly == h + 1);
                if (!isBorder) continue;

                int wx = x0 + lx;
                int wy = y0 + ly;
                int tx = Math.round(originX + lx * scale);
                int ty = Math.round(originY + (h + 1 - ly) * scale);

                Porte porte = findPorteAt(salle, wx, wy);
                if (porte != null) {
                    BufferedImage pImg = sprites.getScaled(sprites.keyForPorte(porte), tileInt);
                    if (pImg != null) g2.drawImage(pImg, tx, ty, null);
                    drawDoorFloorGlow(g2, porte, originX, originY, scale, x0, y0, l, h, wx, wy, timeSec);
                } else {
                    if (murImg != null) {
                        g2.drawImage(murImg, tx, ty, null);
                    } else {
                        g2.setColor(new Color(58, 66, 84));
                        g2.fillRect(tx, ty, tileInt, tileInt);
                    }
                    // Torches décoratives espacées sur le mur Nord
                    if (ly == h + 1 && lx >= 1 && lx <= l && (lx % 2 == 1)) {
                        torchCoords.add(new int[]{tx + tileInt / 2, ty + Math.round(scale * 0.72f)});
                    }
                }
            }
        }

        // Contour extérieur propre
        g2.setColor(new Color(10, 12, 18));
        g2.setStroke(new BasicStroke(3f));
        g2.drawRect(rx, ry, rw, rh);
        g2.setStroke(new BasicStroke(1f));

        // 3. Lueur chaude des torches murales
        for (int[] tc : torchCoords) {
            drawTorchLightAndFlame(g2, tc[0], tc[1], scale, timeSec);
        }

        // 4. Particules de pas au sol
        for (DustMote m : dustPuffs) {
            float sx = worldToScreenX(m.wx, originX, scale, x0);
            float sy = worldToScreenY(m.wy, originY, scale, y0, h);
            float a = Math.max(0f, Math.min(1f, m.life / m.maxLife));
            g2.setColor(new Color(m.col.getRed(), m.col.getGreen(), m.col.getBlue(), Math.round(a * 120)));
            float r = m.radius * (1.2f - a * 0.4f);
            g2.fillOval(Math.round(sx - r), Math.round(sy - r), Math.round(r * 2), Math.round(r * 2));
        }

        // 5. Tri en profondeur Y (du haut de l'écran vers le bas) de toutes les entités 2D
        List<DrawableEntity> drawList = new ArrayList<>();

        // Objets au sol
        for (Item item : salle.getObjetsParSol()) {
            Position p = item.getPosition();
            if (p == null) continue;
            float ix = p.getX() + 0.5f;
            float iy = p.getY() + 0.5f;
            for (Personnage pers : salle.getPersonnages()) {
                if (p.equals(pers.getPosition())) {
                    ix += 0.28f;
                    iy -= 0.16f;
                    break;
                }
            }
            final float fIx = ix, fIy = iy;
            DrawableEntity de = new DrawableEntity();
            de.sortY = worldToScreenY(fIy, originY, scale, y0, h) - 8;
            de.drawTask = () -> drawGroundItem(g2, item, fIx, fIy, originX, originY, scale, x0, y0, h, timeSec);
            drawList.add(de);
        }

        // Personnages dans la salle (monstres + alliés non recrutés)
        for (Personnage pers : salle.getPersonnages()) {
            Position p = pers.getPosition();
            if (p == null) continue;
            float px = p.getX() + 0.5f;
            float py = p.getY() + 0.5f;
            DrawableEntity de = new DrawableEntity();
            de.sortY = worldToScreenY(py, originY, scale, y0, h);
            de.drawTask = () -> drawRoomCharacter(g2, pers, px, py, originX, originY, scale, x0, y0, h, timeSec);
            drawList.add(de);
        }

        // Alliés recrutés suiveurs
        Heros hero = model.getHeros();
        List<Allie> allies = hero.getAllieHeros();
        for (int i = 0; i < allies.size(); i++) {
            Allie a = allies.get(i);
            float ax = (i < allySmoothPositions.size()) ? allySmoothPositions.get(i)[0] : heroX - 0.5f;
            float ay = (i < allySmoothPositions.size()) ? allySmoothPositions.get(i)[1] : heroY - 0.2f;
            boolean mir = (i < allyMirrors.size()) && allyMirrors.get(i);
            final int idx = i;
            DrawableEntity de = new DrawableEntity();
            de.sortY = worldToScreenY(ay, originY, scale, y0, h);
            de.drawTask = () -> drawFollowerAlly(g2, a, ax, ay, mir, idx, originX, originY, scale, x0, y0, h);
            drawList.add(de);
        }

        // Héros
        DrawableEntity heroDe = new DrawableEntity();
        heroDe.sortY = worldToScreenY(heroY, originY, scale, y0, h);
        heroDe.drawTask = () -> drawHero(g2, hero, originX, originY, scale, x0, y0, h);
        drawList.add(heroDe);

        drawList.sort(Comparator.comparingDouble(e -> e.sortY));
        for (DrawableEntity de : drawList) {
            de.drawTask.run();
        }

        // 6. Étiquette contextuelle sur porte proche
        drawNearbyDoorPrompt(g2, salle, originX, originY, scale, x0, y0, h);

        // 7. Invite flottante / toast en bas de la vue
        drawBottomPrompt(g2, pw, ph);

        g2.dispose();
    }

    private void drawDoorFloorGlow(Graphics2D g2, Porte porte,
                                   float originX, float originY, float scale,
                                   int x0, int y0, int l, int h, int wx, int wy, double timeSec) {
        int adjX = wx, adjY = wy;
        if (wx == x0) adjX = x0 + 1;
        else if (wx == x0 + l + 1) adjX = x0 + l;
        else if (wy == y0) adjY = y0 + 1;
        else if (wy == y0 + h + 1) adjY = y0 + h;
        else return;

        float cx = worldToScreenX(adjX + 0.5f, originX, scale, x0);
        float cy = worldToScreenY(adjY + 0.5f, originY, scale, y0, h);
        float pulse = 0.65f + 0.35f * (float) Math.sin(timeSec * 3.4);

        Color glow;
        if (!porte.estFermee()) {
            glow = new Color(76, 204, 122, Math.round(75 * pulse));
        } else if (porte.necessiteTresor()) {
            glow = new Color(246, 200, 76, Math.round(95 * pulse));
        } else {
            glow = new Color(224, 76, 84, Math.round(80 * pulse));
        }

        float rad = scale * 0.62f;
        RadialGradientPaint rgp = new RadialGradientPaint(
                cx, cy, rad,
                new float[]{0f, 1f},
                new Color[]{glow, new Color(glow.getRed(), glow.getGreen(), glow.getBlue(), 0)});
        g2.setPaint(rgp);
        g2.fillOval(Math.round(cx - rad), Math.round(cy - rad), Math.round(rad * 2), Math.round(rad * 2));
    }

    private void drawTorchLightAndFlame(Graphics2D g2, int tx, int ty, float scale, double timeSec) {
        float flicker = 0.90f + 0.10f * (float) Math.sin(timeSec * 11.0 + tx);
        float rad = scale * 1.45f * flicker;

        RadialGradientPaint rgp = new RadialGradientPaint(
                tx, ty + scale * 0.25f, rad,
                new float[]{0f, 0.45f, 1f},
                new Color[]{
                    new Color(255, 178, 72, 56),
                    new Color(236, 120, 42, 24),
                    new Color(236, 120, 42, 0)
                });
        g2.setPaint(rgp);
        g2.fillOval(Math.round(tx - rad), Math.round(ty + scale * 0.25f - rad),
                Math.round(rad * 2), Math.round(rad * 2));

        // Applique & flamme animée
        g2.setColor(new Color(88, 56, 32));
        g2.fillRect(tx - 2, ty - 2, 4, 10);
        g2.setColor(new Color(255, 146, 38));
        g2.fillOval(tx - 5, ty - 11, 10, 11);
        g2.setColor(new Color(255, 236, 130));
        g2.fillOval(tx - 3, ty - 8, 6, 7);
    }

    private void drawGroundItem(Graphics2D g2, Item item, float wx, float wy,
                                float originX, float originY, float scale,
                                int x0, int y0, int h, double timeSec) {
        float cx = worldToScreenX(wx, originX, scale, x0);
        float cy = worldToScreenY(wy, originY, scale, y0, h);
        float bob = (float) Math.sin(timeSec * 3.4 + wx * 1.9 + wy) * 3.5f;

        // Aura douce au sol
        Color aura = (item instanceof Tresor)
                ? new Color(255, 214, 76, 85)
                : new Color(130, 210, 255, 45);
        float ar = scale * 0.36f;
        g2.setPaint(new RadialGradientPaint(cx, cy + 4, ar, new float[]{0f, 1f},
                new Color[]{aura, new Color(aura.getRed(), aura.getGreen(), aura.getBlue(), 0)}));
        g2.fillOval(Math.round(cx - ar), Math.round(cy + 4 - ar), Math.round(ar * 2), Math.round(ar * 2));

        // Ombre
        g2.setColor(new Color(0, 0, 0, 105));
        int sw = Math.round(scale * 0.36f);
        g2.fillOval(Math.round(cx - sw * 0.5f), Math.round(cy + scale * 0.14f), sw, Math.max(6, sw / 3));

        int sz = Math.max(26, Math.round(scale * ((item instanceof Tresor) ? 0.62f : 0.50f)));
        BufferedImage img = sprites.getScaled(sprites.keyForItem(item), sz);
        if (img != null) {
            g2.drawImage(img, Math.round(cx - sz * 0.5f), Math.round(cy - sz * 0.55f + bob), null);
        }

        // Étiquette de ramassage si proche
        float d2 = (wx - heroX) * (wx - heroX) + (wy - heroY) * (wy - heroY);
        if (d2 <= 0.88f * 0.88f) {
            drawPill(g2, "[H] " + item.getNom(), Math.round(cx), Math.round(cy - sz * 0.72f + bob),
                    ThemeDungeon.ACCENT_GOLD);
        }
    }

    private void drawRoomCharacter(Graphics2D g2, Personnage pers, float wx, float wy,
                                   float originX, float originY, float scale,
                                   int x0, int y0, int h, double timeSec) {
        float cx = worldToScreenX(wx, originX, scale, x0);
        float cy = worldToScreenY(wy, originY, scale, y0, h);
        boolean isMonstre = (pers instanceof Monstre);
        float bob = (float) Math.sin(timeSec * 3.8 + wx * 2.1) * 2.5f;
        boolean faceLeft = heroX < wx;

        // Ombre au sol
        g2.setColor(new Color(0, 0, 0, 125));
        int sw = Math.round(scale * 0.56f);
        g2.fillOval(Math.round(cx - sw * 0.5f), Math.round(cy + scale * 0.20f), sw, Math.max(8, sw / 3));

        int sz = Math.max(32, Math.round(scale * (isMonstre ? 0.88f : 0.66f)));
        String key = isMonstre ? sprites.keyForMonstre((Monstre) pers) : "allie";
        BufferedImage img = sprites.getScaled(key, sz);
        if (img != null) {
            drawSpriteWithFlip(g2, img, cx, cy - sz * 0.14f + bob, sz, faceLeft, 0.0);
        }

        // Arme tenue en main visible !
        Arme arme = isMonstre ? ((Monstre) pers).getArme() : ((Allie) pers).getArme();
        if (arme != null) {
            double handX = cx + (faceLeft ? -sz * 0.34 : sz * 0.34);
            double handY = cy + sz * 0.04 + bob;
            WeaponVisuals.drawWeaponInHand(g2, arme, handX, handY,
                    Math.sin(timeSec * 3.0) * 0.08, faceLeft, scale / 82.0);
        }

        // Barre de vie + nom
        Color barCol = isMonstre ? ThemeDungeon.ACCENT_RED : ThemeDungeon.ACCENT_GREEN;
        int bw = Math.max(46, Math.round(scale * 0.72f));
        ThemeDungeon.drawHpBar(g2, Math.round(cx - bw * 0.5f), Math.round(cy - sz * 0.68f + bob),
                bw, 7, pers.getPv(), pers.getPvInit(), barCol);
        drawNameTag(g2, pers.getNom(), Math.round(cx), Math.round(cy - sz * 0.76f + bob),
                isMonstre ? ThemeDungeon.TEXT_LIGHT : ThemeDungeon.ACCENT_GREEN);
    }

    private void drawFollowerAlly(Graphics2D g2, Allie allie, float wx, float wy,
                                  boolean mirror, int idx,
                                  float originX, float originY, float scale,
                                  int x0, int y0, int h) {
        float cx = worldToScreenX(wx, originX, scale, x0);
        float cy = worldToScreenY(wy, originY, scale, y0, h);
        float bob = heroMoving ? -(float) Math.abs(Math.sin(walkPhase + idx * 0.8)) * 4.5f : 0f;

        g2.setColor(new Color(0, 0, 0, 115));
        int sw = Math.round(scale * 0.48f);
        g2.fillOval(Math.round(cx - sw * 0.5f), Math.round(cy + scale * 0.18f), sw, Math.max(7, sw / 3));

        int sz = Math.max(28, Math.round(scale * 0.62f));
        BufferedImage img = sprites.getScaled("allie", sz);
        if (img != null) {
            drawSpriteWithFlip(g2, img, cx, cy - sz * 0.12f + bob, sz, mirror, 0.0);
        }

        if (allie.getArme() != null) {
            double handX = cx + (mirror ? -sz * 0.34 : sz * 0.34);
            double handY = cy + sz * 0.04 + bob;
            WeaponVisuals.drawWeaponInHand(g2, allie.getArme(), handX, handY,
                    heroMoving ? Math.sin(walkPhase) * 0.14 : 0.0, mirror, scale / 92.0);
        }

        int bw = Math.max(42, Math.round(scale * 0.62f));
        ThemeDungeon.drawHpBar(g2, Math.round(cx - bw * 0.5f), Math.round(cy - sz * 0.64f + bob),
                bw, 6, allie.getPv(), allie.getPvInit(), ThemeDungeon.ACCENT_GREEN);
    }

    private void drawHero(Graphics2D g2, Heros hero,
                          float originX, float originY, float scale,
                          int x0, int y0, int h) {
        float cx = worldToScreenX(heroX, originX, scale, x0);
        float cy = worldToScreenY(heroY, originY, scale, y0, h);
        float bob = heroMoving ? -(float) Math.abs(Math.sin(walkPhase)) * 5.5f : 0f;
        double tilt = heroMoving ? Math.sin(walkPhase) * 0.055 : 0.0;

        // Halo bleu subtil aux pieds du héros
        float ar = scale * 0.44f;
        g2.setPaint(new RadialGradientPaint(cx, cy + scale * 0.16f, ar,
                new float[]{0f, 1f},
                new Color[]{new Color(86, 166, 246, 80), new Color(86, 166, 246, 0)}));
        g2.fillOval(Math.round(cx - ar), Math.round(cy + scale * 0.16f - ar * 0.5f),
                Math.round(ar * 2), Math.round(ar));

        // Ombre
        g2.setColor(new Color(0, 0, 0, 130));
        int sw = Math.round(scale * 0.56f);
        g2.fillOval(Math.round(cx - sw * 0.5f), Math.round(cy + scale * 0.20f), sw, Math.max(8, sw / 3));

        int sz = Math.max(38, Math.round(scale * 0.88f));
        BufferedImage img = sprites.getScaled("hero", sz);
        if (img != null) {
            drawSpriteWithFlip(g2, img, cx, cy - sz * 0.14f + bob, sz, heroMirror, tilt);
        }

        // Arme équipée visible dans la main du héros
        if (heroWeapon != null) {
            double handX = cx + (heroMirror ? -sz * 0.34 : sz * 0.34);
            double handY = cy + sz * 0.04 + bob;
            WeaponVisuals.drawWeaponInHand(g2, heroWeapon, handX, handY,
                    heroMoving ? Math.sin(walkPhase) * 0.14 : 0.0, heroMirror, scale / 82.0);
        }

        int bw = Math.max(48, Math.round(scale * 0.74f));
        ThemeDungeon.drawHpBar(g2, Math.round(cx - bw * 0.5f), Math.round(cy - sz * 0.68f + bob),
                bw, 7, hero.getPv(), hero.getPvInit(), ThemeDungeon.ACCENT_BLUE);
    }

    private void drawSpriteWithFlip(Graphics2D g2, BufferedImage img,
                                    float cx, float cy, int sz,
                                    boolean flipLeft, double tiltRad) {
        AffineTransform saved = g2.getTransform();
        g2.translate(cx, cy);
        if (tiltRad != 0.0) g2.rotate(tiltRad);
        if (flipLeft) g2.scale(-1.0, 1.0);
        g2.drawImage(img, -sz / 2, -sz / 2, sz, sz, null);
        g2.setTransform(saved);
    }

    private void drawNearbyDoorPrompt(Graphics2D g2, Salle salle,
                                      float originX, float originY, float scale,
                                      int x0, int y0, int h) {
        for (Porte porte : salle.getPortes()) {
            Position p = porte.getPosition();
            if (p == null) continue;
            float dx = (p.getX() + 0.5f) - heroX;
            float dy = (p.getY() + 0.5f) - heroY;
            if (dx * dx + dy * dy <= 1.75f * 1.75f) {
                int px = Math.round(worldToScreenX(p.getX() + 0.5f, originX, scale, x0));
                int py = Math.round(worldToScreenY(p.getY() + 0.5f, originY, scale, y0, h)) - Math.round(scale * 0.55f);
                String lbl;
                Color col;
                if (!porte.estFermee()) {
                    Salle dest = porte.getAutreSalle(salle);
                    lbl = "Porte ouverte -> " + (dest != null ? dest.getSalleNom() : "Sortie");
                    col = ThemeDungeon.ACCENT_GREEN;
                } else if (porte.necessiteTresor()) {
                    lbl = "Porte scellee (Tresor requis)";
                    col = ThemeDungeon.ACCENT_GOLD;
                } else {
                    lbl = "Porte verrouillee (Cle requise)";
                    col = ThemeDungeon.ACCENT_RED;
                }
                drawPill(g2, lbl, px, Math.max(24, py), col);
            }
        }
    }

    private void drawBottomPrompt(Graphics2D g2, int pw, int ph) {
        String msg = null;
        Color col = ThemeDungeon.ACCENT_GOLD;

        if (toastMessage != null && System.currentTimeMillis() < toastExpireMs) {
            msg = toastMessage;
            col = toastColor;
        } else if (model != null) {
            List<Item> under = model.getObjetsSousPieds();
            if (!under.isEmpty()) {
                msg = "[H] Ramasser : " + under.get(0).getNom();
                col = ThemeDungeon.ACCENT_GREEN;
            }
        }
        if (msg == null) return;
        drawPill(g2, msg, pw / 2, ph - 24, col);
    }

    private void drawPill(Graphics2D g2, String text, int cx, int cy, Color borderCol) {
        g2.setFont(ThemeDungeon.FONT_BOLD);
        FontMetrics fm = g2.getFontMetrics();
        int tw = fm.stringWidth(text);
        int bx = Math.max(8, Math.min(getWidth() - tw - 28, cx - tw / 2 - 10));
        int by = cy - 12;
        g2.setColor(new Color(14, 16, 24, 225));
        g2.fillRoundRect(bx, by, tw + 20, 24, 10, 10);
        g2.setColor(borderCol);
        g2.drawRoundRect(bx, by, tw + 20, 24, 10, 10);
        g2.drawString(text, bx + 10, by + 16);
    }

    private void drawNameTag(Graphics2D g2, String text, int cx, int y, Color col) {
        g2.setFont(new Font("SansSerif", Font.BOLD, 11));
        FontMetrics fm = g2.getFontMetrics();
        int tw = fm.stringWidth(text);
        g2.setColor(new Color(14, 16, 24, 190));
        g2.fillRoundRect(cx - tw / 2 - 5, y - 12, tw + 10, 15, 6, 6);
        g2.setColor(col);
        g2.drawString(text, cx - tw / 2, y - 1);
    }

    private float worldToScreenX(float wx, float originX, float scale, int x0) {
        return originX + (wx - x0) * scale;
    }

    private float worldToScreenY(float wy, float originY, float scale, int y0, int h) {
        return originY + ((y0 + h + 2) - wy) * scale;
    }

    private Porte findPorteAt(Salle salle, int wx, int wy) {
        Position p = new Position(wx, wy);
        for (Porte porte : salle.getPortes()) {
            if (p.equals(porte.getPosition())) {
                return porte;
            }
        }
        return null;
    }
}
