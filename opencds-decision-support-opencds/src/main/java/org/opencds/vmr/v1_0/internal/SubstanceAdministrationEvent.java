package org.opencds.vmr.v1_0.internal;

import org.opencds.vmr.v1_0.internal.datatypes.BL;
import org.opencds.vmr.v1_0.internal.datatypes.CD;
import org.opencds.vmr.v1_0.internal.datatypes.INT;
import org.opencds.vmr.v1_0.internal.datatypes.IVLDate;

import lombok.EqualsAndHashCode;
import lombok.Getter;
import lombok.Setter;
import lombok.ToString;

@EqualsAndHashCode(callSuper = false)
@Getter
@Setter
@ToString
public class SubstanceAdministrationEvent extends SubstanceAdministrationBase
{
    private INT doseNumber;

    private IVLDate administrationTimeInterval;

    // Response metadata must not affect rule facts or appear in event logs.
    @EqualsAndHashCode.Exclude
    @ToString.Exclude
    private String administrationLowTimestamp;

    @EqualsAndHashCode.Exclude
    @ToString.Exclude
    private String administrationHighTimestamp;

    private IVLDate documentationTime;

    private CD informationAttestationType;

    private BL isValid;
}
