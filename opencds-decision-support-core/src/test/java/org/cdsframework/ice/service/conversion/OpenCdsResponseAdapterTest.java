package org.cdsframework.ice.service.conversion;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.nio.charset.StandardCharsets;
import java.util.List;

import org.junit.jupiter.api.Test;
import org.omg.dss.EvaluationResponse;
import org.omg.dss.FinalKMEvaluationResponse;
import org.omg.dss.KMEvaluationResultData;
import org.omg.dss.SemanticPayload;
import org.opencds.vmr.v1_0.schema.CDSOutput;

class OpenCdsResponseAdapterTest
{
    private static EvaluationResponse response(final byte[] payload)
    {
        final SemanticPayload semanticPayload = new SemanticPayload();
        semanticPayload.getBase64EncodedPayload().add(payload);
        final KMEvaluationResultData resultData = new KMEvaluationResultData();
        resultData.setData(semanticPayload);
        final FinalKMEvaluationResponse kmResponse = new FinalKMEvaluationResponse();
        kmResponse.getKmEvaluationResultData().add(resultData);
        final EvaluationResponse response = new EvaluationResponse();
        response.getFinalKMEvaluationResponse().add(kmResponse);
        return response;
    }

    @Test
    void honorsDeclaredPayloadEncoding()
    {
        final byte[] payload = """
                               <?xml version="1.0" encoding="ISO-8859-1"?>
                               <cdsOutput><vmrOutput><templateId root="café"/></vmrOutput></cdsOutput>""".getBytes(
                StandardCharsets.ISO_8859_1);

        final List<CDSOutput> outputs = OpenCdsResponseAdapter.extractCdsOutputs(response(payload));

        assertEquals("café", outputs.getFirst().getVmrOutput().getTemplateId().getFirst().getRoot());
    }
}
