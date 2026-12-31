package com.pt.PerformanceTracker.organization.employee.photo;

import com.pt.PerformanceTracker.common.exception.InvalidFieldException;

import javax.imageio.IIOImage;
import javax.imageio.ImageIO;
import javax.imageio.ImageReader;
import javax.imageio.ImageWriteParam;
import javax.imageio.ImageWriter;
import javax.imageio.stream.MemoryCacheImageInputStream;
import javax.imageio.stream.MemoryCacheImageOutputStream;
import java.awt.image.BufferedImage;
import java.awt.image.Raster;
import java.awt.image.WritableRaster;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.Set;
import java.util.zip.CRC32;

/**
 * Detects the image type from the bytes and removes everything that is not needed to show the
 * picture (EXIF with GPS location, XMP, comments, data after the image). Colour profiles stay.
 * Works on the file structure, because Java cannot decode WebP; only a JPEG that must be rotated
 * is decoded and saved again.
 */
public final class PhotoCleaner
{
    /* A larger picture would need too much memory to rotate; it keeps its rotation flag instead. */
    private static final long MAX_PIXELS_TO_ROTATE = 16_000_000;
    private static final float JPEG_QUALITY = 0.9f;

    private static final byte[] PNG_SIGNATURE = {(byte) 0x89, 'P', 'N', 'G', '\r', '\n', 0x1A, '\n'};
    private static final Set<String> PNG_CHUNKS = Set.of("IHDR", "PLTE", "IDAT", "IEND", "tRNS", "cHRM", "gAMA", "iCCP", "sBIT", "sRGB",
            "cICP", "mDCV", "cLLI", "bKGD", "hIST", "pHYs", "sPLT", "acTL", "fcTL", "fdAT");
    private static final Set<String> WEBP_CHUNKS = Set.of("VP8 ", "VP8L", "VP8X", "ALPH", "ANIM", "ANMF", "ICCP");
    private static final int WEBP_EXIF_AND_XMP_FLAGS = 0x08 | 0x04;

    private PhotoCleaner()
    {
    }

    /** @throws InvalidFieldException when the file is not a complete JPEG, PNG or WebP image */
    public static Photo clean(byte[] file)
    {
        try
        {
            if (startsWith(file, 0, new byte[]{(byte) 0xFF, (byte) 0xD8, (byte) 0xFF}))
            {
                return new Photo("image/jpeg", cleanJpeg(file));
            }
            if (startsWith(file, 0, PNG_SIGNATURE))
            {
                return new Photo("image/png", cleanPng(file));
            }
            if (startsWith(file, 0, ascii("RIFF")) && startsWith(file, 8, ascii("WEBP")))
            {
                return new Photo("image/webp", cleanWebp(file));
            }
        }
        catch (IOException | RuntimeException ex)
        {
            // Broken structure: a length that points outside the file, a missing part, undecodable data.
        }
        throw new InvalidFieldException("file", PhotoMessages.WRONG_TYPE);
    }

    // ----- JPEG: FF marker, 2-byte length, data; compressed data follows each SOS segment -----

    private static byte[] cleanJpeg(byte[] in) throws IOException
    {
        ByteBuffer data = ByteBuffer.wrap(in);
        ByteArrayOutputStream image = new ByteArrayOutputStream(in.length);
        ByteArrayOutputStream colourProfile = new ByteArrayOutputStream();
        int orientation = 1;
        long pixels = 0;
        int components = 0;
        boolean hasImageData = false;

        image.write(in, 0, 2);
        int pos = 2;
        while (true)
        {
            require(in[pos] == (byte) 0xFF);
            while (in[pos] == (byte) 0xFF)
            {
                pos++;
            }
            int marker = in[pos++] & 0xFF;

            if (marker == 0xD9)
            {
                // Anything after the end is dropped: phones append previews and videos with their own EXIF.
                require(hasImageData);
                image.write(0xFF);
                image.write(marker);
                break;
            }

            int length = data.getShort(pos) & 0xFFFF;
            int next = pos + length;
            require(marker >= 0xC0 && marker != 0xD8 && length >= 2 && next <= in.length);

            if (marker == 0xE1 && startsWith(in, pos + 2, ascii("Exif\0\0")))
            {
                orientation = readOrientation(Arrays.copyOfRange(in, pos + 8, next));
            }

            boolean frameHeader = marker <= 0xCF && marker != 0xC4 && marker != 0xC8 && marker != 0xCC;
            if (frameHeader)
            {
                pixels = (long) (data.getShort(pos + 3) & 0xFFFF) * (data.getShort(pos + 5) & 0xFFFF);
                components = in[pos + 7];
                require(pixels > 0);
            }

            boolean applicationData = marker >= 0xE0 && marker <= 0xEF;
            boolean needed = marker == 0xE0 && startsWith(in, pos + 2, ascii("JFIF\0"))
                    || marker == 0xEE && startsWith(in, pos + 2, ascii("Adobe"));
            if (marker == 0xE2 && startsWith(in, pos + 2, ascii("ICC_PROFILE\0")))
            {
                writeSegment(colourProfile, marker, in, pos, length);
            }
            else if (needed || !applicationData && marker != 0xFE)
            {
                writeSegment(image, marker, in, pos, length);
            }
            pos = next;

            if (marker == 0xDA)
            {
                require(pixels > 0);
                hasImageData = true;
                while (in[pos] != (byte) 0xFF || in[pos + 1] == 0 || (in[pos + 1] & 0xF8) == 0xD0)
                {
                    pos++;
                }
                image.write(in, next, pos - next);
            }
        }

        byte[] result = image.toByteArray();
        if (orientation != 1)
        {
            // Java cannot decode four-colour (CMYK) JPEGs.
            result = components == 4 || pixels > MAX_PIXELS_TO_ROTATE
                    ? insertAfterJpegHeader(result, orientationOnlyExif(orientation))
                    : rotateJpeg(result, orientation);
        }
        return insertAfterJpegHeader(result, colourProfile.toByteArray());
    }

    private static void writeSegment(ByteArrayOutputStream out, int marker, byte[] in, int pos, int length)
    {
        out.write(0xFF);
        out.write(marker);
        out.write(in, pos, length);
    }

    private static byte[] insertAfterJpegHeader(byte[] jpeg, byte[] segments)
    {
        boolean jfif = jpeg[2] == (byte) 0xFF && jpeg[3] == (byte) 0xE0;
        int at = jfif ? 4 + (ByteBuffer.wrap(jpeg).getShort(4) & 0xFFFF) : 2;
        return ByteBuffer.allocate(jpeg.length + segments.length)
                .put(jpeg, 0, at).put(segments).put(jpeg, at, jpeg.length - at).array();
    }

    /* EXIF is a TIFF file. Unreadable EXIF is removed like any other, so it only means "not rotated". */
    private static int readOrientation(byte[] tiff)
    {
        try
        {
            ByteBuffer data = ByteBuffer.wrap(tiff).order(tiff[0] == 'I' ? ByteOrder.LITTLE_ENDIAN : ByteOrder.BIG_ENDIAN);
            int directory = data.getInt(4);
            int entries = data.getShort(directory) & 0xFFFF;
            for (int i = 0; i < entries; i++)
            {
                int entry = directory + 2 + i * 12;
                if (data.getShort(entry) == 0x0112)
                {
                    int orientation = data.getShort(entry + 8);
                    return orientation >= 1 && orientation <= 8 ? orientation : 1;
                }
            }
        }
        catch (IndexOutOfBoundsException ex)
        {
            // fall through
        }
        return 1;
    }

    private static byte[] orientationOnlyExif(int orientation)
    {
        return ByteBuffer.allocate(36).putShort((short) 0xFFE1).putShort((short) 34).put(ascii("Exif\0\0"))
                .put(ascii("MM")).putShort((short) 42).putInt(8)
                .putShort((short) 1).putShort((short) 0x0112).putShort((short) 3).putInt(1).putShort((short) orientation).putShort((short) 0)
                .putInt(0).array();
    }

    /* Copies the colour values as they are; the colour profile is put back afterwards. */
    private static byte[] rotateJpeg(byte[] jpeg, int orientation) throws IOException
    {
        Raster source = decodeJpeg(jpeg).getRaster();
        int width = source.getWidth();
        int height = source.getHeight();
        boolean swapped = orientation >= 5;

        BufferedImage upright = new BufferedImage(swapped ? height : width, swapped ? width : height,
                source.getNumBands() == 1 ? BufferedImage.TYPE_BYTE_GRAY : BufferedImage.TYPE_3BYTE_BGR);
        WritableRaster target = upright.getRaster();
        int[] pixel = new int[source.getNumBands()];

        for (int y = 0; y < height; y++)
        {
            for (int x = 0; x < width; x++)
            {
                int right = width - 1 - x;
                int bottom = height - 1 - y;
                source.getPixel(x, y, pixel);
                switch (orientation)
                {
                    case 2 -> target.setPixel(right, y, pixel);
                    case 3 -> target.setPixel(right, bottom, pixel);
                    case 4 -> target.setPixel(x, bottom, pixel);
                    case 5 -> target.setPixel(y, x, pixel);
                    case 6 -> target.setPixel(bottom, x, pixel);
                    case 7 -> target.setPixel(bottom, right, pixel);
                    default -> target.setPixel(y, right, pixel);
                }
            }
        }
        return encodeJpeg(upright);
    }

    private static BufferedImage decodeJpeg(byte[] jpeg) throws IOException
    {
        ImageReader reader = ImageIO.getImageReadersByFormatName("jpeg").next();
        try (var input = new MemoryCacheImageInputStream(new ByteArrayInputStream(jpeg)))
        {
            reader.setInput(input, true, true);
            return reader.read(0);
        }
        finally
        {
            reader.dispose();
        }
    }

    private static byte[] encodeJpeg(BufferedImage image) throws IOException
    {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        ImageWriter writer = ImageIO.getImageWritersByFormatName("jpeg").next();
        try (var output = new MemoryCacheImageOutputStream(out))
        {
            ImageWriteParam param = writer.getDefaultWriteParam();
            param.setCompressionMode(ImageWriteParam.MODE_EXPLICIT);
            param.setCompressionQuality(JPEG_QUALITY);
            writer.setOutput(output);
            writer.write(null, new IIOImage(image, null, null), param);
        }
        finally
        {
            writer.dispose();
        }
        return out.toByteArray();
    }

    // ----- PNG: 4-byte length, 4-letter type, data, checksum -----

    private static byte[] cleanPng(byte[] in)
    {
        ByteBuffer data = ByteBuffer.wrap(in);
        ByteArrayOutputStream out = new ByteArrayOutputStream(in.length);
        out.write(in, 0, 8);

        boolean hasImageData = false;
        int pos = 8;
        while (true)
        {
            int length = data.getInt(pos);
            require(length >= 0 && length <= in.length - pos - 12);
            String type = text(in, pos + 4);

            CRC32 checksum = new CRC32();
            checksum.update(in, pos + 4, length + 4);
            require((int) checksum.getValue() == data.getInt(pos + 8 + length));
            require(type.equals("IHDR") == (pos == 8));

            if (type.equals("IHDR"))
            {
                require(length == 13 && data.getInt(pos + 8) > 0 && data.getInt(pos + 12) > 0);
            }
            hasImageData |= type.equals("IDAT");

            if (PNG_CHUNKS.contains(type))
            {
                out.write(in, pos, length + 12);
            }
            else
            {
                // An upper-case first letter means the image cannot be shown without this chunk.
                require(Character.isLowerCase(type.charAt(0)));
            }
            pos += length + 12;

            if (type.equals("IEND"))
            {
                require(hasImageData);
                return out.toByteArray();
            }
        }
    }

    // ----- WebP: RIFF header, then 4-letter type, 4-byte length, data padded to an even length -----

    private static byte[] cleanWebp(byte[] in)
    {
        ByteBuffer data = ByteBuffer.wrap(in).order(ByteOrder.LITTLE_ENDIAN);
        long end = 8 + Integer.toUnsignedLong(data.getInt(4));
        require(end <= in.length);

        ByteArrayOutputStream out = new ByteArrayOutputStream(in.length);
        out.write(in, 0, 12);
        boolean hasImageData = false;
        int pos = 12;
        while (pos < end)
        {
            String type = text(in, pos);
            long length = Integer.toUnsignedLong(data.getInt(pos + 4));
            long next = pos + 8 + length + (length & 1);
            require(next <= end);
            int start = pos + 8;

            if (type.equals("VP8 "))
            {
                require(startsWith(in, start + 3, new byte[]{(byte) 0x9D, 0x01, 0x2A}));
            }
            if (type.equals("VP8L"))
            {
                require(in[start] == 0x2F);
            }
            hasImageData |= type.equals("VP8 ") || type.equals("VP8L") || type.equals("ANMF");

            if (WEBP_CHUNKS.contains(type))
            {
                int written = out.size();
                byte[] chunk = Arrays.copyOfRange(in, pos, (int) next);
                if (type.equals("VP8X"))
                {
                    require(length >= 10 && written == 12);
                    chunk[8] &= ~WEBP_EXIF_AND_XMP_FLAGS;
                }
                out.write(chunk, 0, chunk.length);
            }
            pos = (int) next;
        }
        require(hasImageData);

        byte[] result = out.toByteArray();
        ByteBuffer.wrap(result).order(ByteOrder.LITTLE_ENDIAN).putInt(4, result.length - 8);
        return result;
    }

    // ----- helpers -----

    private static void require(boolean valid)
    {
        if (!valid)
        {
            throw new IllegalArgumentException("Broken image");
        }
    }

    private static boolean startsWith(byte[] in, int from, byte[] expected)
    {
        return in.length >= from + expected.length && Arrays.equals(in, from, from + expected.length, expected, 0, expected.length);
    }

    private static byte[] ascii(String value)
    {
        return value.getBytes(StandardCharsets.US_ASCII);
    }

    private static String text(byte[] in, int from)
    {
        return new String(in, from, 4, StandardCharsets.ISO_8859_1);
    }
}
