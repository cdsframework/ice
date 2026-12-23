package org.opencds.vmr.v1_0.mappings.mappers;

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.api.Test;
import org.opencds.common.exceptions.DataFormatException;
import org.opencds.common.exceptions.ImproperUsageException;
import org.opencds.common.exceptions.InvalidDataException;
import org.opencds.vmr.v1_0.internal.EvaluatedPerson;
import org.opencds.vmr.v1_0.internal.datatypes.CD;
import org.opencds.vmr.v1_0.mappings.in.FactLists;

class EvaluatedPersonMapperTest
{
    private static CD mapPatientWithoutGender(final String personId)
            throws ImproperUsageException, DataFormatException, InvalidDataException
    {
        final org.opencds.vmr.v1_0.schema.EvaluatedPerson external = new org.opencds.vmr.v1_0.schema.EvaluatedPerson();
        external.setDemographics(new org.opencds.vmr.v1_0.schema.EvaluatedPerson.Demographics());

        return EvaluatedPersonMapper.pullIn(external, new EvaluatedPerson(), null, null, personId, personId, new FactLists())
                .getDemographics()
                .getGender();
    }

    @Test
    void mapsEachMissingGenderToItsOwnNoInformationValue() throws ImproperUsageException, DataFormatException, InvalidDataException
    {
        final CD first = mapPatientWithoutGender("patient-1");
        final CD second = mapPatientWithoutGender("patient-2");

        first.setCode("changed");
        first.setCodeSystem("changed");

        assertEquals("", second.getCode());
        assertEquals("", second.getCodeSystem());
    }
}
