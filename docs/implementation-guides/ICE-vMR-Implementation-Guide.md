# ICE vMR Implementation Guide

**Immunization Calculation Engine (ICE)**  
Implementation Guide for Integrating with ICE through the vMR/SOAP interface

**ICE version 2.62.1**\
**December 23, 2026**

# ICE Documentation

For current ICE technical documentation, including implementation, configuration, and reference guides, see the
[ICE Technical Documentation](../README.md). For clinical rules, news, and other project information, see the
[ICE Confluence wiki](https://cdsframework.atlassian.net/wiki/spaces/ICE/overview).

In addition, HLN Consulting, LLC publishes some ICE information at: [https://www.hln.com/ice](https://www.hln.com/ice).

# Purpose of this Document

This guide documents the ICE SOAP/vMR API, which exchanges vMR messages over SOAP. For integrations using the ICE FHIR API (FHIR
R6), see the
[FHIR R6 Implementation Guide](ICE-FHIR-R6-Implementation-Guide.md).

The purpose of this document is to describe what steps must be taken for a client application to invoke the ICE Web Service. This
document describes the format of the data that must be passed to the service, and the format of the data that is passed back from
the service. This document also provides guidance on how to interpret the information populated in the message structure.

Note that the code systems and code values specified in this document are specific to the default configuration of ICE (i.e. the
“out of the box” rules that are shipped with ICE). An ICE deployment that has been configured with different rules might use
different code systems and values, but the structure of the ICE messages will stay the same.

# ICE Overview

The **Immunization Calculation Engine**  (**ICE**) is a state-of-the-art open-source software system that provides clinical decision
support for immunizations (CDSi), commonly referred to as "immunization forecasting".

Organizations may freely adopt ICE due to its open source license and complete lack of dependence on any commercial software. The
ICE software system has been publicly released as an open-source software system, under the GNU Lesser General Public License v3
(LGPL v3). Through its standards-based Web Service interface, ICE easily integrates with third party clinical information systems
such as electronic health record systems (EHR-S), patient portals, immunization information systems (IIS), school health systems,
and health information exchanges (HIEs) - regardless of their software architecture (.NET, Java, or other). Because of ICE’s
Java-based implementation, it can be deployed in diverse technical environments.

The ICE software system has been developed and configured by a collaborative partnership of public health and information technology
experts from the New York City Department of Health and Mental Hygiene, Citywide Immunization Registry (CIR); HLN Consulting, LLC;
the Alabama Department of Public Health (ADPH); and the OpenCDS collaboration led by researchers at the University of Utah,
Department of Biomedical Informatics.

The ICE Web Service has been implemented as a clinical module within **OpenCDS**, an open-source software framework that provides
developers with a set of tools for implementing clinical decision support services. More information about OpenCDS can be found
at: [http://www.opencds.org](http://www.opencds.org).

ICE comes pre-configured with the childhood, adolescent, and adult immunization schedules for routinely administered vaccine groups.
The pre-configured ICE rules are thoroughly documented on the publicly accessible ICE Wiki
at: https://cdsframework.atlassian.net/wiki/spaces/ICE/pages/14352468/Default+Immunization+Schedule. These rules are based on the
recommendations of the Advisory Committee on Immunization Practices (ACIP) as interpreted by a team of subject matter experts from
the CIR, ADPH, and HLN.

# Communicating with the ICE Service

Clinical information systems may utilize ICE by making SOAP Web Service calls to the ICE Web Service. The interface of the ICE Web
Service conforms to the Decision Support Service (DSS) standard which specifies the technical capabilities and interfaces of a
decision support service. The DSS standard has been specified by both HL7 International and the Object Management Group (OMG).

To communicate with the ICE Web Service, clinical information systems must send and receive XML-formatted data that conforms to the
Virtual Medical Record (vMR) standard. The vMR standard was developed by the HL7 Clinical Decision Support Workgroup and is a data
model and message specification format for representing clinical data relevant to a clinical decision support service. The workgroup
strived to develop as flexible of a format as possible by drawing upon the collective CDS expertise of its members, an examination
of the data requirements of 20 CDS systems across 4 nations, as well as applicable HL7 standards that already existed.

HLN chose the vMR specification for ICE’s inputs and outputs in order to support the project’s overarching goal of enabling
non-technical subject matter experts to create and maintain immunization evaluation and forecasting rules without the assistance of
a software developer. If new data elements are ever needed to support new types of rules, the vMR should be able to support this. In
addition, the vMR standard continues to be actively worked on and updated by the HL7 community, enabling new and better ways of
representing clinical information in a standardized format.

Below is a high level summary of the inputs and outputs to the ICE Web Service. The inputs and outputs are specified in much greater
detail throughout the remainder of this document.

**Inputs**

- Date of birth

- Gender

- Immunization history

- Disease indicators

- Identification of which ICE rule set to utilize (ICE comes pre-configured with one rule set)

- Date of evaluation

**Outputs**

- Evaluation of each dose in the immunization history

- Reason for evaluation

- Recommendation for each vaccine group

- Reason for recommendation

- If configured, number of doses remaining in the series

## Invoking ICE as a Decision Support Service

Client applications invoke the ICE service by way of SOAP method calls conforming to the Decision Support Service (DSS) standards.

Although OpenCDS itself implements several DSS operations, ICE currently only makes use of two operations within the Evaluate
Interface: evaluate and evaluateAtSpecifiedTime. Callers should use evaluate if they would like ICE to evaluate the immunizations
and make recommendations based on the current date, and use evaluateAtSpecifiedTime if they would like ICE to evaluate and recommend
with respect to a specified date. The ICE TestManager tool always utilizes the latter operation. In the case that forecasting should
occur with respect to today’s date, the TestManager simply specifies today’s date.

When constructing the SOAP invocation request using the evaluateAtSpecifiedTime operation, the following are the WSDL and SOAP
action parameters:

- Service is “DecisionSupportService”

- Port is “evaluate”

- Operation is “evaluateAtSpecifiedTime”

- URL is [location of the ICE3 service]. The exact URL will vary depending on your application server software and where you install
  ICE. As an example, if ICE is unpacked as opencds-decision-support-service in Tomcat’s webapp directory, the URL is simply “
  `http://<hostname>/opencds-decision-support-service/evaluate`”

- SOAP action is “http://www.omg.org/spec/CDSS/201105/dssWsdl:operation:evaluateAtSpecifiedTime”

In the DSS request, it is necessary to tell ICE which immunization schedule should be used. Since only one immunization schedule has
been configured at this point, specify the following attributes for the `<kmEvaluationRequest><kmId>` node:

- scopingEntityId=“org.nyc.cir”

- businessId=“ICE”

- version=“1.0.0”

In the DSS request, it is necessary to tell ICE which version of the VMR message format to use. Specify the below attribute values
for the `<kmEvaluationRequest><dataRequirementItemData><data><informationModelSSId>` node:

- scopingEntityId=“org.opencds.vmr”

- businessId=“VMR”

- version=“1.0”

In the DSS request, base64 encode the contents of the VMR message within
`<kmEvaluationRequest><dataRequirementItemData><data><base64EncodedPayload>`.

Following the above guidelines, a complete SOAP request will look like the following:

```xml
<?xml version='1.0' encoding='UTF-8'?>
<S:Envelope xmlns:S="http://www.w3.org/2003/05/soap-envelope">
    <S:Body>
        <ns2:evaluateAtSpecifiedTime xmlns:ns2="http://www.omg.org/spec/CDSS/201105/dss">
            <interactionId scopingEntityId="gov.nyc.health" interactionId="123456" submissionTime="2012-01-14T00:00:00.000-05:00"/>
            <specifiedTime>2012-01-14T00:00:00.000-05:00</specifiedTime>
            <evaluationRequest clientLanguage="" clientTimeZoneOffset="">
                <kmEvaluationRequest>
                    <kmId scopingEntityId="org.nyc.cir" businessId="ICE" version="1.0.0"/>
                </kmEvaluationRequest>
                <dataRequirementItemData>
                    <driId itemId="cdsPayload">
                        <containingEntityId scopingEntityId="gov.nyc.health" businessId="ICEData" version="1.0.0.0"/>
                    </driId>
                    <data>
                        <informationModelSSId scopingEntityId="org.opencds.vmr" businessId="VMR" version="1.0"/>
                        <base64EncodedPayload>BASE64_ENCODED_VMR_MESSAGE</base64EncodedPayload>
                    </data>
                </dataRequirementItemData>
            </evaluationRequest>
        </ns2:evaluateAtSpecifiedTime>
    </S:Body>
</S:Envelope>
```

## Virtual Medical Record Format (VMR)

All messages to and from the ICE service conform to version 1.0 of the vMR. The
[vMR schemas](../../opencds-decision-support-opencds/src/main/resources/vmr/) and
[DSS WSDL](../../opencds-decision-support-opencds/src/main/resources/wsdl/) are in this repository. The
[ICE Downloads page](https://downloads.cdsframework.org/) also provides legacy vMR specifications and interface files.
See the [implementation overview](_Implementation-overview.md) for integration guidance.

This guide describes the vMR elements and vocabulary relevant to ICE. An XML editor can help explore the schemas and message
structure.

## ICE Input Message

The vMR input message must specify basic demographic information about the patient and his or her immunization history. The
demographic information consists of the patient’s birthdate and gender. The immunization history consists of the complete set of
shots administered to the patient during his/her lifetime, and a record (if any) of disease immunity for that patient.

The ICE-specific immunization input message conforms to the cdsInput.xsd and the XML template below.

- XML messages must follow the ordering and structure of this template. The order of elements should not deviate from the template.

- Wherever there is a `<root/>` element, **the ID supplied** **must be unique** and **cannot be repeated** for any other `<root/>`
  element in the message.

- Some elements may not be present in all messages or may repeat, as described in the comments of the template as well as in the
  XSD.

- Wherever a code system value, templateId value, or other value is specified in this template, that same value must be used at that
  location for *all* messages sent to the service.

- Values in set brackets (*i.e.* – “{..}”) must be supplied by the calling application.

- Refer to the [Input Node Elements and Attributes Section](#input-node-elements-and-attributes)

### Input Message Format

```xml
<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<!-- Message Begins -->
<!-- CDSInput Section Begins (mandatory) -->
<ns4:cdsInput xmlns:ns2="org.opencds" xmlns:ns3="org.opencds.vmr.v1_0.schema.vmr" xmlns:ns4="org.opencds.vmr.v1_0.schema.cdsinput"
              xmlns:ns5="org.opencds.vmr.v1_0.schema.cdsoutput">
    <templateId root="2.16.840.1.113883.3.795.11.1.1"/>
    <!-- CDSContext Section Begins (mandatory) -->
    <cdsContext>
        <!-- Specify user Preferred Language -->
        <cdsSystemUserPreferredLanguage code="en" codeSystem="2.16.840.1.113883.6.99" displayName="English"/>
    </cdsContext>
    <!-- CDSContext Section Ends -->
    <!-- vMR Input Section Begins (mandatory) -->
    <vmrInput>
        <templateId root="2.16.840.1.113883.3.795.11.1.1"/>
        <!-- Patient Input Section Begins (mandatory) -->
        <patient>
            <templateId root="2.16.840.1.113883.3.795.11.2.1.1"/>
            <id root="{UNIQUE_ROOT_ID}"
                extension="{UNIQUE_ROOT_EXTENSION}"/> <!-- root & extension attributes appended together must be unique across all root & root/extension values for the entire message. The unique identifier cannot be repeated anywhere in the message. Suggestion: use the Globally Unique Identifer (GUID) algorithm to generate the root attribute value only and do not bother specifying the extension. Example GUID value: 0368a1b4-0f93-402e-841d-e0b02943300d -->
            <!-- Patient Birthdate and Gender Section Begins (mandatory) -->
            <demographics>
                <birthTime value="{YYYYMMDD}"/> <!-- e.g. February 29, 2012 would be specified by 20120229 -->
                <gender code="{GENDER_CODE}" codeSystem="2.16.840.1.113883.5.1" displayName="{Optional_Value}"/>
            </demographics>
            <!-- Patient Birthdate and Gender Section Ends -->
            <clinicalStatements>
                <!-- Patient Disease Immunity Section Begins (optional) -->
                <observationResults>
                    <observationResult>
                        <templateId root="2.16.840.1.113883.3.795.11.6.3.1"/>
                        <id root="{UNIQUE_IDENTIFIER2}"/> <!-- Suggestion: Use Globally Unique Identifier algorithm (GUID) -->
                        <observationFocus code="{DISEASE_IMMUNITY_FOCUS_CODE}" codeSystem="2.16.840.1.113883.6.103" displayName=".."
                                          originalText=".."/> <!--codeSystem may be OID for ICD-9-CM, SNOMED-CT, or ICD-10. See Disease code tables -->
                        <!-- ObservationEventTime low and high attributes are dates in YYYYMMDD format, and they must be the same value -->
                        <observationEventTime low="{YYYYMMDD}" high="{YYYYMMDD}"/>
                        <observationValue>
                            <concept code="{DISEASE_DOCUMENTATION_CODE}" codeSystem="2.16.840.1.113883.3.795.12.100.8"
                                     displayName=".." originalText=".."/>
                        </observationValue>
                        <interpretation code="{DISEASE_IMMUNITY_INTERPRETATION_CODE}" codeSystem="2.16.840.1.113883.3.795.12.100.9"
                                        displayName=".." originalText=".."/>
                    </observationResult>
                    <observationResult>
                        [Record another disease immunity information here if necessary …]
                    </observationResult>
                    <observationResult>
                        [Record another disease immunity information here if necessary …]
                    </observationResult>
                </observationResults>
                <!-- Patient Disease Immunity Section Ends -->
                <!-- List of Vaccines Administered Begins (optional) -->
                <substanceAdministrationEvents>
                    <!-- Shot number #1 Begin -->
                    <substanceAdministrationEvent>
                        <templateId root="2.16.840.1.113883.3.795.11.9.1.1"/>
                        <id root="{UNIQUE_IDENTIFIER3}"/>
                        <substanceAdministrationGeneralPurpose code="384810002" codeSystem="2.16.840.1.113883.6.5"/>
                        <substance>
                            <id root="{UNIQUE_IDENTIFIER4}"/>
                            <substanceCode code="{CVX_CODE}" codeSystem="2.16.840.1.113883.12.292" displayName=".."
                                           originalText=".."/>
                        </substance>
                        <administrationTimeInterval low="{YYYYMMDD}" high="{YYYYMMDD}"/>
                    </substanceAdministrationEvent>
                    <!-- Shot number #1 End -->
                    <!-- Shot number #2 Begin -->
                    <substanceAdministrationEvent>
                        <templateId root="2.16.840.1.113883.3.795.11.9.1.1"/>
                        <id root="{UNIQUE_IDENTIFIER5}"/>
                        <substanceAdministrationGeneralPurpose code="384810002" codeSystem="2.16.840.1.113883.6.5"/>
                        <substance>
                            <id root="{UNIQUE_IDENTIFIER6}"/>
                            <substanceCode code="{CVX_CODE}" codeSystem="2.16.840.1.113883.12.292" displayName=".."
                                           originalText=".."/>
                        </substance>
                        <administrationTimeInterval low="{YYYYMMDD}" high="{YYYYMMDD}"/>
                    </substanceAdministrationEvent>
                    <!-- Shot number #2 End -->
                    <!-- Shot number #3 Begin -->
                    <substanceAdministrationEvent>
                        <templateId root="2.16.840.1.113883.3.795.11.9.1.1"/>
                        <id root="{UNIQUE_IDENTIFIER7}"/>
                        <substanceAdministrationGeneralPurpose code="384810002" codeSystem="2.16.840.1.113883.6.5"/>
                        <substance>
                            <id root="{UNIQUE_IDENTIFIER8}"/>
                            <substanceCode code="{CVX_CODE}" codeSystem="2.16.840.1.113883.12.292" displayName=".."
                                           originalText=".."/>
                        </substance>
                        <administrationTimeInterval low="{YYYYMMDD}" high="{YYYYMMDD}"/>
                    </substanceAdministrationEvent>
                    <!-- Shot number #3 End -->
                    <!-- Shot number 4 Begin -->
                    <substanceAdministrationEvent>
                        <templateId root="2.16.840.1.113883.3.795.11.9.1.1"/>
                        <id root="{UNIQUE_IDENTIFIER9}"/>
                        <substanceAdministrationGeneralPurpose code="384810002" codeSystem="2.16.840.1.113883.6.5"/>
                        <substance>
                            <id root="{UNIQUE_IDENTIFIER10}"/>
                            <substanceCode code="{CVX_CODE}" codeSystem="2.16.840.1.113883.12.292" displayName=".."
                                           originalText=".."/>
                        </substance>
                        <administrationTimeInterval low="{YYYYMMDD}" high="{YYYYMMDD}"/>
                    </substanceAdministrationEvent>
                    <!-- Shot number 4 End -->
                </substanceAdministrationEvents>
                <!-- List of Vaccines Administered Ends -->
            </clinicalStatements>
        </patient>
        <!-- Patient Input Section Ends -->
    </vmrInput>
    <!-- VMR Input Section Ends -->
</ns4:cdsInput>
        <!-- CDSInput Section Ends -->
        <!-- Message Ends -->
```

### Sample Input Message

Below is a sample XML message with the values populated.

```xml
<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<ns4:cdsInput xmlns:ns2="org.opencds" xmlns:ns3="org.opencds.vmr.v1_0.schema.vmr" xmlns:ns4="org.opencds.vmr.v1_0.schema.cdsinput"
              xmlns:ns5="org.opencds.vmr.v1_0.schema.cdsoutput">
    <templateId root="2.16.840.1.113883.3.795.11.1.1"/>
    <cdsContext>
        <cdsSystemUserPreferredLanguage code="en" codeSystem="2.16.840.1.113883.6.99" displayName="English"/>
    </cdsContext>
    <vmrInput>
        <templateId root="2.16.840.1.113883.3.795.11.1.1"/>
        <patient>
            <templateId root="2.16.840.1.113883.3.795.11.2.1.1"/>
            <id root="2.16.840.1.113883.3.795.12.100.11" extension="92"/>
            <demographics>
                <birthTime value="19900101"/>
                <gender code="M" codeSystem="2.16.840.1.113883.5.1" displayName="Male" originalText="M"/>
            </demographics>
            <clinicalStatements>
                <observationResults>
                    <observationResult>
                        <templateId root="2.16.840.1.113883.3.795.11.6.3.1"/>
                        <id root="617478b8-b6eb-4988-853a-b5f5c2441eb8"/>
                        <observationFocus code="070.30" codeSystem="2.16.840.1.113883.6.103" displayName="Hepatitis B"
                                          originalText="070.30"/>
                        <observationEventTime low="19960315" high="19960315"/>
                        <observationValue>
                            <concept code="DISEASE_DOCUMENTED" codeSystem="2.16.840.1.113883.3.795.12.100.8"
                                     displayName="Disease Documented" originalText="DISEASE_DOCUMENTED"/>
                        </observationValue>
                        <interpretation code="IS_IMMUNE" codeSystem="2.16.840.1.113883.3.795.12.100.9" displayName="Is Immune"
                                        originalText="IS_IMMUNE"/>
                    </observationResult>
                </observationResults>
                <substanceAdministrationEvents>
                    <substanceAdministrationEvent>
                        <templateId root="2.16.840.1.113883.3.795.11.9.1.1"/>
                        <id root="2.16.840.1.113883.3.795.12.100.10" extension="230"/>
                        <substanceAdministrationGeneralPurpose code="384810002" codeSystem="2.16.840.1.113883.6.5"/>
                        <substance>
                            <id root="6095733e-a576-44a2-b314-26a23e1ff6b6"/>
                            <substanceCode code="45" codeSystem="2.16.840.1.113883.12.292" displayName="HepB NOS"
                                           originalText="45"/>
                        </substance>
                        <administrationTimeInterval low="19900315" high="19900315"/>
                    </substanceAdministrationEvent>
                    <substanceAdministrationEvent>
                        <templateId root="2.16.840.1.113883.3.795.11.9.1.1"/>
                        <id root="2.16.840.1.113883.3.795.12.100.10" extension="229"/>
                        <substanceAdministrationGeneralPurpose code="384810002" codeSystem="2.16.840.1.113883.6.5"/>
                        <substance>
                            <id root="c4361cf7-4387-4072-a55e-5bac066813ad"/>
                            <substanceCode code="45" codeSystem="2.16.840.1.113883.12.292" displayName="HepB NOS"
                                           originalText="45"/>
                        </substance>
                        <administrationTimeInterval low="19900401" high="19900401"/>
                    </substanceAdministrationEvent>
                    <substanceAdministrationEvent>
                        <templateId root="2.16.840.1.113883.3.795.11.9.1.1"/>
                        <id root="2.16.840.1.113883.3.795.12.100.10" extension="228"/>
                        <substanceAdministrationGeneralPurpose code="384810002" codeSystem="2.16.840.1.113883.6.5"/>
                        <substance>
                            <id root="84e18c21-1a07-4347-b7fd-96f052a39ef6"/>
                            <substanceCode code="08" codeSystem="2.16.840.1.113883.12.292" displayName="HepB peds &lt; 20yrs"
                                           originalText="08"/>
                        </substance>
                        <administrationTimeInterval low="19960315" high="19960315"/>
                    </substanceAdministrationEvent>
                    <substanceAdministrationEvent>
                        <templateId root="2.16.840.1.113883.3.795.11.9.1.1"/>
                        <id root="2.16.840.1.113883.3.795.12.100.10" extension="227"/>
                        <substanceAdministrationGeneralPurpose code="384810002" codeSystem="2.16.840.1.113883.6.5"/>
                        <substance>
                            <id root="fca8d517-9541-4f80-adbd-1528b3963360"/>
                            <substanceCode code="08" codeSystem="2.16.840.1.113883.12.292" displayName="HepB peds &lt; 20yrs"
                                           originalText="08"/>
                        </substance>
                        <administrationTimeInterval low="20100201" high="20100201"/>
                    </substanceAdministrationEvent>
                </substanceAdministrationEvents>
            </clinicalStatements>
        </patient>
    </vmrInput>
</ns4:cdsInput>
```

### Input Node Elements and Attributes

The table below lists the XML nodes and attributes that may be utilized in the input message. Usage notes are provided. Some
attribute values are coded. The accepted values are maintained in
the [ICE Code Values index](../reference/_ice-code-values.md),
including [Administrative Gender](../reference/gender.md), [Purpose](../reference/purpose.md),
and [Disease and Disease Immunity Codes](../reference/disease-immunity.md). Vaccine CVX
values are listed in [Supported Vaccines](../reference/supported-vaccines.md).

#### `<cdsInput>`

This section is always provided

| Attribute               | Datatype | Required? | Usage                                   |
|-------------------------|----------|-----------|-----------------------------------------|
| &lt;templateId root&gt; | UUID     | Y         | Set to "2.16.840.1.113883.3.795.11.1.1" |

#### `<cdsInput><cdsContext>`

This section is always provided

| Attribute                                     | Datatype | Required? | Usage                           |
|-----------------------------------------------|----------|-----------|---------------------------------|
| &lt;cdsSystemUserPreferredLanguage code&gt;   | String   | Y         | Set to “en”                     |
| &lt;cdsSystemUserPreferredLanguage codeSystem | UUID     | Y         | Set to “2.16.840.1.113883.6.99” |

#### `<cdsInput><vmrInput>`

This section is always provided

| Attribute               | Datatype | Required? | Usage                                   |
|-------------------------|----------|-----------|-----------------------------------------|
| &lt;templateId root&gt; | UUID     | Y         | Set to “2.16.840.1.113883.3.795.11.1.1” |

#### `<cdsInput><vmrInput><patient>`

This section is always provided

| Attribute               | Datatype | Required? | Usage                                                                                                                                                               |
|-------------------------|----------|-----------|---------------------------------------------------------------------------------------------------------------------------------------------------------------------|
| &lt;templateId root&gt; | UUID     | Y         | Set to “2.16.840.1.113883.3.795.11.2.1.1”                                                                                                                           |
| &lt;id root&gt;         | UUID     | Y         | UUID used to form a unique value across all id elements for the message. Can be combined with id.extension attribute (below) to form uniqueness if desired.         |
| &lt;id extension&gt;    | String   | N         | Character string that when appended to the id.root attribute forms a unique value for the message. If id.root is unique on its own, this attribute is not required. |

#### `<cdsInput><vmrInput><patient><demographics>`

This section is always provided with the birthdate and gender of the patient

| Attribute                   | Datatype | Required? | Usage                                                                            |
|-----------------------------|----------|-----------|----------------------------------------------------------------------------------|
| &lt;birthTime value&gt;     | TS       | Y         | Birthdate of the patient. Set to a timestamp value with the format YYYYMMDD.     |
| &lt;gender code&gt;         | String   | Y         | Gender of the patient. Set as “M” for Male or “F” for Female.                    |
| &lt;gender codeSystem&gt;   | UUID     | Y         | Codesystem used by ICE to interpret gender.code. Set to "2.16.840.1.113883.5.1". |
| &lt;gender displayName&gt;  | String   | N         | Display name for Gender. Not used by ICE                                         |
| &lt;gender originalText&gt; | String   | N         | Original Text name for Gender. Not used by ICE                                   |

#### `<cdsInput><vmrInput><patient><clinicalStatements>`

This section is always provided.

#### `<cdsInput><vmrInput><patient><clinicalStatements><observationResults>`

This section is optionally provided to specify all instances of disease immunity for the patient. Each instance of disease immunity
is specified by an &lt;observationResult&gt; section

#### `<cdsInput><vmrInput><patient><clinicalStatements><observationResults><observationResult>`

Repeated for each instance of disease immunity, if any.

| Attribute                           | Datatype | Required? | Usage                                                                                                                                                                                       |
|-------------------------------------|----------|-----------|---------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------|
| &lt;templateId root&gt;             | UUID     | Y         | Set to “2.16.840.1.113883.3.795.11.6.3.1”                                                                                                                                                   |
| &lt;id root&gt;                     | UUID     | Y         | UUID used to form a unique value across all id elements for the message. Can be combined with id.extension attribute (below) to form uniqueness if desired.                                 |
| &lt;id extension&gt;                | String   | N         | Character string that when appended to the id.root attribute forms a unique value for the message. If id.root is unique on its own, this attribute is not required.                         |
| &lt;observationFocus code&gt;       | String   | Y         | Code value specifying the focus of the observation. Refer to the code table for the below codeSystem for valid values. See Disease code tables for supported values.                        |
| &lt;observationFocus codeSystem&gt; | UUID     | Y         | Code System used by ICE to interpret the above observationFocus code. Code System may be OID for ICD-9-CM, SNOMED-CT, or ICD-10.                                                            |
| &lt;observationEventTime low&gt;    | TS       | Y         | Time that the disease immunity was recorded. Set to a timestamp value with the format YYYYMMDD                                                                                              |
| &lt;observationEventTime high&gt;   | TS       | Y         | Time that the disease immunity was recorded. Set to the same timestamp value as observationEventTime.low (format YYYYMMDD)                                                                  |
| &lt;interpretation code&gt;         | String   | Y         | Interpretation element is repeatable. Code value specifying how ICE should interpret the nested &lt;observationValue&gt;. Refer to the code table for the below codeSystem for valid values |
| &lt;interpretation codeSystem&gt;   | UUID     | Y         | Interpretation element is repeatable. Code System used by ICE to interpret the above interpretation code. Set to “2.16.840.1.113883.3.795.12.100.9”                                         |
| &lt;interpretation displayName&gt;  | String   | N         | Interpretation element is repeatable. Display name corresponding with the above interpretation code. Not used by ICE.                                                                       |
| &lt;interpretation originalText&gt; | String   | N         | Interpretation element is repeatable. Original text name corresponding with the above interpretation code. Not used by ICE.                                                                 |

#### `<cdsInput><vmrInput><patient><clinicalStatements><observationResults><observationResult><observationValue>`

Required section if ancestor &lt;observationResult&gt; section is present.

| Attribute                    | Datatype | Required? | Usage                                                                                                                                                                                                                                                                                                         |
|------------------------------|----------|-----------|---------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------|
| &lt;concept code&gt;         | String   | Y         | Code value specifying the value for the above &lt;observationFocus/&gt;. Since &lt;observationResults/&gt; are only specified in the input message for disease immunity, this code will always have something to do with disease immunity. Refer to the code table for the below codeSystem for valid values. |
| &lt;concept codeSystem&gt;   | UUID     | Y         | Code System used by ICE to interpret the above concept code. Set to “2.16.840.1.113883.3.795.12.100.8”                                                                                                                                                                                                        |
| &lt;concept displayName&gt;  | String   | N         | Display name corresponding with the above observation value code. Not used by ICE.                                                                                                                                                                                                                            |
| &lt;concept originalText&gt; | String   | N         | Original text corresponding to the above observation value code. Not used by ICE.                                                                                                                                                                                                                             |

#### `<cdsInput><vmrInput><patient><clinicalStatements><substanceAdministrationEvents>`

This section is optional. Specified when there are shots that have been administered. They are reported to ICE as a part of the
patient’s immunization history. Each instance of an administered shot is specified by a &lt;substanceAdministrationEvent&gt; section

#### `<cdsInput><vmrInput><patient><clinicalStatements><substanceAdministrationEvents><substanceAdministrationEvent>`

Repeated for each instance of an administered shot.

For a date-only administration, set both bounds of `administrationTimeInterval` to the same `YYYYMMDD` value.
ICE evaluates calendar dates. Starting with ICE 2.62.1, evaluation output preserves explicit times and offsets
when the dates still match. If restoring a time alongside a date-only bound would reverse the interval, ICE
returns both bounds as dates.

| Attribute                                                | Datatype | Required? | Usage                                                                                                                                                                                                                 |
|----------------------------------------------------------|----------|-----------|-----------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------|
| &lt;templateId root&gt;                                  | UUID     | Y         | Set to “2.16.840.1.113883.3.795.11.9.1.1”                                                                                                                                                                             |
| &lt;id root&gt;                                          | UUID     | Y         | UUID used to form a unique value across all id elements for the message. Can be combined with id.extension attribute (below) to form uniqueness if desired.                                                           |
| &lt;id extension&gt;                                     | String   | N         | Character string that when appended to the id.root attribute forms a unique value for the message. If id.root is unique on its own, this attribute is not required.                                                   |
| &lt;substanceAdministrationGeneralPurpose code&gt;       | String   | Y         | Set to “384810002”                                                                                                                                                                                                    |
| &lt;substanceAdministrationGeneralPurpose codeSystem&gt; | UUID     | Y         | Set to “2.16.840.1.113883.6.5”                                                                                                                                                                                        |
| &lt;administrationTimeInterval low&gt;                   | TS       | Y         | Start of the administration interval. Supply a date or timestamp.                                                                                                                                                     |
| &lt;administrationTimeInterval high&gt;                  | TS       | Y         | End of the administration interval. Supply a date or timestamp.                                                                                                                                                       |
| &lt;isValid value&gt;                                    | Boolean  | N         | When dose override is enabled, allows the client to override ICE's evaluation of a shot. See [Dose override feature](../configuration/runtime-configuration.md#dose-override-feature) for configuration and behavior. |

#### `<cdsInput><vmrInput><patient><clinicalStatements><substanceAdministrationEvents><substanceAdministrationEvent><substance>`

Required if ancestor &lt;substanceAdministrationEvent/&gt; section is present

| Attribute                          | Datatype | Required? | Usage                                                                                                                                                               |
|------------------------------------|----------|-----------|---------------------------------------------------------------------------------------------------------------------------------------------------------------------|
| &lt;id root&gt;                    | UUID     | Y         | UUID used to form a unique value across all id elements for the message. Can be combined with id.extension attribute (below) to form uniqueness if desired.         |
| &lt;id extension&gt;               | String   | N         | Character string that when appended to the id.root attribute forms a unique value for the message. If id.root is unique on its own, this attribute is not required. |
| &lt;substanceCode code&gt;         | String   | Y         | CVX code of the vaccine administered                                                                                                                                |
| &lt;substanceCode codeSystem&gt;   | UUID     | Y         | Set to “2.16.840.1.113883.12.292”, the OID for CVX codes                                                                                                            |
| &lt;substanceCode displayName&gt;  | String   | N         | Display name corresponding with the above CVX code. Not used by ICE.                                                                                                |
| &lt;substanceCode originalText&gt; | String   | N         | Original text corresponding with the above CVX code. Not used by ICE.                                                                                               |

## ICE Output Message

When producing the output of evaluations and recommendations to the client, ICE will first mirror what was provided in the VMR input
message and then supplements the provided information with additional elements and attributes. In some cases, where additional
nested output is conveyed, ICE will do so by adding `<relatedClinicalStatement/>` nodes.

The ICE-specific immunization output message conforms to the cdsOutput.xsd and the XML template below.

- XML messages must follow the ordering and structure of this template. The order of elements do not deviate from the template.

- Some elements may not be present in all messages or may repeat, as described in the comments of the template as well as in the
  XSD.

- Refer to the [Output Node Elements and Attributes Section](#output-node-elements-and-attributes) for additional usage information.

### Output Message Format

```xml
<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<!-- Message Begins -->
<!-- CDSOutput Section Begins (always present) -->
<ns5:cdsOutput xmlns:ns2="org.opencds" xmlns:ns3="org.opencds.vmr.v1_0.schema.vmr" xmlns:ns4="org.opencds.vmr.v1_0.schema.cdsinput"
               xmlns:ns5="org.opencds.vmr.v1_0.schema.cdsoutput">
    <!-- VMR Output Section Begins (always present) -->
    <vmrOutput>
        <templateId root="2.16.840.1.113883.3.795.11.1.1"/>
        <!-- Patient Output Section Begins (always present) -->
        <patient>
            <templateId root="2.16.840.1.113883.3.795.11.2.1.1"/>
            <id root="{UNIQUE_IDENTIFIER1}"/>
            <!-- Patient Birthdate and Gender Section Begins (always present; no differences from input message) -->
            <demographics>
                <birthTime value="{YYYYMMDD}"/>
                <gender code="{GENDER_CODE}" codeSystem="2.16.840.1.113883.5.1" displayName="…" originalText="…"/>
            </demographics>
            <!-- Patient Birthdate and Gender Section Ends -->
            <clinicalStatements>
                <!-- Patient Disease Immunity Section Begins (only present if provided on input; no differences from input message) -->
                <observationResults>
                    <observationResult>
                        <templateId root="2.16.840.1.113883.3.795.11.6.3.1"/>
                        <id root="{UNIQUE_IDENTIFIER2}"/>
                        <observationFocus code="{DISEASE_IMMUNITY_FOCUS_CODE" codeSystem="2.16.840.1.113883.6.103" displayName="…"
                                          originalText="…"/>
                        <observationEventTime low="{YYYYMMDD}" high="{YYYYMMDD}"/>
                        <observationValue>
                            <concept code="{DISEASE_DOCUMENTATION_CODE}" codeSystem="2.16.840.1.113883.3.795.12.100.8"
                                     displayName="…" originalText="…"/>
                        </observationValue>
                        <interpretation code="{DISEASE_IMMUNITY_INTERPRETATION_CODE}" codeSystem="2.16.840.1.113883.3.795.12.100.9"
                                        displayName="…" originalText="…"/>
                    </observationResult>
                    <observationResult>
                        [Output of another disease immunity record here if necessary …]
                    </observationResult>
                    <observationResult>
                        [Output of another disease immunity record here if necessary …]
                    </observationResult>
                </observationResults>
                <!-- Patient Disease Immunity Section Ends -->
                <!-- List of Vaccines Administered Section Begins. Note that each <SubstanceAdministrationEvent/> provided in the input message is also listed in this output -->
                <substanceAdministrationEvents>
                    <!-- SubstanceAdministrationEvent for administered vaccine #1; evaluation information is added by ICE -->
                    <substanceAdministrationEvent>
                        <templateId root="2.16.840.1.113883.3.795.11.9.1.1"/>
                        <id root="{UNIQUE_IDENTIFIER3}"/>
                        <substanceAdministrationGeneralPurpose code="384810002" codeSystem="2.16.840.1.113883.6.5"/>
                        <substance>
                            <id root="{UNIQUE_IDENTIFIER4}"/>
                            <!-- Vaccine code supplied by client application; note that this could be a composite vaccine -->
                            <substanceCode code="{CVX_CODE}" codeSystem="2.16.840.1.113883.12.292" displayName="…"
                                           originalText="…"/>
                        </substance>
                        <administrationTimeInterval low="{YYYYMMDD}" high="{YYYYMMDD}"/>
                        <!-- Evaluation Information Section Begins; this <relatedClinicalStatement/> is repeated for each component vaccine implemented in ICE -->
                        <relatedClinicalStatement>
                            <targetRelationshipToSource code="PERT" codeSystem="2.16.840.1.113883.5.1002"/>
                            <substanceAdministrationEvent>
                                <templateId root="2.16.840.1.113883.3.795.11.9.1.1"/>
                                <id root="{UNIQUE_IDENTIFIER5}"/>
                                <substanceAdministrationGeneralPurpose code="384810002" codeSystem="2.16.840.1.113883.6.5"/>
                                <substance>
                                    <id root="{UNIQUE_IDENTIFIER6}"/>
                                    <!-- Component Vaccine in focus within this <relatedClinicalStatement/>; note that if the vaccine supplied by the client application is not a composite vaccine, this vaccine code will be the same as the above -->
                                    <substanceCode code="{CVX_CODE}" codeSystem="2.16.840.1.113883.12.292" displayName="…"
                                                   originalText="…"/>
                                </substance>
                                <administrationTimeInterval low="{YYYYMMDD}" high="{YYYYMMDD}"/>
                                <!-- Validity of Component Vaccine; true if VALID, or false if ACCEPTED or INVALID. This summary value is supplied for convenience only; it is strongly recommended that the client application use the below nested <relatedClinicalStatement/> for validity information -->
                                <isValid value="{TRUE_OR_FALSE}"/>
                                <relatedClinicalStatement>
                                    <targetRelationshipToSource code="PERT" codeSystem="2.16.840.1.113883.5.1002"/>
                                    <!-- Component Vaccine Validity Information -->
                                    <observationResult>
                                        <templateId root="2.16.840.1.113883.3.795.11.6.3.1"/>
                                        <id root="{UNIQUE_IDENTIFIER7}"/>
                                        <!-- ObservationFocus to specify which component was evaluated -->
                                        <observationFocus code="{IMMUNIZATION_VALIDITY_FOCUS}"
                                                          codeSystem="2.16.840.1.113883.3.795.12.100.1"
                                                          displayName="…" originalText="…"/>
                                        <!-- ObservationValue to specify validity of component vaccine (*i.e.* VALID, ACCEPTED, or INVALID) -->
                                        <observationValue>
                                            <concept code="{VALIDITY_VALUE}" codeSystem="2.16.840.1.113883.3.795.12.100.2"
                                                     displayName="…"
                                                     originalText="…"/>
                                        </observationValue>
                                        <!-- Optional (repeatable) interpretation element specify why a vaccine is VALID, INVALID or ACCEPTED -->
                                        <interpretation code="{REASON_CODE}" codeSystem="2.16.840.1.113883.3.795.12.100.3"
                                                        displayName="…"
                                                        originalText="…"/>
                                        <interpretation code="{REASON_CODE2}" codeSystem="2.16.840.1.113883.3.795.12.100.3"
                                                        displayName="…"
                                                        originalText="…"/>
                                    </observationResult>
                                </relatedClinicalStatement>
                            </substanceAdministrationEvent>
                        </relatedClinicalStatement>
                        <!-- Evaluation Information Section Ends for this component vaccine -->
                        <!-- Evaluation Information Section Begins for next component vaccine (if any) -->
                        <relatedClinicalStatement>
                            ...
                        </relatedClinicalStatement>
                        <!-- Evaluation Information Section Ends for this component vaccine -->
                    </substanceAdministrationEvent>
                    <!-- SubstanceAdministrationEvent Section Ends for this administered vaccine -->
                    <!-- SubstanceAdministrationEvent Section Begins for next administered vaccine #2, #3, etc. (if any) -->
                    <substanceAdministrationEvent>
                        ...
                    </substanceAdministrationEvent>
                    <!-- SubstanceAdministrationEvent Section Ends for this administered vaccine -->
                </substanceAdministrationEvents>
                <!-- List of Vaccines Administered Section Ends -->
                <!-- ICE Recommendations Section Begins (always present). Note that each <SubstanceAdministrationProposal/> corresponds to a recommendation for 1 vaccine group -->
                <substanceAdministrationProposals>
                    <!-- SubstanceAdministrationProposal for vaccine group #1 -->
                    <substanceAdministrationProposal>
                        <templateId root="2.16.840.1.113883.3.795.11.9.3.1"/>
                        <id root="{UNIQUE_IDENTIFIER8}"/>
                        <substanceAdministrationGeneralPurpose code="384810002" codeSystem="2.16.840.1.113883.6.5"/>
                        <substance>
                            <id root="{UNIQUE_IDENTIFIER9}"/>
                            <!-- substanceCode specifies the vaccine or vaccine group for this recommendation. If a specific vaccine is
                            recommended, ICE will populate this with a CVX code. More commonly, this attribute will be populated with the vaccine
                            group code using code system 2.16.840.1.113883.3.795.12.100.1 as in the example below In this example, substanceCode
                            specifies the vaccine group for this recommendation -->
                            <substanceCode code="{VACCINE_GROUP_OR_VACCINE_SPECIFIC_CODE}"
                                           codeSystem="<2.16.840.1.113883.12.292 if vaccine> or < 2.16.840.1.113883.3.795.12.100.1 if vaccine group>"
                                           displayName="…" originalText="…"/>
                        </substance>
                        <!-- <relatedClinicalStatement/> contains the recommendation forecast and associated reasons for the vaccine group specified by the below <observationFocus/> element -->
                        <relatedClinicalStatement>
                            <targetRelationshipToSource code="RSON" codeSystem="2.16.840.1.113883.5.1002"/>
                            <observationResult>
                                <templateId root="2.16.840.1.113883.3.795.11.6.3.1"/>
                                <id root="{UNIQUE_IDENTIFIER10}"/>
                                <!-- observationFocus specifies the vaccine group for this recommendation -->
                                <observationFocus code="{VACCINE_GROUP_RECOMMENDATION_FOCUS_CODE}"
                                                  codeSystem="2.16.840.1.113883.3.795.12.100.1"
                                                  displayName="…" originalText="…"/>
                                <!-- observationValue specifies the recommendation; currently either RECOMMENDED, FUTURE_RECOMMENDED, CONDITIONAL or NOT_RECOMMENDED -->
                                <observationValue>
                                    <concept code="{RECOMMENDATION_CODE}" codeSystem="2.16.840.1.113883.3.795.12.100.5"
                                             displayName="…"
                                             originalText="…"/>
                                </observationValue>
                                <!-- Optional (repeatable) interpretation element specify why the reason for the above recommendation value -->
                                <interpretation code="{RECOMMENDATION_REASON_CODE}" codeSystem="2.16.840.1.113883.3.795.12.100.6"
                                                displayName="…"
                                                originalText="…"/>
                            </observationResult>
                        </relatedClinicalStatement>
                    </substanceAdministrationProposal>
                    <!-- SubstanceAdministrationProposal Section Ends for vaccine group #1 -->
                    <!-- SubstanceAdministrationProposal for vaccine group #2 -->
                    <substanceAdministrationProposal>
                        <templateId root="2.16.840.1.113883.3.795.11.9.3.1"/>
                        <id root="{UNIQUE_IDENTIFIER11}"/>
                        <substanceAdministrationGeneralPurpose code="384810002" codeSystem="2.16.840.1.113883.6.5"/>
                        <substance>
                            <id root="{UNIQUE_IDENTIFIER12}"/>
                            <!-- substanceCode specifies the vaccine or vaccine group for this recommendation. If a specific vaccine is
                            recommended, ICE will populate this with a CVX code. More commonly, this attribute will be populated with the vaccine
                            group code using code system 2.16.840.1.113883.3.795.12.100.1 as in the example below In this example, substanceCode
                            specifies the vaccine group for this recommendation -->
                            <substanceCode code="{VACCINE_GROUP_OR_VACCINE_SPECIFIC_CODE}"
                                           codeSystem="<2.16.840.1.113883.12.292 if vaccine> or < 2.16.840.1.113883.3.795.12.100.1 if vaccine group>"
                                           displayName="…" originalText="…"/>
                        </substance>
                        <!-- <relatedClinicalStatement/> contains the recommendation forecast and associated reasons for the vaccine group specified by the below <observationFocus/> element -->
                        <relatedClinicalStatement>
                            <targetRelationshipToSource code="RSON" codeSystem="2.16.840.1.113883.5.1002"/>
                            <observationResult>
                                <templateId root="2.16.840.1.113883.3.795.11.6.3.1"/>
                                <id root="{UNIQUE_IDENTIFIER13}"/>
                                <!-- observationFocus specifies the vaccine group for this recommendation. -->
                                <observationFocus code="{VACCINE_RECOMMENDATION_FOCUS_CODE}"
                                                  codeSystem="2.16.840.1.113883.3.795.12.100.1"
                                                  displayName="…" originalText="…"/>
                                <!-- observationValue specifies the recommendation; currently either RECOMMENDED, FUTURE_RECOMMENDED, CONDITIONAL or NOT_RECOMMENDED -->
                                <observationValue>
                                    <concept code="{RECOMMENDATION_CODE}" codeSystem="2.16.840.1.113883.3.795.12.100.5"
                                             displayName="…"
                                             originalText="…"/>
                                </observationValue>
                                <!-- Optional (repeatable) interpretation element specify why the reason for the above recommendation value -->
                                <interpretation code="{RECOMMENDATION_REASON_CODE}" codeSystem="2.16.840.1.113883.3.795.12.100.6"
                                                displayName="…"
                                                originalText="…"/>
                            </observationResult>
                        </relatedClinicalStatement>
                    </substanceAdministrationProposal>
                    <!-- SubstanceAdministrationProposal Section Ends for vaccine group #2 -->
                    <!-- SubstanceAdministrationProposal Section Repeated for remaining vaccine group or vaccine-specific recommendations -->
                    <substanceAdministrationProposal>
                        ...
                    </substanceAdministrationProposal>
                    <!-- SubstanceAdministrationProposal Section Ends -->
                </substanceAdministrationProposals>
                <!-- ICE Recommendations Section Ends -->
            </clinicalStatements>
        </patient>
        <!-- Patient Output Section Ends -->
    </vmrOutput>
    <!-- VMR Output Section Ends -->
</ns5:cdsOutput>
        <!-- CDSOutput Section Ends -->
        <!-- Message Ends -->
```

### Sample Output Message

The following sample output shows the evaluations for 4 administered shots and one accompanying Hep B recommendation. The patient
was born on 1/1/1990. Disease immunity was documented on 3/15/1996 and the test was executed when the patient’s age was 21 years, 11
months and 11 days old (*i.e.* – 8015 days). (Recall that ICE will evaluate and forecast at a specified time via the DSS
evaluatedAtSpecifiedTime operation.)

```xml
<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<ns5:cdsOutput xmlns:ns2="org.opencds" xmlns:ns3="org.opencds.vmr.v1_0.schema.vmr" xmlns:ns4="org.opencds.vmr.v1_0.schema.cdsinput"
               xmlns:ns5="org.opencds.vmr.v1_0.schema.cdsoutput">
    <vmrOutput>
        <templateId root="2.16.840.1.113883.3.795.11.1.1"/>
        <patient>
            <templateId root="2.16.840.1.113883.3.795.11.2.1.1"/>
            <id root="2.16.840.1.113883.3.795.12.100.11" extension="92"/>
            <demographics>
                <birthTime value="19900101"/>
                <gender code="M" codeSystem="2.16.840.1.113883.5.1" displayName="Male" originalText="M"/>
            </demographics>
            <clinicalStatements>
                <observationResults>
                    <observationResult>
                        <templateId root="2.16.840.1.113883.3.795.11.6.3.1"/>
                        <id root="617478b8-b6eb-4988-853a-b5f5c2441eb8"/>
                        <observationFocus code="070.30" codeSystem="2.16.840.1.113883.6.103" displayName="Hepatitis B"
                                          originalText="070.30"/>
                        <observationEventTime low="19960315" high="19960315"/>
                        <observationValue>
                            <concept code="DISEASE_DOCUMENTED" codeSystem="2.16.840.1.113883.3.795.12.100.8"
                                     displayName="Disease Documented" originalText="DISEASE_DOCUMENTED"/>
                        </observationValue>
                        <interpretation code="IS_IMMUNE" codeSystem="2.16.840.1.113883.3.795.12.100.9" displayName="Is Immune"
                                        originalText="IS_IMMUNE"/>
                    </observationResult>
                </observationResults>
                <substanceAdministrationEvents>
                    <substanceAdministrationEvent>
                        <templateId root="2.16.840.1.113883.3.795.11.9.1.1"/>
                        <id root="2.16.840.1.113883.3.795.12.100.10" extension="230"/>
                        <substanceAdministrationGeneralPurpose code="384810002" codeSystem="2.16.840.1.113883.6.5"/>
                        <substance>
                            <id root="1094b5c2-03f7-472d-bf62-989138841492"/>
                            <substanceCode code="45" codeSystem="2.16.840.1.113883.12.292" displayName="HepB NOS"
                                           originalText="45"/>
                        </substance>
                        <administrationTimeInterval low="19900315" high="19900315"/>
                        <relatedClinicalStatement>
                            <targetRelationshipToSource code="PERT" codeSystem="2.16.840.1.113883.5.1002"/>
                            <substanceAdministrationEvent>
                                <templateId root="2.16.840.1.113883.3.795.11.9.1.1"/>
                                <id root="7de6fc89-f6a7-4926-ad84-82708d87aaff"/>
                                <substanceAdministrationGeneralPurpose code="384810002" codeSystem="2.16.840.1.113883.6.5"/>
                                <substance>
                                    <id root="4d0ea31e-04ac-4bd7-8fbf-3e1f7423b5e0"/>
                                    <substanceCode code="45" codeSystem="2.16.840.1.113883.12.292" displayName="HepB NOS"
                                                   originalText="45"/>
                                </substance>
                                <administrationTimeInterval low="19900315" high="19900315"/>
                                <isValid value="true"/>
                                <relatedClinicalStatement>
                                    <targetRelationshipToSource code="PERT" codeSystem="2.16.840.1.113883.5.1002"/>
                                    <observationResult>
                                        <templateId root="2.16.840.1.113883.3.795.11.6.3.1"/>
                                        <id root="6c360bc7-afb8-4585-823e-f3297db42048"/>
                                        <observationFocus code="100" codeSystem="2.16.840.1.113883.3.795.12.100.1"
                                                          displayName="Immunization Validity (Hep B Component)" originalText="100"/>
                                        <observationValue>
                                            <concept code="VALID" codeSystem="2.16.840.1.113883.3.795.12.100.2"
                                                     displayName="Valid Immunization" originalText="VALID"/>
                                        </observationValue>
                                    </observationResult>
                                </relatedClinicalStatement>
                            </substanceAdministrationEvent>
                        </relatedClinicalStatement>
                    </substanceAdministrationEvent>
                    <substanceAdministrationEvent>
                        <templateId root="2.16.840.1.113883.3.795.11.9.1.1"/>
                        <id root="2.16.840.1.113883.3.795.12.100.10" extension="229"/>
                        <substanceAdministrationGeneralPurpose code="384810002" codeSystem="2.16.840.1.113883.6.5"/>
                        <substance>
                            <id root="7bc7d976-1d21-458f-b0ea-21262a1314db"/>
                            <substanceCode code="45" codeSystem="2.16.840.1.113883.12.292" displayName="HepB NOS"
                                           originalText="45"/>
                        </substance>
                        <administrationTimeInterval low="19900401" high="19900401"/>
                        <relatedClinicalStatement>
                            <targetRelationshipToSource code="PERT" codeSystem="2.16.840.1.113883.5.1002"/>
                            <substanceAdministrationEvent>
                                <templateId root="2.16.840.1.113883.3.795.11.9.1.1"/>
                                <id root="b84dd4d8-c942-443a-911e-424834327bca"/>
                                <substanceAdministrationGeneralPurpose code="384810002" codeSystem="2.16.840.1.113883.6.5"/>
                                <substance>
                                    <id root="a8bca109-4b9f-4186-a4f5-8053d74c4a51"/>
                                    <substanceCode code="45" codeSystem="2.16.840.1.113883.12.292" displayName="HepB NOS"
                                                   originalText="45"/>
                                </substance>
                                <administrationTimeInterval low="19900401" high="19900401"/>
                                <isValid value="false"/>
                                <relatedClinicalStatement>
                                    <targetRelationshipToSource code="PERT" codeSystem="2.16.840.1.113883.5.1002"/>
                                    <observationResult>
                                        <templateId root="2.16.840.1.113883.3.795.11.6.3.1"/>
                                        <id root="b088d0e5-05e4-4aa5-8067-dba69a79e4f1"/>
                                        <observationFocus code="100" codeSystem="2.16.840.1.113883.3.795.12.100.1"
                                                          displayName="Immunization Validity (Hep B Component)" originalText="100"/>
                                        <observationValue>
                                            <concept code="INVALID" codeSystem="2.16.840.1.113883.3.795.12.100.2"
                                                     displayName="Invalid Immunization" originalText="INVALID"/>
                                        </observationValue>
                                        <interpretation code="BELOW_MINIMUM_INTERVAL" codeSystem="2.16.840.1.113883.3.795.12.100.3"
                                                        displayName="Below Minimum Interval" originalText="BELOW_MINIMUM_INTERVAL"/>
                                    </observationResult>
                                </relatedClinicalStatement>
                            </substanceAdministrationEvent>
                        </relatedClinicalStatement>
                    </substanceAdministrationEvent>
                    <substanceAdministrationEvent>
                        <templateId root="2.16.840.1.113883.3.795.11.9.1.1"/>
                        <id root="2.16.840.1.113883.3.795.12.100.10" extension="228"/>
                        <substanceAdministrationGeneralPurpose code="384810002" codeSystem="2.16.840.1.113883.6.5"/>
                        <substance>
                            <id root="85818577-26e6-49a0-bd64-8062518b40da"/>
                            <substanceCode code="08" codeSystem="2.16.840.1.113883.12.292" displayName="HepB peds &lt; 20yrs"
                                           originalText="08"/>
                        </substance>
                        <administrationTimeInterval low="19960315" high="19960315"/>
                        <relatedClinicalStatement>
                            <targetRelationshipToSource code="PERT" codeSystem="2.16.840.1.113883.5.1002"/>
                            <substanceAdministrationEvent>
                                <templateId root="2.16.840.1.113883.3.795.11.9.1.1"/>
                                <id root="6d32bcec-4244-4e89-8d17-62097b775714"/>
                                <substanceAdministrationGeneralPurpose code="384810002" codeSystem="2.16.840.1.113883.6.5"/>
                                <substance>
                                    <id root="7c8035f2-d860-4b80-8b9e-5673d3ba6c36"/>
                                    <substanceCode code="08" codeSystem="2.16.840.1.113883.12.292"
                                                   displayName="HepB peds &lt; 20yrs" originalText="08"/>
                                </substance>
                                <administrationTimeInterval low="19960315" high="19960315"/>
                                <isValid value="false"/>
                                <relatedClinicalStatement>
                                    <targetRelationshipToSource code="PERT" codeSystem="2.16.840.1.113883.5.1002"/>
                                    <observationResult>
                                        <templateId root="2.16.840.1.113883.3.795.11.6.3.1"/>
                                        <id root="d792be0e-1037-4d09-93e6-25ce729d93e0"/>
                                        <observationFocus code="100" codeSystem="2.16.840.1.113883.3.795.12.100.1"
                                                          displayName="Immunization Validity (Hep B Component)" originalText="100"/>
                                        <observationValue>
                                            <concept code="ACCEPTED" codeSystem="2.16.840.1.113883.3.795.12.100.2"
                                                     displayName="Accepted Immunization" originalText="ACCEPTED"/>
                                        </observationValue>
                                        <interpretation code="PROOF_OF_IMMUNITY" codeSystem="2.16.840.1.113883.3.795.12.100.3"
                                                        displayName="Proof of Immunity" originalText="PROOF_OF_IMMUNITY"/>
                                    </observationResult>
                                </relatedClinicalStatement>
                            </substanceAdministrationEvent>
                        </relatedClinicalStatement>
                    </substanceAdministrationEvent>
                    <substanceAdministrationEvent>
                        <templateId root="2.16.840.1.113883.3.795.11.9.1.1"/>
                        <id root="2.16.840.1.113883.3.795.12.100.10" extension="227"/>
                        <substanceAdministrationGeneralPurpose code="384810002" codeSystem="2.16.840.1.113883.6.5"/>
                        <substance>
                            <id root="20ce1691-1e81-4af6-8c25-e40773159cd2"/>
                            <substanceCode code="08" codeSystem="2.16.840.1.113883.12.292" displayName="HepB peds &lt; 20yrs"
                                           originalText="08"/>
                        </substance>
                        <administrationTimeInterval low="20100201" high="20100201"/>
                        <relatedClinicalStatement>
                            <targetRelationshipToSource code="PERT" codeSystem="2.16.840.1.113883.5.1002"/>
                            <substanceAdministrationEvent>
                                <templateId root="2.16.840.1.113883.3.795.11.9.1.1"/>
                                <id root="efaf05b0-6664-47fa-9fad-0a7a68f48049"/>
                                <substanceAdministrationGeneralPurpose code="384810002" codeSystem="2.16.840.1.113883.6.5"/>
                                <substance>
                                    <id root="6a2b2fb2-a55a-4919-9937-a5af77fa400a"/>
                                    <substanceCode code="08" codeSystem="2.16.840.1.113883.12.292"
                                                   displayName="HepB peds &lt; 20yrs" originalText="08"/>
                                </substance>
                                <administrationTimeInterval low="20100201" high="20100201"/>
                                <isValid value="false"/>
                                <relatedClinicalStatement>
                                    <targetRelationshipToSource code="PERT" codeSystem="2.16.840.1.113883.5.1002"/>
                                    <observationResult>
                                        <templateId root="2.16.840.1.113883.3.795.11.6.3.1"/>
                                        <id root="46ef3a8c-da1c-4c2f-943a-513552494a46"/>
                                        <observationFocus code="100" codeSystem="2.16.840.1.113883.3.795.12.100.1"
                                                          displayName="Immunization Validity (Hep B Component)" originalText="100"/>
                                        <observationValue>
                                            <concept code="ACCEPTED" codeSystem="2.16.840.1.113883.3.795.12.100.2"
                                                     displayName="Accepted Immunization" originalText="ACCEPTED"/>
                                        </observationValue>
                                        <interpretation code="PROOF_OF_IMMUNITY" codeSystem="2.16.840.1.113883.3.795.12.100.3"
                                                        displayName="Proof of Immunity" originalText="PROOF_OF_IMMUNITY"/>
                                    </observationResult>
                                </relatedClinicalStatement>
                            </substanceAdministrationEvent>
                        </relatedClinicalStatement>
                    </substanceAdministrationEvent>
                </substanceAdministrationEvents>
                <substanceAdministrationProposals>
                    <substanceAdministrationProposal>
                        <templateId root="2.16.840.1.113883.3.795.11.9.3.1"/>
                        <id root="88758294-7f20-4491-aaae-6450fb1fb3fc"/>
                        <substanceAdministrationGeneralPurpose code="384810002" codeSystem="2.16.840.1.113883.6.5"/>
                        <substance>
                            <id root="2a048d0b-e15e-46f0-9008-397742e90afa"/>
                            <substanceCode code="100" codeSystem="2.16.840.1.113883.3.795.12.100.1"
                                           displayName="Immunization Recommendation Focus (Hep B)" originalText="100"/>
                        </substance>
                        <relatedClinicalStatement>
                            <targetRelationshipToSource code="RSON" codeSystem="2.16.840.1.113883.5.1002"/>
                            <observationResult>
                                <templateId root="2.16.840.1.113883.3.795.11.6.3.1"/>
                                <id root="f8592ea2-22b4-4619-bb4b-8a4865753561"/>
                                <observationFocus code="100" codeSystem="2.16.840.1.113883.3.795.12.100.1"
                                                  displayName="Immunization Recommendation Focus (Hep B)" originalText="100"/>
                                <observationValue>
                                    <concept code="NOT_RECOMMENDED" codeSystem="2.16.840.1.113883.3.795.12.100.5"
                                             displayName="Not Recommended" originalText="NOT_RECOMMENDED"/>
                                </observationValue>
                                <interpretation code="PROOF_OF_IMMUNITY" codeSystem="2.16.840.1.113883.3.795.12.100.6"
                                                displayName="Proof of Immunity" originalText="PROOF_OF_IMMUNITY"/>
                            </observationResult>
                        </relatedClinicalStatement>
                    </substanceAdministrationProposal>
                </substanceAdministrationProposals>
            </clinicalStatements>
        </patient>
    </vmrOutput>
</ns5:cdsOutput>
```

### Output Node Elements and Attributes

The table below lists the XML nodes and attributes that are utilized in the output message. Notice that the output message structure
contains much of what was provided on input, with additional elements and attributes encompassing evaluations and forecasts. Usage
notes are provided. Some attribute values are coded.

The accepted values are maintained in
[ICE Code Values index](../reference/_ice-code-values.md), with vaccine CVX values in
[Supported Vaccines](../reference/supported-vaccines.md), status values in the
[Evaluation and Recommendations Status Codes](../reference/evaluation-and-recommendation-statuses.md), and reason values in
[Disease Immunity Codes](../reference/disease-immunity.md)
and [Evaluation and Recommendation Reasons](../reference/evaluation-and-recommendation-reasons.md). Refer to the
[Output Message Format Section](#output-message-format) for a description on the structure of the output message.

| Attribute                                                                                                                                                                                                                                                                                                                                                                                                                                                                                       | Datatype | Always Present? | Value Same as in Input Message? | Usage                                                                                                                                                                                                                                                                                                                                                                                                                                      |
|-------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------|----------|-----------------|---------------------------------|--------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------|
| &lt;cdsOutput&gt; This section is always provided                                                                                                                                                                                                                                                                                                                                                                                                                                               |          |                 |                                 |                                                                                                                                                                                                                                                                                                                                                                                                                                            |
| &lt;templateId root&gt;                                                                                                                                                                                                                                                                                                                                                                                                                                                                         | UUID     | Y               | Y                               | Set to "2.16.840.1.113883.3.795.11.1.1"                                                                                                                                                                                                                                                                                                                                                                                                    |
| &lt;cdsOutput&gt;&lt;vmrOutput&gt; This section is always provided                                                                                                                                                                                                                                                                                                                                                                                                                              |          |                 |                                 |                                                                                                                                                                                                                                                                                                                                                                                                                                            |
| &lt;templateId root&gt;                                                                                                                                                                                                                                                                                                                                                                                                                                                                         | UUID     | Y               | Y                               | Set to “2.16.840.1.113883.3.795.11.1.1”                                                                                                                                                                                                                                                                                                                                                                                                    |
| &lt;cdsOutput&gt;&lt;vmrOutput&gt;&lt;patient&gt; This section is always provided                                                                                                                                                                                                                                                                                                                                                                                                               |          |                 |                                 |                                                                                                                                                                                                                                                                                                                                                                                                                                            |
| &lt;templateId root&gt;                                                                                                                                                                                                                                                                                                                                                                                                                                                                         | UUID     | Y               | Y                               | Set to “2.16.840.1.113883.3.795.11.2.1.1”                                                                                                                                                                                                                                                                                                                                                                                                  |
| &lt;id root&gt;                                                                                                                                                                                                                                                                                                                                                                                                                                                                                 | UUID     | Y               | Y                               | UUID used to form a unique value across all id elements for the message. May be combined with id.extension attribute (below) to form uniqueness if desired.                                                                                                                                                                                                                                                                                |
| &lt;id extension&gt;                                                                                                                                                                                                                                                                                                                                                                                                                                                                            | String   | N               | Y                               | Character string that when appended to the id.root attribute forms a unique value for the message. If id.root is unique on its own, this attribute is not required.                                                                                                                                                                                                                                                                        |
| &lt;cdsOutput&gt;&lt;vmrOutput&gt;&lt;patient&gt;&lt;demographics&gt; This section is always provided with the birthdate and gender of the patient                                                                                                                                                                                                                                                                                                                                              |          |                 |                                 |                                                                                                                                                                                                                                                                                                                                                                                                                                            |
| &lt;birthTime value&gt;                                                                                                                                                                                                                                                                                                                                                                                                                                                                         | TS       | Y               | Y                               | Birthdate of the patient. Set to a timestamp value with the format YYYYMMDD.                                                                                                                                                                                                                                                                                                                                                               |
| &lt;gender code&gt;                                                                                                                                                                                                                                                                                                                                                                                                                                                                             | String   | Y               | Y                               | Gender of the patient. Set as “M” for Male or “F” for Female.                                                                                                                                                                                                                                                                                                                                                                              |
| &lt;gender codeSystem&gt;                                                                                                                                                                                                                                                                                                                                                                                                                                                                       | UUID     | Y               | Y                               | Codesystem used by ICE to interpret gender.code. Set to "2.16.840.1.113883.5.1".                                                                                                                                                                                                                                                                                                                                                           |
| &lt;gender displayName&gt;                                                                                                                                                                                                                                                                                                                                                                                                                                                                      | String   | N               | Y                               | Display name for Gender. In the future, functionality may be added to ICE to support client-customizable display names for use by the client.                                                                                                                                                                                                                                                                                              |
| &lt;gender originalText&gt;                                                                                                                                                                                                                                                                                                                                                                                                                                                                     | String   | N               | Y                               | Original Text name for Gender. In the future, functionality may be added to ICE to support client-customizable original-text names for use by the client.                                                                                                                                                                                                                                                                                  |
| &lt;cdsOutput&gt;&lt;vmrOutput&gt;&lt;patient&gt;&lt;clinicalStatements&gt; This section is always provided.                                                                                                                                                                                                                                                                                                                                                                                    |          |                 |                                 |                                                                                                                                                                                                                                                                                                                                                                                                                                            |
| &lt;cdsOutput&gt;&lt;vmrOutput&gt;&lt;patient&gt;&lt;clinicalStatements&gt;&lt;observationResults&gt; This section is optionally provided to specify all instances of disease immunity for the patient. Each instance of disease immunity is specified by an &lt;observationResult&gt; section                                                                                                                                                                                                  |          |                 |                                 |                                                                                                                                                                                                                                                                                                                                                                                                                                            |
| &lt;cdsOutput&gt;&lt;vmrOutput&gt;&lt;patient&gt;&lt;clinicalStatements&gt;&lt;observationResults&gt;&lt;observationResult&gt; Repeated for each instance of disease immunity, if any.                                                                                                                                                                                                                                                                                                          |          |                 |                                 |                                                                                                                                                                                                                                                                                                                                                                                                                                            |
| &lt;templateId root&gt;                                                                                                                                                                                                                                                                                                                                                                                                                                                                         | UUID     | Y               | Y                               | Set to “2.16.840.1.113883.3.795.11.6.3.1”                                                                                                                                                                                                                                                                                                                                                                                                  |
| &lt;id root&gt;                                                                                                                                                                                                                                                                                                                                                                                                                                                                                 | UUID     | Y               | Y                               | UUID used to form a unique value across all id elements for the message. Can be combined with id.extension attribute (below) to form uniqueness if desired.                                                                                                                                                                                                                                                                                |
| &lt;id extension&gt;                                                                                                                                                                                                                                                                                                                                                                                                                                                                            | String   | N               | Y                               | Character string that when appended to the id.root attribute forms a unique value for the message. If id.root is unique on its own, this attribute is not required.                                                                                                                                                                                                                                                                        |
| &lt;observationFocus code&gt;                                                                                                                                                                                                                                                                                                                                                                                                                                                                   | String   | Y               | Y                               | Code value specifying the focus of this observation related to disease immunity. Refer to the code table for the below codeSystem for valid values.                                                                                                                                                                                                                                                                                        |
| &lt;observationFocus codeSystem&gt;                                                                                                                                                                                                                                                                                                                                                                                                                                                             | UUID     | Y               | Y                               | Code System used by ICE to interpret the above observationFocus code. This should have been set to “2.16.840.1.113883.6.103” by the client application for disease immunity focus.                                                                                                                                                                                                                                                         |
| &lt;observationEventTime low&gt;                                                                                                                                                                                                                                                                                                                                                                                                                                                                | TS       | Y               | Y                               | Date that the disease immunity was recorded. Set to a timestamp value with the format YYYYMMDD                                                                                                                                                                                                                                                                                                                                             |
| &lt;observationEventTime high&gt;                                                                                                                                                                                                                                                                                                                                                                                                                                                               | TS       | Y               | Y                               | Date that the disease immunity was recorded. Set to the same timestamp value as observationEventTime.low (format YYYYMMDD)                                                                                                                                                                                                                                                                                                                 |
| &lt;interpretation code&gt;                                                                                                                                                                                                                                                                                                                                                                                                                                                                     | String   | Y               | Y                               | Interpretation element is repeatable. Code value specifying how ICE interpreted the nested &lt;observationValue&gt; with respect to disease immunity. Refer to the code table for the below codeSystem for valid values                                                                                                                                                                                                                    |
| &lt;interpretation codeSystem&gt;                                                                                                                                                                                                                                                                                                                                                                                                                                                               | UUID     | Y               | Y                               | Interpretation element is repeatable. Code System used by ICE to interpret the above interpretation code. This should have been set to “2.16.840.1.113883.3.795.12.100.9” by the client application for disease immunity interpretation.                                                                                                                                                                                                   |
| &lt;interpretation displayName&gt;                                                                                                                                                                                                                                                                                                                                                                                                                                                              | String   | N               | Y                               | Interpretation element is repeatable. Display name corresponding with the above interpretation code. In the future, functionality may be added to ICE to support client-customizable display names for use by the client.                                                                                                                                                                                                                  |
| &lt;interpretation originalText&gt;                                                                                                                                                                                                                                                                                                                                                                                                                                                             | String   | N               | Y                               | Interpretation element is repeatable. Original text name corresponding with the above interpretation code. In the future, functionality may be added to ICE to support client-customizable original-text names for use by the client.                                                                                                                                                                                                      |
| &lt;cdsOutput&gt;&lt;vmrOutput&gt;&lt;patient&gt;&lt;clinicalStatements&gt;&lt;observationResults&gt;&lt;observationResult&gt;&lt;observationValue&gt; Required section if ancestor &lt;observationResult&gt; section is present.                                                                                                                                                                                                                                                               |          |                 |                                 |                                                                                                                                                                                                                                                                                                                                                                                                                                            |
| &lt;concept code&gt;                                                                                                                                                                                                                                                                                                                                                                                                                                                                            | String   | Y               | Y                               | Code value specifying the disease immunity value for the above &lt;observationFocus/&gt;. Refer to the code table for the below codeSystem for valid values.                                                                                                                                                                                                                                                                               |
| &lt;concept codeSystem&gt;                                                                                                                                                                                                                                                                                                                                                                                                                                                                      | UUID     | Y               | Y                               | Code System used by ICE to interpret the above concept code. Set to “2.16.840.1.113883.3.795.12.100.8”                                                                                                                                                                                                                                                                                                                                     |
| &lt;concept displayName&gt;                                                                                                                                                                                                                                                                                                                                                                                                                                                                     | String   | N               | Y                               | Display name corresponding with the above observation value code. In the future, functionality may be added to ICE to support client-customizable display names for use by the client.                                                                                                                                                                                                                                                     |
| &lt;concept originalText&gt;                                                                                                                                                                                                                                                                                                                                                                                                                                                                    | String   | N               | Y                               | Original text corresponding to the above observation value code. In the future, functionality may be added to ICE to support client-customizable original-text names for use by the client.                                                                                                                                                                                                                                                |
| &lt;cdsOutput&gt;&lt;vmrOutput&gt;&lt;patient&gt;&lt;clinicalStatements&gt;&lt;substanceAdministrationEvents&gt; This section is optional. Specified when there are shots that have been administered. They are reported to ICE as a part of the patient’s immunization history. Each instance of an administered shot is specified by a &lt;substanceAdministrationEvent&gt; section                                                                                                           |          |                 |                                 |                                                                                                                                                                                                                                                                                                                                                                                                                                            |
| &lt;cdsOutput&gt;&lt;vmrOutput&gt;&lt;patient&gt;&lt;clinicalStatements&gt;&lt;substanceAdministrationEvents&gt;&lt;substanceAdministrationEvent&gt; Repeated for each instance of an administered shot.                                                                                                                                                                                                                                                                                        |          |                 |                                 |                                                                                                                                                                                                                                                                                                                                                                                                                                            |
| &lt;templateId root&gt;                                                                                                                                                                                                                                                                                                                                                                                                                                                                         | UUID     | Y               | Y                               | Set to “2.16.840.1.113883.3.795.11.9.1.1”                                                                                                                                                                                                                                                                                                                                                                                                  |
| &lt;id root&gt;                                                                                                                                                                                                                                                                                                                                                                                                                                                                                 | UUID     | Y               | Y                               | UUID used to form a unique value across all id elements for the message. Can be combined with id.extension attribute (below) to form uniqueness if desired.                                                                                                                                                                                                                                                                                |
| &lt;id extension&gt;                                                                                                                                                                                                                                                                                                                                                                                                                                                                            | String   | N               | Y                               | Character string that when appended to the id.root attribute forms a unique value for the message. If id.root is unique on its own, this attribute is not required.                                                                                                                                                                                                                                                                        |
| &lt;substanceAdministrationGeneralPurpose code&gt;                                                                                                                                                                                                                                                                                                                                                                                                                                              | String   | Y               | Y                               | Set to “384810002”                                                                                                                                                                                                                                                                                                                                                                                                                         |
| &lt;substanceAdministrationGeneralPurpose codeSystem&gt;                                                                                                                                                                                                                                                                                                                                                                                                                                        | UUID     | Y               | Y                               | Set to “2.16.840.1.113883.6.5”                                                                                                                                                                                                                                                                                                                                                                                                             |
| &lt;administrationTimeInterval low&gt;                                                                                                                                                                                                                                                                                                                                                                                                                                                          | TS       | Y               | Y                               | Start of the administration interval. May include the supplied time and offset.                                                                                                                                                                                                                                                                                                                                                            |
| &lt;administrationTimeInterval high&gt;                                                                                                                                                                                                                                                                                                                                                                                                                                                         | TS       | Y               | Y                               | End of the administration interval. May include the supplied time and offset.                                                                                                                                                                                                                                                                                                                                                              |
| &lt;cdsOutput&gt;&lt;vmrOutput&gt;&lt;patient&gt;&lt;clinicalStatements&gt;&lt;substanceAdministrationEvents&gt;&lt;substanceAdministrationEvent&gt;&lt;substance&gt; Required if ancestor &lt;substanceAdministrationEvent/&gt; section is present                                                                                                                                                                                                                                             |          |                 |                                 |                                                                                                                                                                                                                                                                                                                                                                                                                                            |
| &lt;id root&gt;                                                                                                                                                                                                                                                                                                                                                                                                                                                                                 | UUID     | Y               | Y                               | UUID used to form a unique value across all id elements for the message. Can be combined with id.extension attribute (below) to form uniqueness if desired.                                                                                                                                                                                                                                                                                |
| &lt;id extension&gt;                                                                                                                                                                                                                                                                                                                                                                                                                                                                            | String   | N               | Y                               | Character string that when appended to the id.root attribute forms a unique value for the message. If id.root is unique on its own, this attribute is not required.                                                                                                                                                                                                                                                                        |
| &lt;substanceCode code&gt;                                                                                                                                                                                                                                                                                                                                                                                                                                                                      | String   | Y               | N                               | CVX code of the vaccine administered. In future versions of ICE, this value will be the same as that in the input message.                                                                                                                                                                                                                                                                                                                 |
| &lt;substanceCode codeSystem&gt;                                                                                                                                                                                                                                                                                                                                                                                                                                                                | UUID     | Y               | N                               | ICE sets this to “2.16.840.1.113883.12.292”, the OID for CVX codes.                                                                                                                                                                                                                                                                                                                                                                        |
| &lt;substanceCode displayName&gt;                                                                                                                                                                                                                                                                                                                                                                                                                                                               | String   | N               | N                               | Display name corresponding with the above CVX code. In the future, functionality may be added to ICE to support client-customizable display names for use by the client.                                                                                                                                                                                                                                                                   |
| &lt;substanceCode originalText&gt;                                                                                                                                                                                                                                                                                                                                                                                                                                                              | String   | N               | N                               | Original text corresponding with the above CVX code. In the future, functionality may be added to ICE to support client-customizable display names for use by the client.                                                                                                                                                                                                                                                                  |
| &lt;cdsOutput&gt;&lt;vmrOutput&gt;&lt;patient&gt;&lt;clinicalStatements&gt;&lt;substanceAdministrationEvents&gt;&lt;substanceAdministrationEvent&gt;&lt;relatedClinicalStatement&gt; This element was not provided on input but is present on output for its ancestor &lt;substanceAdministrationEvent/&gt;. It is included to list evaluation information for a component vaccine. Repeatable for each component vaccine of the administered shot.                                             |          |                 |                                 |                                                                                                                                                                                                                                                                                                                                                                                                                                            |
| &lt;targetRelationshipToSource code&gt;                                                                                                                                                                                                                                                                                                                                                                                                                                                         | String   | Y               | N/A                             | Set to “PERT”                                                                                                                                                                                                                                                                                                                                                                                                                              |
| &lt;targetRelationshipToSource codeSystem&gt;                                                                                                                                                                                                                                                                                                                                                                                                                                                   | UUID     | Y               | N/A                             | Set to “2.16.840.1.113883.5.1002”                                                                                                                                                                                                                                                                                                                                                                                                          |
| &lt;cdsOutput&gt;&lt;vmrOutput&gt;&lt;patient&gt;&lt;clinicalStatements&gt;&lt;substanceAdministrationEvents&gt;&lt;substanceAdministrationEvent&gt;&lt;relatedClinicalStatement&gt;&lt;substanceAdministrationEvent&gt;                                                                                                                                                                                                                                                                        |          |                 |                                 |                                                                                                                                                                                                                                                                                                                                                                                                                                            |
| &lt;templateId root&gt;                                                                                                                                                                                                                                                                                                                                                                                                                                                                         | UUID     | Y               | N/A                             | Set to “2.16.840.1.113883.3.795.11.9.1.1”                                                                                                                                                                                                                                                                                                                                                                                                  |
| &lt;id root&gt;                                                                                                                                                                                                                                                                                                                                                                                                                                                                                 | UUID     | Y               | N/A                             | UUID used to form a unique value across all id elements for the message. Can be combined with id.extension attribute (below) to form uniqueness if desired.                                                                                                                                                                                                                                                                                |
| &lt;id extension&gt;                                                                                                                                                                                                                                                                                                                                                                                                                                                                            | String   | N               | N/A                             | Character string that when appended to the id.root attribute forms a unique value for the message. If id.root is unique on its own, this attribute is not required.                                                                                                                                                                                                                                                                        |
| &lt;substanceAdministrationGeneralPurpose code&gt;                                                                                                                                                                                                                                                                                                                                                                                                                                              | String   | Y               | N/A                             | ICE sets this to “384810002”                                                                                                                                                                                                                                                                                                                                                                                                               |
| &lt;substanceAdministrationGeneralPurpose codeSystem&gt;                                                                                                                                                                                                                                                                                                                                                                                                                                        | UUID     | Y               | N/A                             | ICE sets this to “2.16.840.1.113883.6.5”                                                                                                                                                                                                                                                                                                                                                                                                   |
| &lt;administrationTimeInterval low&gt;                                                                                                                                                                                                                                                                                                                                                                                                                                                          | TS       | Y               | Y                               | Start of the administration interval. May include the supplied time and offset.                                                                                                                                                                                                                                                                                                                                                            |
| &lt;administrationTimeInterval high&gt;                                                                                                                                                                                                                                                                                                                                                                                                                                                         | TS       | Y               | Y                               | End of the administration interval. May include the supplied time and offset.                                                                                                                                                                                                                                                                                                                                                              |
| &lt;isValid value&gt;                                                                                                                                                                                                                                                                                                                                                                                                                                                                           | boolean  | N               | N/A                             | Set to true if component vaccine evaluated as VALID; false if anything other than VALID                                                                                                                                                                                                                                                                                                                                                    |
| &lt;cdsOutput&gt;&lt;vmrOutput&gt;&lt;patient&gt;&lt;clinicalStatements&gt;&lt;substanceAdministrationEvents&gt;&lt;substanceAdministrationEvent&gt;&lt;relatedClinicalStatement&gt;&lt;substanceAdministrationEvent&gt;&lt;substance&gt; This element was not provided on input but is present on output if ancestor &lt;substanceAdministrationEvent/&gt; is present. This section indicates the component vaccine in question and it is not repeatable.                                      |          |                 |                                 |                                                                                                                                                                                                                                                                                                                                                                                                                                            |
| &lt;id root&gt;                                                                                                                                                                                                                                                                                                                                                                                                                                                                                 | UUID     | Y               | N/A                             | UUID used to form a unique value across all id elements for the message. Can be combined with id.extension attribute (below) to form uniqueness if desired.                                                                                                                                                                                                                                                                                |
| &lt;id extension&gt;                                                                                                                                                                                                                                                                                                                                                                                                                                                                            | String   | N               | N/A                             | Character string that when appended to the id.root attribute forms a unique value for the message. If id.root is unique on its own, this attribute is not required.                                                                                                                                                                                                                                                                        |
| &lt;substanceCode code&gt;                                                                                                                                                                                                                                                                                                                                                                                                                                                                      | String   | Y               | N                               | CVX code of the component vaccine.                                                                                                                                                                                                                                                                                                                                                                                                         |
| &lt;substanceCode codeSystem&gt;                                                                                                                                                                                                                                                                                                                                                                                                                                                                | UUID     | Y               | N                               | ICE sets this to “2.16.840.1.113883.12.292”, the OID for CVX codes                                                                                                                                                                                                                                                                                                                                                                         |
| &lt;substanceCode displayName&gt;                                                                                                                                                                                                                                                                                                                                                                                                                                                               | String   | N               | N                               | Display name corresponding with the above CVX code. In the future, functionality may be added to ICE to support client-customizable display names for use by the client.                                                                                                                                                                                                                                                                   |
| &lt;substanceCode originalText&gt;                                                                                                                                                                                                                                                                                                                                                                                                                                                              | String   | N               | N                               | Original text corresponding with the above CVX code. In the future, functionality may be added to ICE to support client-customizable display names for use by the client.                                                                                                                                                                                                                                                                  |
| &lt;cdsOutput&gt;&lt;vmrOutput&gt;&lt;patient&gt;&lt;clinicalStatements&gt;&lt;substanceAdministrationEvents&gt;&lt;substanceAdministrationEvent&gt;&lt;relatedClinicalStatement&gt;&lt;substanceAdministrationEvent&gt;&lt;relatedClinicalStatement&gt; This element was not provided on input but is present on output for its ancestor &lt;substanceAdministrationEvent/&gt;. It is a continuation of evaluation information for the component vaccine and not repeated.                     |          |                 |                                 |                                                                                                                                                                                                                                                                                                                                                                                                                                            |
| &lt;targetRelationshipToSource code&gt;                                                                                                                                                                                                                                                                                                                                                                                                                                                         | String   | Y               | N/A                             | Set to “PERT”                                                                                                                                                                                                                                                                                                                                                                                                                              |
| &lt;cdsOutput&gt;&lt;vmrOutput&gt;&lt;patient&gt;&lt;clinicalStatements&gt;&lt;substanceAdministrationEvents&gt;&lt;substanceAdministrationEvent&gt;&lt;relatedClinicalStatement&gt;&lt;substanceAdministrationEvent&gt;&lt;relatedClinicalStatement&gt;&lt;observationResult&gt; Continuation of evaluation information for the component vaccine and not repeatable.                                                                                                                          |          |                 |                                 |                                                                                                                                                                                                                                                                                                                                                                                                                                            |
| &lt;templateId root&gt;                                                                                                                                                                                                                                                                                                                                                                                                                                                                         | UUID     | Y               | N/A                             | Set to “2.16.840.1.113883.3.795.11.6.3.1”                                                                                                                                                                                                                                                                                                                                                                                                  |
| &lt;id root&gt;                                                                                                                                                                                                                                                                                                                                                                                                                                                                                 | UUID     | Y               | N/A                             | UUID used to form a unique value across all id elements for the message. Can be combined with id.extension attribute (below) to form uniqueness if desired.                                                                                                                                                                                                                                                                                |
| &lt;id extension&gt;                                                                                                                                                                                                                                                                                                                                                                                                                                                                            | String   | N               | N/A                             | Character string that when appended to the id.root attribute forms a unique value for the message. If id.root is unique on its own, this attribute is not required.                                                                                                                                                                                                                                                                        |
| &lt;observationFocus code&gt;                                                                                                                                                                                                                                                                                                                                                                                                                                                                   | String   | Y               | N/A                             | Code value specifying the focus of this observation related to evaluation of this component vaccine. Refer to the code table for the below codeSystem for valid values.                                                                                                                                                                                                                                                                    |
| &lt;observationFocus codeSystem&gt;                                                                                                                                                                                                                                                                                                                                                                                                                                                             | UUID     | Y               | N/A                             | Code System used by ICE to interpret the above observationFocus code. Set to “2.16.840.1.113883.3.795.12.100.1” which indicates the vaccine group component that is being evaluated. (e.g. - “Immunization Validity (Hep B Component)”)                                                                                                                                                                                                    |
| &lt;interpretation code&gt;                                                                                                                                                                                                                                                                                                                                                                                                                                                                     | String   | N               | N/A                             | Interpretation element is repeatable. The code value specifies how ICE should interpret the nested &lt;observationValue&gt;. Refer to the code table for the below codeSystem for valid values                                                                                                                                                                                                                                             |
| &lt;interpretation codeSystem&gt;                                                                                                                                                                                                                                                                                                                                                                                                                                                               | UUID     | N               | N/A                             | Interpretation element is repeatable. Set to “2.16.840.1.113883.3.795.12.100.3”                                                                                                                                                                                                                                                                                                                                                            |
| &lt;interpretation displayName&gt;                                                                                                                                                                                                                                                                                                                                                                                                                                                              | String   | N               | N/A                             | Interpretation element is repeatable. Display name corresponding with the above interpretation code. In the future, functionality may be added to ICE to support client-customizable display names for use by the client.                                                                                                                                                                                                                  |
| &lt;interpretation originalText&gt;                                                                                                                                                                                                                                                                                                                                                                                                                                                             | String   | N               | N/A                             | Interpretation element is repeatable. Original text name corresponding with the above interpretation code. In the future, functionality may be added to ICE to support client-customizable original-text names for use by the client.                                                                                                                                                                                                      |
| &lt;cdsOutput&gt;&lt;vmrOutput&gt;&lt;patient&gt;&lt;clinicalStatements&gt;&lt;substanceAdministrationEvents&gt;&lt;substanceAdministrationEvent&gt;&lt;relatedClinicalStatement&gt;&lt;substanceAdministrationEvent&gt;&lt;relatedClinicalStatement&gt;&lt;observationResult&gt;&lt;observationValue&gt; Continuation of evaluation information for the component vaccine and not repeatable.                                                                                                  |          |                 |                                 |                                                                                                                                                                                                                                                                                                                                                                                                                                            |
| &lt;concept code&gt;                                                                                                                                                                                                                                                                                                                                                                                                                                                                            | String   | Y               | N/A                             | Code value specifying the evaluation validity with respect to the above &lt;observationFocus/&gt;. That is, is the component vaccine VALID, INVALID, etc.? Refer to the code table for the below codeSystem for valid values.                                                                                                                                                                                                              |
| &lt;concept codeSystem&gt;                                                                                                                                                                                                                                                                                                                                                                                                                                                                      | UUID     | Y               | N/A                             | Code System used by ICE to interpret the above concept code. ICE sets this to “2.16.840.1.113883.3.795.12.100.2”                                                                                                                                                                                                                                                                                                                           |
| &lt;concept displayName&gt;                                                                                                                                                                                                                                                                                                                                                                                                                                                                     | String   | N               | N/A                             | Display name corresponding with the above observation value code. In the future, functionality may be added to ICE to support client-customizable display names for use by the client.                                                                                                                                                                                                                                                     |
| &lt;concept originalText&gt;                                                                                                                                                                                                                                                                                                                                                                                                                                                                    | String   | N               | N/A                             | Original text corresponding to the above observation value code. In the future, functionality may be added to ICE to support client-customizable original-text names for use by the client.                                                                                                                                                                                                                                                |
| &lt;cdsOutput&gt;&lt;vmrOutput&gt;&lt;patient&gt;&lt;clinicalStatements&gt;&lt;substanceAdministrationProposals&gt; This section is optional. Specified when there are vaccine forecasts. Vaccine forecasts are broken up by vaccine group, and each vaccine group recommendation is specified by a &lt;substanceAdministrationProposal&gt; section                                                                                                                                             |          |                 |                                 |                                                                                                                                                                                                                                                                                                                                                                                                                                            |
| &lt;cdsOutput&gt;&lt;vmrOutput&gt;&lt;patient&gt;&lt;clinicalStatements&gt;&lt;substanceAdministrationProposals&gt;&lt;substanceAdministrationProposal&gt; Repeated for each vaccine group recommendation.                                                                                                                                                                                                                                                                                      |          |                 |                                 |                                                                                                                                                                                                                                                                                                                                                                                                                                            |
| &lt;templateId root&gt;                                                                                                                                                                                                                                                                                                                                                                                                                                                                         | UUID     | Y               | N/A                             | ICE sets this to “2.16.840.1.113883.3.795.11.9.3.1”                                                                                                                                                                                                                                                                                                                                                                                        |
| &lt;id root&gt;                                                                                                                                                                                                                                                                                                                                                                                                                                                                                 | UUID     | Y               | N/A                             | UUID used to form a unique value across all id elements for the message. Can be combined with id.extension attribute (below) to form uniqueness if desired.                                                                                                                                                                                                                                                                                |
| &lt;id extension&gt;                                                                                                                                                                                                                                                                                                                                                                                                                                                                            | String   | N               | N/A                             | Character string that when appended to the id.root attribute forms a unique value for the message. If id.root is unique on its own, this attribute is not required.                                                                                                                                                                                                                                                                        |
| &lt;substanceAdministrationGeneralPurpose code&gt;                                                                                                                                                                                                                                                                                                                                                                                                                                              | String   | Y               | N/A                             | ICE sets this to “384810002”                                                                                                                                                                                                                                                                                                                                                                                                               |
| &lt;substanceAdministrationGeneralPurpose codeSystem&gt;                                                                                                                                                                                                                                                                                                                                                                                                                                        | UUID     | Y               | N/A                             | Set to “2.16.840.1.113883.6.5”                                                                                                                                                                                                                                                                                                                                                                                                             |
| &lt;proposedAdministrationTimeInterval low&gt;                                                                                                                                                                                                                                                                                                                                                                                                                                                  | TS       | N               | N/A                             | If a vaccine is due to be administered on a particular date, this element attribute is included in the output and represents the recommended date. ICE sets the date in the YYYYMMDD format. Implementations should always obtain the recommended date from this attribute, and not the “high” attribute (specified below).                                                                                                                |
| &lt;proposedAdministrationTimeInterval high&gt;                                                                                                                                                                                                                                                                                                                                                                                                                                                 | TS       | N               | N/A                             | When `ice.output-earliest-and-overdue-dates` is `true`, this value represents the overdue date, when one is available. When the setting is `false`, ICE sets this value to the recommended date for backward compatibility. Read the recommended date from `proposedAdministrationTimeInterval low`. Dates use the `YYYYMMDD` format. See [Output Configuration](../configuration/output-configuration.md#earliest-due-and-overdue-dates). |
| &lt;validAdministrationTimeInterval low&gt;                                                                                                                                                                                                                                                                                                                                                                                                                                                     | TS       | N               | N/A                             | When `ice.output-earliest-and-overdue-dates` is `true`, this value represents the earliest date on which the vaccine can be administered and still be considered valid, when that date is available. Dates use the `YYYYMMDD` format. See [Output Configuration](../configuration/output-configuration.md#earliest-due-and-overdue-dates).                                                                                                 |
| &lt;cdsOutput&gt;&lt;vmrOutput&gt;&lt;patient&gt;&lt;clinicalStatements&gt;&lt;substanceAdministrationProposals&gt;&lt;substanceAdministrationProposal&gt;&lt;substance&gt; Continuation of the vaccine forecast within its ancestor &lt;substanceAdministrationProposal&gt;. This element is not repeatable.                                                                                                                                                                                   |          |                 |                                 |                                                                                                                                                                                                                                                                                                                                                                                                                                            |
| &lt;id root&gt;                                                                                                                                                                                                                                                                                                                                                                                                                                                                                 | UUID     | Y               | N/A                             | UUID used to form a unique value across all id elements for the message. Can be combined with id.extension attribute (below) to form uniqueness if desired.                                                                                                                                                                                                                                                                                |
| &lt;id extension&gt;                                                                                                                                                                                                                                                                                                                                                                                                                                                                            | String   | N               | N/A                             | Character string that when appended to the id.root attribute forms a unique value for the message. If id.root is unique on its own, this attribute is not required.                                                                                                                                                                                                                                                                        |
| &lt;substanceCode code&gt;                                                                                                                                                                                                                                                                                                                                                                                                                                                                      | String   | Y               | N/A                             | Vaccine or vaccine group code being recommended. If a specific vaccine is recommended, ICE will populate this with a CVX code. More commonly, this attribute will be populated with the vaccine group.                                                                                                                                                                                                                                     |
| &lt;substanceCode codeSystem&gt;                                                                                                                                                                                                                                                                                                                                                                                                                                                                | UUID     | Y               | N/A                             | The codeSystem representing the vaccine group for which this recommendation is being made. Currently, ICE sets this to “2.16.840.1.113883.3.795.12.100.1” if a vaccine group; “2.16.840.1.113883.12.292” if a vaccine. Note that the calling application must also look at the nested &lt;relatedClinicalStatement&gt; to get all of the parameters for the forecast.                                                                      |
| &lt;substanceCode displayName&gt;                                                                                                                                                                                                                                                                                                                                                                                                                                                               | String   | N               | N/A                             | Display name corresponding with the above CVX or vaccine group code. In the future, functionality may be added to ICE to support client-customizable display names for use by the client.                                                                                                                                                                                                                                                  |
| &lt;substanceCode originalText&gt;                                                                                                                                                                                                                                                                                                                                                                                                                                                              | String   | N               | N/A                             | Original text corresponding with the above CVX or vaccine group code. In the future, functionality may be added to ICE to support client-customizable display names for use by the client.                                                                                                                                                                                                                                                 |
| &lt;cdsOutput&gt;&lt;vmrOutput&gt;&lt;patient&gt;&lt;clinicalStatements&gt;&lt;substanceAdministrationProposals&gt;&lt;substanceAdministrationProposal&gt;&lt;relatedClinicalStatement&gt; This element is a continuation of the vaccine forecast within its ancestor &lt;substanceAdministrationProposal&gt; and contains the forecast                                                                                                                                                         |          |                 |                                 |                                                                                                                                                                                                                                                                                                                                                                                                                                            |
| &lt;targetRelationshipToSource code&gt;                                                                                                                                                                                                                                                                                                                                                                                                                                                         | String   | Y               | N/A                             | ICE always sets this to “RSON”                                                                                                                                                                                                                                                                                                                                                                                                             |
| &lt;targetRelationshipToSource codeSystem&gt;                                                                                                                                                                                                                                                                                                                                                                                                                                                   | UUID     | Y               | N/A                             | ICE always sets this to “2.16.840.1.113883.5.1002”                                                                                                                                                                                                                                                                                                                                                                                         |
| &lt;cdsOutput&gt;&lt;vmrOutput&gt;&lt;patient&gt;&lt;clinicalStatements&gt;&lt;substanceAdministrationProposals&gt;&lt;substanceAdministrationProposal&gt;&lt;relatedClinicalStatement&gt;&lt;observationResult&gt; This element is a continuation of the vaccine forecast within its ancestor &lt;relatedClinicalStatement&gt;. It indicates the vaccine group in question and also indicates the reasons for the recommendation in the nested &lt;observationValue&gt;. It is not repeatable. |          |                 |                                 |                                                                                                                                                                                                                                                                                                                                                                                                                                            |
| &lt;templateId root&gt;                                                                                                                                                                                                                                                                                                                                                                                                                                                                         | UUID     | Y               | N/A                             | ICE always sets this to “2.16.840.1.113883.3.795.11.6.3.1”                                                                                                                                                                                                                                                                                                                                                                                 |
| &lt;id root&gt;                                                                                                                                                                                                                                                                                                                                                                                                                                                                                 | UUID     | Y               | N/A                             | UUID used to form a unique value across all id elements for the message. Can be combined with id.extension attribute (below) to form uniqueness if desired.                                                                                                                                                                                                                                                                                |
| &lt;id extension&gt;                                                                                                                                                                                                                                                                                                                                                                                                                                                                            | String   | N               | N/A                             | Character string that when appended to the id.root attribute forms a unique value for the message. If id.root is unique on its own, this attribute is not required.                                                                                                                                                                                                                                                                        |
| &lt;observationFocus code&gt;                                                                                                                                                                                                                                                                                                                                                                                                                                                                   | String   | Y               | N/A                             | Vaccine group code for which this recommendation is being made.                                                                                                                                                                                                                                                                                                                                                                            |
| &lt;observationFocus codeSystem&gt;                                                                                                                                                                                                                                                                                                                                                                                                                                                             | UUID     | Y               | N/A                             | This codeSystem attribute will be set to “2.16.840.1.113883.3.795.12.100.1”, which indicates the vaccine group for which the recommendation is being made. (e.g. - “Immunization Recommendation Focus (Hep B)”).                                                                                                                                                                                                                           |
| &lt;interpretation code&gt;                                                                                                                                                                                                                                                                                                                                                                                                                                                                     | String   | Y               | N/A                             | Interpretation element is repeatable. The code value specifies how ICE should interpret the nested &lt;observationValue&gt;. Refer to the code table for the below codeSystem for valid values                                                                                                                                                                                                                                             |
| &lt;interpretation codeSystem&gt;                                                                                                                                                                                                                                                                                                                                                                                                                                                               | UUID     | Y               | N/A                             | Interpretation element is repeatable. ICE always set this to “2.16.840.1.113883.3.795.12.100.6”. Note: Until Release 1.9.1, at most one Interpretation element was returned for each SubstanceAdministrationProposal. The Meningococcal B vaccine group, introduced in 1.9.1, may return multiple Interpretation elements for its SubstanceAdministrationProposal.                                                                         |
| &lt;interpretation displayName&gt;                                                                                                                                                                                                                                                                                                                                                                                                                                                              | String   | N               | N/A                             | Interpretation element is repeatable. Display name corresponding with the above interpretation code. In the future, functionality may be added to ICE to support client-customizable display names for use by the client.                                                                                                                                                                                                                  |
| &lt;interpretation originalText&gt;                                                                                                                                                                                                                                                                                                                                                                                                                                                             | String   | N               | N/A                             | Interpretation element is repeatable. Original text name corresponding with the above interpretation code. In the future, functionality may be added to ICE to support client-customizable original-text names for use by the client.                                                                                                                                                                                                      |
| &lt;cdsOutput&gt;&lt;vmrOutput&gt;&lt;patient&gt;&lt;clinicalStatements&gt;&lt;substanceAdministrationProposals&gt;&lt;substanceAdministrationProposal&gt;&lt;relatedClinicalStatement&gt;&lt;observationResult&gt;&lt;observationValue&gt; This element is a continuation of the vaccine forecast within its ancestor &lt;observationResult&gt;. It specifies whether a shot is recommended, not recommended, conditionally recommended, etc. It is not repeatable.                            |          |                 |                                 |                                                                                                                                                                                                                                                                                                                                                                                                                                            |
| &lt;concept code&gt;                                                                                                                                                                                                                                                                                                                                                                                                                                                                            | String   | Y               | N/A                             | Code value specifying the recommendation with respect to the above &lt;observationFocus/&gt;. Refer to the code table for the below codeSystem for valid values.                                                                                                                                                                                                                                                                           |
| &lt;concept codeSystem&gt;                                                                                                                                                                                                                                                                                                                                                                                                                                                                      | UUID     | Y               | N/A                             | Code System used by ICE to interpret the above concept code. ICE sets this to “2.16.840.1.113883.3.795.12.100.5”                                                                                                                                                                                                                                                                                                                           |
| &lt;concept displayName&gt;                                                                                                                                                                                                                                                                                                                                                                                                                                                                     | String   | N               | N/A                             | Display name corresponding with the above observation value code. In the future, functionality may be added to ICE to support client-customizable display names for use by the client.                                                                                                                                                                                                                                                     |
| &lt;concept originalText&gt;                                                                                                                                                                                                                                                                                                                                                                                                                                                                    | String   | N               | N/A                             | Original text corresponding to the above observation value code. In the future, functionality may be added to ICE to support client-customizable original-text names for use by the client.                                                                                                                                                                                                                                                |

# Reference Data

Detailed code tables and other maintained reference data are organized in the
[ICE Code Values index](../reference/_ice-code-values.md).

## Direct contextual-condition observations

Disease immunity may also be supplied as a single IVCI code in `observationFocus`, with its documentation date in
`observationEventTime` and no disease/source `observationValue`. See
[Contextual Conditions](../reference/contextual-conditions.md#direct-vmr-observations) for the XML shape, code systems, and
supported codes `018`–`024`. The existing disease-plus-source form remains supported. Both forms converge on the same combined
concept used by the immunity rules, preserving their dates and evaluation and recommendation reasons.
