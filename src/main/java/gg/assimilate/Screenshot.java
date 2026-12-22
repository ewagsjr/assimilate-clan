package gg.assimilate;

import java.awt.Color;
import java.awt.Font;
import java.awt.FontMetrics;
import java.awt.Graphics2D;
import java.awt.Image;
import java.awt.RenderingHints;
import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.util.Base64;
import javax.imageio.ImageIO;
import net.runelite.client.ui.ColorScheme;
import net.runelite.client.ui.FontManager;

/** One game frame, encoded with a label above it. Encoding is slow, so use the worker thread. */
final class Screenshot {
    /** Three bytes each keeps even an incompressible frame under the site's 8 MB limit. */
    private static final int MAX_PIXELS = 1920 * 1080;
    static final int LABEL_HEIGHT = 44;
    private static final int LABEL_PADDING = 12;
    private static final float LABEL_FONT_SIZE = 32; // twice the RuneScape font's native size, so it stays sharp

    private final String label;
    private Image frame; // shared with other plugins, so never drawn on; released once encoded
    private String encoded;

    Screenshot(String label, Image frame) {
        this.label = label;
        this.frame = frame;
    }

    /** A base64 PNG. Drops from the same kill share it, so it is only encoded once. */
    String toBase64() throws IOException {
        if (encoded == null) {
            ByteArrayOutputStream png = new ByteArrayOutputStream();
            ImageIO.write(render(), "png", png);
            encoded = Base64.getEncoder().encodeToString(png.toByteArray());
            frame = null;
        }
        return encoded;
    }

    private BufferedImage render() {
        int frameWidth = frame.getWidth(null);
        int frameHeight = frame.getHeight(null);
        double shrink = Math.min(1, Math.sqrt((double) MAX_PIXELS / ((double) frameWidth * frameHeight)));
        int width = Math.max(1, (int) (frameWidth * shrink));
        int height = Math.max(1, (int) (frameHeight * shrink));

        BufferedImage result = new BufferedImage(width, LABEL_HEIGHT + height, BufferedImage.TYPE_INT_RGB);
        Graphics2D graphics = result.createGraphics();
        drawLabel(graphics, width);
        graphics.translate(0, LABEL_HEIGHT);
        graphics.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BICUBIC);
        graphics.drawImage(frame, 0, 0, width, height, null);
        graphics.dispose();
        return result;
    }

    private void drawLabel(Graphics2D graphics, int width) {
        graphics.setColor(ColorScheme.DARKER_GRAY_COLOR);
        graphics.fillRect(0, 0, width, LABEL_HEIGHT);
        Font font = FontManager.getRunescapeBoldFont().deriveFont(LABEL_FONT_SIZE);
        int available = width - 2 * LABEL_PADDING;
        while (font.getSize() > 1 && graphics.getFontMetrics(font).stringWidth(label) > available) {
            font = font.deriveFont(font.getSize2D() - 1); // widths are rounded, so they do not shrink evenly
        }
        FontMetrics metrics = graphics.getFontMetrics(font);
        graphics.setFont(font);
        graphics.setColor(Color.WHITE);
        int baseline = (LABEL_HEIGHT - metrics.getHeight()) / 2 + metrics.getAscent();
        graphics.drawString(label, LABEL_PADDING, baseline);
    }
}
