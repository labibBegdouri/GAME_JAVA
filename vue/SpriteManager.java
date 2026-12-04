package vue;

import java.awt.Graphics2D;
import java.awt.Image;
import java.awt.RenderingHints;
import java.awt.image.BufferedImage;
import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.util.HashMap;
import java.util.Locale;
import java.util.Map;
import javax.imageio.ImageIO;
import javax.swing.ImageIcon;

import model.maps.Porte;
import model.personnages.Monstre;
import model.sac.Arme;
import model.sac.Cle;
import model.sac.Food;
import model.sac.Item;
import model.sac.Tresor;

/**
 * Gestionnaire centralisé et mise en cache des sprites PNG du donjon.
 */
public class SpriteManager {

    private static final String[] IMAGE_KEYS = {
        "hero", "allie",
        "monstre_goblin", "monstre_orc", "monstre_minotaur",
        "food_pomme", "food_pain", "food_viande", "food_ration",
        "arme", "cle", "tresor",
        "mur", "sol", "sortie",
        "porte_ouverte", "porte_verrouillee", "porte_scellee"
    };

    private final Map<String, BufferedImage> rawImages = new HashMap<>();
    private final Map<String, int[]> rawPixels = new HashMap<>();
    private final Map<String, BufferedImage> scaledImages = new HashMap<>();
    private final Map<String, ImageIcon> scaledIcons = new HashMap<>();

    public SpriteManager() {
        for (String key : IMAGE_KEYS) {
            BufferedImage img = loadImage(key + ".png");
            if (img != null) {
                rawImages.put(key, img);
                int w = img.getWidth();
                int h = img.getHeight();
                int[] px = new int[w * h];
                img.getRGB(0, 0, w, h, px, 0, w);
                rawPixels.put(key, px);
            }
        }
    }

    public int[] getPixels(String key) {
        return rawPixels.get(key);
    }

    public int getTextureSize(String key) {
        BufferedImage img = rawImages.get(key);
        return (img != null) ? img.getWidth() : 128;
    }

    private BufferedImage loadImage(String fileName) {
        String[] candidates = {
            "assets/images/" + fileName,
            "./assets/images/" + fileName
        };
        for (String path : candidates) {
            File f = new File(path);
            if (f.isFile()) {
                try {
                    return ImageIO.read(f);
                } catch (IOException ignored) {
                }
            }
        }
        try (InputStream is = SpriteManager.class.getResourceAsStream("/assets/images/" + fileName)) {
            if (is != null) {
                return ImageIO.read(is);
            }
        } catch (IOException ignored) {
        }
        return null;
    }

    public BufferedImage getScaled(String key, int size) {
        if (size <= 0) return null;
        String cacheKey = key + "@" + size;
        BufferedImage cached = scaledImages.get(cacheKey);
        if (cached != null) return cached;

        BufferedImage src = rawImages.get(key);
        if (src == null) return null;

        BufferedImage dst = new BufferedImage(size, size, BufferedImage.TYPE_INT_ARGB);
        Graphics2D g2 = dst.createGraphics();
        g2.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BILINEAR);
        g2.setRenderingHint(RenderingHints.KEY_RENDERING, RenderingHints.VALUE_RENDER_QUALITY);
        g2.drawImage(src, 0, 0, size, size, null);
        g2.dispose();
        scaledImages.put(cacheKey, dst);
        return dst;
    }

    public ImageIcon getIcon(String key, int size) {
        String cacheKey = key + "@" + size;
        ImageIcon cached = scaledIcons.get(cacheKey);
        if (cached != null) return cached;

        BufferedImage img = getScaled(key, size);
        if (img == null) return null;

        ImageIcon icon = new ImageIcon(img.getScaledInstance(size, size, Image.SCALE_SMOOTH));
        scaledIcons.put(cacheKey, icon);
        return icon;
    }

    public String keyForPorte(Porte porte) {
        if (porte == null || !porte.estFermee()) {
            return "porte_ouverte";
        }
        return porte.necessiteTresor() ? "porte_scellee" : "porte_verrouillee";
    }

    public String keyForMonstre(Monstre m) {
        if (m == null) return "monstre_goblin";
        String armeNom = (m.getArme() != null && m.getArme().getNom() != null)
                ? m.getArme().getNom().toLowerCase(Locale.ROOT)
                : "";
        if (armeNom.contains("hache") || armeNom.contains("dragon") || armeNom.contains("boss")) {
            return "monstre_minotaur";
        }
        if (armeNom.contains("massue") || armeNom.contains("fleau") || armeNom.contains("lourd")) {
            return "monstre_orc";
        }
        if (armeNom.contains("gourdin")) {
            return "monstre_goblin";
        }
        String nom = (m.getNom() != null) ? m.getNom() : "";
        int hash = Math.abs(nom.hashCode()) % 3;
        return switch (hash) {
            case 1 -> "monstre_orc";
            case 2 -> "monstre_minotaur";
            default -> "monstre_goblin";
        };
    }

    public String keyForFood(String nom) {
        if (nom == null) return "food_pomme";
        String low = nom.toLowerCase(Locale.ROOT);
        if (low.contains("pain") || low.contains("bread") || low.contains("brioche")) {
            return "food_pain";
        }
        if (low.contains("viande") || low.contains("jambon") || low.contains("steak") || low.contains("meat")) {
            return "food_viande";
        }
        if (low.contains("ration") || low.contains("fromage") || low.contains("cheese")) {
            return "food_ration";
        }
        if (low.contains("pomme") || low.contains("fruit") || low.contains("baie")) {
            return "food_pomme";
        }
        int hash = Math.abs(low.hashCode()) % 4;
        return switch (hash) {
            case 1 -> "food_pain";
            case 2 -> "food_viande";
            case 3 -> "food_ration";
            default -> "food_pomme";
        };
    }

    public String keyForItem(Item item) {
        if (item instanceof Food) return keyForFood(item.getNom());
        if (item instanceof Cle) return "cle";
        if (item instanceof Arme) return "arme";
        if (item instanceof Tresor) return "tresor";
        return "tresor";
    }
}
