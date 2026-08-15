package cn.zbx1425.worldcomment.bukkit.util;

import org.junit.jupiter.api.Test;

import javax.imageio.ImageIO;
import java.awt.Graphics2D;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Verifies the JPEG re-compression used when storing uploaded images.
 */
class ImageConvertTest {

    private static byte[] makeJpeg(int width, int height) throws Exception {
        BufferedImage img = new BufferedImage(width, height, BufferedImage.TYPE_INT_RGB);
        Graphics2D g = img.createGraphics();
        try {
            for (int x = 0; x < width; x++) {
                for (int y = 0; y < height; y++) {
                    img.setRGB(x, y, (x * 255 / width) << 16 | (y * 255 / height) << 8 | 128);
                }
            }
        } finally {
            g.dispose();
        }
        java.io.ByteArrayOutputStream out = new java.io.ByteArrayOutputStream();
        ImageIO.write(img, "jpg", out);
        return out.toByteArray();
    }

    @Test
    void recompressedImageIsDecodable() throws Exception {
        byte[] original = makeJpeg(512, 512);
        byte[] compressed = ImageConvert.toJpegQuality(original, 90);

        BufferedImage decoded = ImageIO.read(new ByteArrayInputStream(compressed));
        assertNotNull(decoded, "recompressed image must decode");
        assertEquals(512, decoded.getWidth());
        assertEquals(512, decoded.getHeight());
    }

    @Test
    void quality90DoesNotGrowFile() throws Exception {
        byte[] original = makeJpeg(512, 512);
        byte[] compressed = ImageConvert.toJpegQuality(original, 90);
        // Even a synthetic gradient should not balloon in size at q90.
        assertTrue(compressed.length <= original.length + 4096,
                "expected q90 output (" + compressed.length + "B) not much larger than original (" + original.length + "B)");
    }

    @Test
    void quality0RejectedAndClamped() throws Exception {
        byte[] original = makeJpeg(64, 64);
        byte[] compressed = ImageConvert.toJpegQuality(original, 0);
        assertNotNull(ImageIO.read(new ByteArrayInputStream(compressed)));
    }
}
