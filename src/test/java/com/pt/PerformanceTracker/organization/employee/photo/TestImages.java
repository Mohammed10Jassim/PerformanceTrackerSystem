package com.pt.PerformanceTracker.organization.employee.photo;

import javax.imageio.ImageIO;
import java.awt.Color;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.Base64;
import java.util.zip.CRC32;

/** Small real images, and the metadata to put into them. */
final class TestImages
{
    static final String SECRET = "GPS 12.9716N 77.5946E";
    static final int WIDTH = 64;
    static final int HEIGHT = 32;

    private TestImages()
    {
    }

    /** Quarters: red, green / blue, white. */
    static byte[] encode(String format) throws IOException
    {
        BufferedImage image = new BufferedImage(WIDTH, HEIGHT, BufferedImage.TYPE_INT_RGB);
        for (int y = 0; y < HEIGHT; y++)
        {
            for (int x = 0; x < WIDTH; x++)
            {
                boolean left = x < WIDTH / 2;
                Color colour = y < HEIGHT / 2 ? (left ? Color.RED : Color.GREEN) : (left ? Color.BLUE : Color.WHITE);
                image.setRGB(x, y, colour.getRGB());
            }
        }
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        ImageIO.write(image, format, out);
        return out.toByteArray();
    }

    static byte[] jpeg() throws IOException
    {
        return encode("jpeg");
    }

    static byte[] png() throws IOException
    {
        return encode("png");
    }

    /** 1 x 1 pixel, lossy. */
    static byte[] webp()
    {
        return Base64.getDecoder().decode("UklGRiIAAABXRUJQVlA4IBYAAAAwAQCdASoBAAEADsD+JaQAA3AAAAAA");
    }

    /** The colours of the four quarters, e.g. "RG BW". */
    static String quarters(byte[] file) throws IOException
    {
        BufferedImage image = ImageIO.read(new ByteArrayInputStream(file));
        int w = image.getWidth();
        int h = image.getHeight();
        return "" + letter(image, w / 4, h / 4) + letter(image, w * 3 / 4, h / 4) + ' ' + letter(image, w / 4, h * 3 / 4) + letter(image, w * 3 / 4, h * 3 / 4);
    }

    private static char letter(BufferedImage image, int x, int y)
    {
        Color colour = new Color(image.getRGB(x, y));
        boolean r = colour.getRed() > 128;
        boolean g = colour.getGreen() > 128;
        boolean b = colour.getBlue() > 128;
        return r && g && b ? 'W' : r ? 'R' : g ? 'G' : b ? 'B' : '?';
    }

    static byte[] exif(int orientation)
    {
        byte[] secret = ascii(SECRET);
        return ByteBuffer.allocate(26 + secret.length).order(ByteOrder.LITTLE_ENDIAN).put(ascii("II")).putShort((short) 42).putInt(8)
                .putShort((short) 1).putShort((short) 0x0112).putShort((short) 3).putInt(1).putShort((short) orientation).putShort((short) 0)
                .putInt(0).put(secret).array();
    }

    static byte[] segment(int marker, String header, byte[] data)
    {
        return ByteBuffer.allocate(4 + header.length() + data.length).put((byte) 0xFF).put((byte) marker)
                .putShort((short) (2 + header.length() + data.length)).put(ascii(header)).put(data).array();
    }

    static byte[] jpegWithExif(int orientation) throws IOException
    {
        return insert(jpeg(), 2, segment(0xE1, "Exif\0\0", exif(orientation)));
    }

    static byte[] pngChunk(String type, byte[] data)
    {
        byte[] body = concat(ascii(type), data);
        CRC32 checksum = new CRC32();
        checksum.update(body);
        return ByteBuffer.allocate(data.length + 12).putInt(data.length).put(body).putInt((int) checksum.getValue()).array();
    }

    static byte[] webpChunk(String type, byte[] data)
    {
        return ByteBuffer.allocate(8 + data.length + data.length % 2).order(ByteOrder.LITTLE_ENDIAN).put(ascii(type)).putInt(data.length).put(data).array();
    }

    static byte[] webpFile(byte[]... chunks)
    {
        byte[] body = concat(chunks);
        return ByteBuffer.allocate(12 + body.length).order(ByteOrder.LITTLE_ENDIAN).put(ascii("RIFF")).putInt(4 + body.length).put(ascii("WEBP")).put(body).array();
    }

    /** The picture of {@link #webp()} with EXIF, XMP and a colour profile, as cameras and editors write it. */
    static byte[] webpWithMetadata()
    {
        byte[] flagsAndSize = {0x20 | 0x08 | 0x04, 0, 0, 0, 0, 0, 0, 0, 0, 0};
        byte[] picture = Arrays.copyOfRange(webp(), 12, webp().length);
        return webpFile(webpChunk("VP8X", flagsAndSize), webpChunk("ICCP", ascii("profile")), picture,
                webpChunk("EXIF", exif(1)), webpChunk("XMP ", ascii("<x>" + SECRET + "</x>")));
    }

    static byte[] insert(byte[] file, int at, byte[]... parts)
    {
        return concat(Arrays.copyOf(file, at), concat(parts), Arrays.copyOfRange(file, at, file.length));
    }

    static byte[] concat(byte[]... parts)
    {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        for (byte[] part : parts)
        {
            out.writeBytes(part);
        }
        return out.toByteArray();
    }

    static byte[] ascii(String value)
    {
        return value.getBytes(StandardCharsets.ISO_8859_1);
    }

    static String text(byte[] file)
    {
        return new String(file, StandardCharsets.ISO_8859_1);
    }
}
