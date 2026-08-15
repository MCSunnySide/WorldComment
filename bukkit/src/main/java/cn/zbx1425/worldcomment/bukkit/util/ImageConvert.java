package cn.zbx1425.worldcomment.bukkit.util;

import javax.imageio.IIOImage;
import javax.imageio.ImageIO;
import javax.imageio.ImageWriteParam;
import javax.imageio.ImageWriter;
import javax.imageio.plugins.jpeg.JPEGImageWriteParam;
import javax.imageio.stream.MemoryCacheImageOutputStream;
import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.util.Locale;

/**
 * Server-side image conversion (pure AWT, headless-safe). Used to generate
 * thumbnails for uploaded screenshots.
 */
public final class ImageConvert {

    private ImageConvert() {
    }

    public static byte[] toJpegScaled(byte[] imageBytes, int maxWidth) throws IOException {
        BufferedImage original = ImageIO.read(new ByteArrayInputStream(imageBytes));
        if (original == null) {
            throw new IOException("Failed to read image");
        }

        int originalWidth = original.getWidth();
        int originalHeight = original.getHeight();
        int scaledWidth = Math.min(originalWidth, maxWidth);
        int scaledHeight = (int) ((float) originalHeight * scaledWidth / originalWidth);

        BufferedImage scaled = new BufferedImage(scaledWidth, scaledHeight, BufferedImage.TYPE_INT_RGB);
        Graphics2D g2d = scaled.createGraphics();
        try {
            g2d.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BICUBIC);
            g2d.setRenderingHint(RenderingHints.KEY_RENDERING, RenderingHints.VALUE_RENDER_QUALITY);
            g2d.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            g2d.setColor(Color.BLACK);
            g2d.fillRect(0, 0, scaledWidth, scaledHeight);
            g2d.drawImage(original, 0, 0, scaledWidth, scaledHeight, null);
        } finally {
            g2d.dispose();
        }

        return encodeJpeg(scaled, 0.85f);
    }

    /**
     * Re-encode the image as JPEG at the given quality (1-100) without scaling.
     * Used to compress uploaded screenshots before they are stored.
     */
    public static byte[] toJpegQuality(byte[] imageBytes, int quality) throws IOException {
        BufferedImage original = ImageIO.read(new ByteArrayInputStream(imageBytes));
        if (original == null) {
            throw new IOException("Failed to read image");
        }
        return encodeJpeg(original, Math.max(1, Math.min(100, quality)) / 100f);
    }

    private static byte[] encodeJpeg(BufferedImage image, float quality) throws IOException {
        // JPEG has no alpha channel; flatten onto black to avoid artifacts.
        BufferedImage target = image;
        if (image.getType() != BufferedImage.TYPE_INT_RGB) {
            BufferedImage rgb = new BufferedImage(image.getWidth(), image.getHeight(), BufferedImage.TYPE_INT_RGB);
            Graphics2D g2d = rgb.createGraphics();
            try {
                g2d.setColor(Color.BLACK);
                g2d.fillRect(0, 0, rgb.getWidth(), rgb.getHeight());
                g2d.drawImage(image, 0, 0, null);
            } finally {
                g2d.dispose();
            }
            target = rgb;
        }

        ByteArrayOutputStream out = new ByteArrayOutputStream();
        ImageWriter writer = ImageIO.getImageWritersByFormatName("jpg").next();
        JPEGImageWriteParam param = new JPEGImageWriteParam(Locale.getDefault());
        param.setCompressionMode(ImageWriteParam.MODE_EXPLICIT);
        param.setCompressionQuality(Math.max(0.01f, Math.min(1f, quality)));
        try (MemoryCacheImageOutputStream stream = new MemoryCacheImageOutputStream(out)) {
            writer.setOutput(stream);
            writer.write(null, new IIOImage(target, null, null), param);
        } finally {
            writer.dispose();
        }
        return out.toByteArray();
    }
}
