package com.pt.PerformanceTracker.organization.employee.photo;

import com.pt.PerformanceTracker.common.exception.InvalidFieldException;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import java.io.IOException;
import java.util.Arrays;
import java.util.List;
import java.util.Random;

import static com.pt.PerformanceTracker.organization.employee.photo.TestImages.*;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class PhotoCleanerTest
{
    private static final byte[] PROFILE = segment(0xE2, "ICC_PROFILE\0", ascii("\1\1my profile"));

    @Test
    void imagesWithoutMetadataStayTheSame() throws IOException
    {
        assertThat(PhotoCleaner.clean(jpeg())).satisfies(photo ->
        {
            assertThat(photo.contentType()).isEqualTo("image/jpeg");
            assertThat(photo.data()).isEqualTo(jpeg());
        });
        assertThat(PhotoCleaner.clean(png()).contentType()).isEqualTo("image/png");
        assertThat(PhotoCleaner.clean(png()).data()).isEqualTo(png());
        assertThat(PhotoCleaner.clean(webp()).contentType()).isEqualTo("image/webp");
        assertThat(PhotoCleaner.clean(webp()).data()).isEqualTo(webp());
    }

    @Test
    void jpegMetadataIsRemovedAndTheProfileKept() throws IOException
    {
        byte[] file = insert(jpeg(), 2, segment(0xE1, "Exif\0\0", exif(1)), segment(0xE1, "http://ns.adobe.com/xap/1.0/\0", ascii(SECRET)),
                PROFILE, segment(0xED, "Photoshop 3.0\0", ascii(SECRET)), segment(0xFE, "", ascii(SECRET)));
        // Phones append further images or a video, each with its own EXIF.
        byte[] cleaned = PhotoCleaner.clean(concat(file, jpegWithExif(1))).data();

        assertThat(text(cleaned)).doesNotContain(SECRET, "Exif", "adobe.com").contains("my profile");
        assertThat(quarters(cleaned)).isEqualTo("RG BW");
        assertThat(cleaned).hasSize(jpeg().length + PROFILE.length);
    }

    @ParameterizedTest
    @CsvSource({"1,RG BW", "2,GR WB", "3,WB GR", "4,BW RG", "5,RB GW", "6,BR WG", "7,WG BR", "8,GW RB"})
    void jpegIsStoredUpright(int orientation, String expected) throws IOException
    {
        byte[] cleaned = PhotoCleaner.clean(insert(jpegWithExif(orientation), 2, PROFILE)).data();

        assertThat(quarters(cleaned)).isEqualTo(expected);
        var image = javax.imageio.ImageIO.read(new java.io.ByteArrayInputStream(cleaned));
        assertThat(image.getWidth()).isEqualTo(orientation >= 5 ? HEIGHT : WIDTH);
        assertThat(image.getHeight()).isEqualTo(orientation >= 5 ? WIDTH : HEIGHT);
        assertThat(text(cleaned)).doesNotContain(SECRET, "Exif").contains("my profile");
    }

    @Test
    void hugeJpegIsNotDecodedAndKeepsOnlyItsRotationFlag() throws IOException
    {
        byte[] file = jpegWithExif(6);
        int size = text(file).indexOf("\u00FF\u00C0") + 5;
        Arrays.fill(file, size, size + 4, (byte) 0xF0);

        String cleaned = text(PhotoCleaner.clean(file).data());
        assertThat(cleaned).contains("Exif\0\0MM\0*\0\0\0\b\0\1\1\22\0\3\0\0\0\1\0\6").doesNotContain(SECRET);
    }

    @Test
    void pngMetadataIsRemoved() throws IOException
    {
        byte[] file = insert(png(), 33, pngChunk("eXIf", exif(1)), pngChunk("tEXt", ascii("Comment\0" + SECRET)), pngChunk("iTXt", ascii(SECRET)),
                pngChunk("gAMA", new byte[]{0, 0, (byte) 0xB1, (byte) 0x8F}));
        byte[] cleaned = PhotoCleaner.clean(concat(file, ascii(SECRET))).data();

        assertThat(text(cleaned)).doesNotContain(SECRET, "eXIf", "tEXt", "iTXt").contains("gAMA");
        assertThat(quarters(cleaned)).isEqualTo("RG BW");
    }

    @Test
    void webpMetadataIsRemovedAndTheHeaderUpdated()
    {
        byte[] cleaned = PhotoCleaner.clean(webpWithMetadata()).data();

        byte[] picture = Arrays.copyOfRange(webp(), 12, webp().length);
        assertThat(cleaned).isEqualTo(webpFile(webpChunk("VP8X", new byte[]{0x20, 0, 0, 0, 0, 0, 0, 0, 0, 0}), webpChunk("ICCP", ascii("profile")), picture));
    }

    @Test
    void otherFilesAreRefused() throws IOException
    {
        byte[] badChecksum = png();
        badChecksum[45] ^= 1;
        for (byte[] file : List.of(ascii("just text"), ascii("GIF89a......"), ascii("%PDF-1.7"), ascii("<svg/>"), new byte[1], badChecksum,
                webpFile(), webpFile(webpChunk("EXIF", exif(1))), webpFile(webpChunk("VP8 ", new byte[20])),
                concat(new byte[]{(byte) 0xFF, (byte) 0xD8, (byte) 0xFF}, ascii("text renamed to jpg"))))
        {
            assertRefused(file);
        }
    }

    @Test
    void filesCutOffAnywhereAreRefused() throws IOException
    {
        for (byte[] file : List.of(jpegWithExif(6), png(), webpWithMetadata()))
        {
            for (int length = 0; length < file.length; length++)
            {
                assertRefused(Arrays.copyOf(file, length));
            }
        }
    }

    /** Never any other exception, whatever is damaged. */
    @Test
    void damagedFilesNeverFailUnexpectedly() throws IOException
    {
        Random random = new Random(7);
        for (byte[] original : List.of(jpegWithExif(6), png(), webpWithMetadata()))
        {
            for (int i = 0; i < 3000; i++)
            {
                byte[] file = original.clone();
                file[random.nextInt(file.length)] = (byte) random.nextInt(256);
                file[random.nextInt(file.length)] = (byte) random.nextInt(256);
                try
                {
                    PhotoCleaner.clean(file);
                }
                catch (InvalidFieldException expected)
                {
                    assertThat(expected).hasMessage(PhotoMessages.WRONG_TYPE);
                }
            }
        }
    }

    private static void assertRefused(byte[] file)
    {
        assertThatThrownBy(() -> PhotoCleaner.clean(file)).isInstanceOf(InvalidFieldException.class).hasMessage(PhotoMessages.WRONG_TYPE);
    }
}
