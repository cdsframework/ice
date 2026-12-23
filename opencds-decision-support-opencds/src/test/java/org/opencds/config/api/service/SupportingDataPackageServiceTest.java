package org.opencds.config.api.service;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Properties;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.opencds.config.api.dao.FileDao;
import org.opencds.config.api.model.SupportingData;

class SupportingDataPackageServiceTest
{
    private static SupportingData supportingData(final String packageId)
    {
        return new SupportingData("sd", null, "package", packageId, null, null, null);
    }

    @TempDir
    private Path packages;

    @Test
    void returnsMultiLineTextPackageUnchanged() throws IOException
    {
        final byte[] content = "first=1\nsecond=2\r\nthird=café\n".getBytes(StandardCharsets.UTF_8);
        Files.write(packages.resolve("concepts.properties"), content);

        final byte[] bytes = service().getPackageBytes(supportingData("concepts.properties"));

        assertArrayEquals(content, bytes);
        final Properties properties = new Properties();
        properties.load(new ByteArrayInputStream(bytes));
        assertEquals(3, properties.size());
    }

    @Test
    void returnsBinaryPackageUnchanged() throws IOException
    {
        final byte[] content = new byte[256];
        for (int i = 0; i < content.length; i++)
            content[i] = (byte) i;
        Files.write(packages.resolve("package.bin"), content);

        assertArrayEquals(content, service().getPackageBytes(supportingData("package.bin")));
    }

    @Test
    void isolatesCallersFromCachedPackageBytes() throws IOException
    {
        final byte[] content = { 1, 2, 3 };
        Files.write(packages.resolve("package.bin"), content);
        final SupportingDataPackageService service = service();

        final byte[] first = service.getPackageBytes(supportingData("package.bin"));
        first[0] = 9;

        assertArrayEquals(content, service.getPackageBytes(supportingData("package.bin")));
    }

    @Test
    void resolvesPackageFileByPackageId() throws IOException
    {
        Files.writeString(packages.resolve("package.bin"), "x");
        final SupportingDataPackageService service = service();

        assertTrue(service.exists(supportingData("package.bin")));
        assertEquals(packages.resolve("package.bin").toFile(), service.getFile(supportingData("package.bin")));
        assertFalse(service.exists(supportingData("missing.bin")));
        assertNull(service.getFile(supportingData("missing.bin")));
    }

    private SupportingDataPackageService service()
    {
        return new SupportingDataPackageService(new FileDao(packages));
    }
}
