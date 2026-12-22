package gg.assimilate;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.util.Base64;
import java.util.List;
import java.util.Random;
import javax.imageio.ImageIO;
import org.junit.Test;

public class ScreenshotTest {
    private static final String LABEL = "Spec Iron · Cowhide · Cow · Dec 22, 11:55 AM CST";
    private static final int WHITE = Color.WHITE.getRGB();

    @Test
    public void wholeGameIsSentAndTheSharedFrameIsUntouched() throws Exception {
        BufferedImage frame = whiteFrame(800, 600);
        BufferedImage sent = game(decode(new Screenshot(LABEL, frame).toBase64()));
        assertEquals(800, sent.getWidth());
        assertEquals(600, sent.getHeight());
        for (int y = 0; y < 600; y++) {
            for (int x = 0; x < 800; x++) {
                assertEquals(WHITE, sent.getRGB(x, y));
                assertEquals(WHITE, frame.getRGB(x, y));
            }
        }
    }

    @Test
    public void largeFramesShrinkButKeepTheirShape() throws Exception {
        BufferedImage sent = game(decode(new Screenshot(LABEL, whiteFrame(5120, 1440)).toBase64()));
        assertTrue(sent.getWidth() * sent.getHeight() <= 1920 * 1080);
        assertEquals(5120 / 1440.0, sent.getWidth() / (double) sent.getHeight(), 0.01);
    }

    @Test
    public void labelSitsAboveTheGameAndFitsNarrowWindows() throws Exception {
        for (String label : List.of(LABEL, LABEL + LABEL + LABEL)) {
            Screenshot screenshot = new Screenshot(label, whiteFrame(765, 503));
            BufferedImage sent = decode(screenshot.toBase64());
            assertEquals(503 + Screenshot.LABEL_HEIGHT, sent.getHeight());
            int last = 0;
            for (int x = 0; x < sent.getWidth(); x++) {
                for (int y = 0; y < Screenshot.LABEL_HEIGHT; y++) {
                    last = sent.getRGB(x, y) == WHITE ? x : last;
                }
            }
            assertTrue("Label is drawn", last > 300);
            assertTrue("Label is not cut off", last < sent.getWidth() - 5);
            assertEquals(WHITE, game(sent).getRGB(0, 0));
        }
    }

    @Test
    public void noisyFrameStillFitsTheUploadLimit() throws Exception {
        BufferedImage noise = new BufferedImage(1920, 1080, BufferedImage.TYPE_INT_RGB);
        Random random = new Random(1);
        for (int y = 0; y < noise.getHeight(); y++) {
            for (int x = 0; x < noise.getWidth(); x++) {
                noise.setRGB(x, y, random.nextInt());
            }
        }
        String encoded = new Screenshot(LABEL, noise).toBase64();
        assertTrue(Base64.getDecoder().decode(encoded).length < 8 * 1024 * 1024);
    }

    private static BufferedImage whiteFrame(int width, int height) {
        BufferedImage frame = new BufferedImage(width, height, BufferedImage.TYPE_INT_ARGB);
        Graphics2D graphics = frame.createGraphics();
        graphics.setColor(Color.WHITE);
        graphics.fillRect(0, 0, width, height);
        graphics.dispose();
        return frame;
    }

    /** The picture without its label. */
    private static BufferedImage game(BufferedImage sent) {
        int height = sent.getHeight() - Screenshot.LABEL_HEIGHT;
        return sent.getSubimage(0, Screenshot.LABEL_HEIGHT, sent.getWidth(), height);
    }

    private static BufferedImage decode(String base64) throws Exception {
        return ImageIO.read(new ByteArrayInputStream(Base64.getDecoder().decode(base64)));
    }
}
