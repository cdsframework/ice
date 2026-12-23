package org.opencds.service.evaluate;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.opencds.common.exceptions.InvalidDriDataFormatException;
import org.opencds.vmr.v1_0.schema.CDSInput;

class CDSInputEntryPointTest
{
    private static final String CDS_INPUT = """
                                            <ns:cdsInput xmlns:ns="org.opencds.vmr.v1_0.schema.cdsinput"><templateId root="%s"/>%s</ns:cdsInput>""";

    private static byte[] payload(final String doctype, final String body)
    {
        return ("<?xml version=\"1.0\" encoding=\"UTF-8\"?>" + doctype + body).getBytes(StandardCharsets.UTF_8);
    }

    @TempDir
    private Path directory;

    @Test
    void parsesOrdinaryInput()
    {
        final CDSInput cdsInput =
                CDSInputEntryPoint.buildInput(payload("", CDS_INPUT.formatted("2.16.840.1.113883.3.795.11.1.1", "")));

        assertEquals("2.16.840.1.113883.3.795.11.1.1", cdsInput.getTemplateId().getFirst().getRoot());
    }

    @Test
    void rejectsInternalEntityDeclarations()
    {
        final byte[] payload = payload("<!DOCTYPE x [<!ENTITY e \"expanded\">]>", CDS_INPUT.formatted("&e;", ""));

        assertThrows(InvalidDriDataFormatException.class, () -> CDSInputEntryPoint.buildInput(payload));
    }

    @Test
    void rejectsExternalEntityDeclarations() throws IOException
    {
        final Path secret = Files.writeString(directory.resolve("secret.txt"), "secret");
        final byte[] payload = payload("<!DOCTYPE x [<!ENTITY e SYSTEM \"" + secret.toUri() + "\">]>",
                CDS_INPUT.formatted("x", "<junk>&e;</junk>"));

        assertThrows(InvalidDriDataFormatException.class, () -> CDSInputEntryPoint.buildInput(payload));
    }
}
