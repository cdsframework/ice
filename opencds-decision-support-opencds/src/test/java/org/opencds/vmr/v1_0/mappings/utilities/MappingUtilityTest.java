package org.opencds.vmr.v1_0.mappings.utilities;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotSame;

import org.junit.jupiter.api.Test;
import org.opencds.vmr.v1_0.internal.datatypes.CD;

class MappingUtilityTest
{
    @Test
    void mapsEachMissingCodeToItsOwnNoInformationValue()
    {
        final CD first = MappingUtility.cD2CDInternal(null);
        final CD second = MappingUtility.cD2CDInternal(new org.opencds.vmr.v1_0.schema.CD());

        assertNotSame(first, second);

        first.setCode("changed");

        assertEquals("", second.getCode());
        assertEquals("", second.getCodeSystem());
        assertEquals("", MappingUtility.newNoInformation().getCode());
    }
}
