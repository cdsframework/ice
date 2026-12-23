# Supported Vaccines

This file contains the current ICE-supported vaccine reference used by the ICE SOAP/vMR API and ICE FHIR API (FHIR R6). It is
maintained separately so accepted CVX codes,
Vaccine Group mappings, notes, and caveats can be updated without revising
the main implementation guidance.

See the [ICE vMR Implementation Guide](../implementation-guides/ICE-vMR-Implementation-Guide.md)
for message structure and integration guidance.

## Vaccines

### CVX - Code System 2.16.840.1.113883.12.292

Below is a list of the CVX codes accepted by this version of ICE. See following tables in this section for mapping of these vaccines
to those accepted by each Vaccine Group. Descriptions and names are the CDC CVX short descriptions that ICE returns as each
vaccine's display.

The vaccine supporting-data endpoint also provides an optional `customName` property for applications that prefer ICE's
curated vaccine labels. This property is not included in evaluation or forecast responses.

| Code Value | Description                                                                                          |
|------------|------------------------------------------------------------------------------------------------------|
| 01         | DTP                                                                                                  |
| 02         | OPV, trivalent                                                                                       |
| 03         | MMR                                                                                                  |
| 04         | M/R                                                                                                  |
| 05         | measles                                                                                              |
| 06         | rubella                                                                                              |
| 07         | mumps                                                                                                |
| 08         | Hep B, adolescent or pediatric                                                                       |
| 09         | Td (adult), 2 Lf tetanus toxoid, preservative free, adsorbed                                         |
| 10         | IPV                                                                                                  |
| 11         | pertussis                                                                                            |
| 15         | influenza, split (incl. purified surface antigen)                                                    |
| 16         | influenza, whole                                                                                     |
| 17         | Hib, unspecified formulation                                                                         |
| 20         | DTaP                                                                                                 |
| 21         | varicella                                                                                            |
| 22         | DTP-Hib                                                                                              |
| 25         | typhoid, oral                                                                                        |
| 28         | DT (pediatric)                                                                                       |
| 31         | Hep A, pediatric, unspecified formulation                                                            |
| 32         | meningococcal MPSV4                                                                                  |
| 33         | pneumococcal polysaccharide PPV23                                                                    |
| 37         | yellow fever live                                                                                    |
| 38         | rubella/mumps                                                                                        |
| 46         | Hib (PRP-D)                                                                                          |
| 47         | Hib (HbOC)                                                                                           |
| 48         | Hib (PRP-T)                                                                                          |
| 49         | Hib (PRP-OMP)                                                                                        |
| 42         | Hep B, adolescent/high risk infant                                                                   |
| 43         | Hep B, adult                                                                                         |
| 44         | Hep B, high-dosage, dialysis or IC                                                                   |
| 45         | Hep B, unspecified formulation                                                                       |
| 50         | DTaP-Hib                                                                                             |
| 51         | Hib-Hep B                                                                                            |
| 52         | Hep A, adult                                                                                         |
| 62         | HPV, quadrivalent                                                                                    |
| 74         | rotavirus, tetravalent                                                                               |
| 75         | Vaccinia (smallpox, monkeypox), live                                                                 |
| 83         | Hep A, ped/adol, 2 dose                                                                              |
| 84         | Hep A, ped/adol, 3 dose                                                                              |
| 85         | Hep A, unspecified formulation                                                                       |
| 88         | influenza, unspecified formulation                                                                   |
| 89         | polio, unspecified formulation                                                                       |
| 94         | MMRV                                                                                                 |
| 100        | pneumococcal conjugate PCV 7                                                                         |
| 101        | typhoid, ViCPs                                                                                       |
| 102        | DTP-Hib-Hep B                                                                                        |
| 104        | Hep A-Hep B                                                                                          |
| 105        | vaccinia (smallpox) diluted                                                                          |
| 106        | DTaP, 5 pertussis antigens                                                                           |
| 107        | DTaP, unspecified formulation                                                                        |
| 108        | meningococcal ACWY, unspecified formulation                                                          |
| 109        | pneumococcal, unspecified formulation                                                                |
| 110        | DTaP-Hep B-IPV                                                                                       |
| 111        | Influenza, live, trivalent, intranasal, PF                                                           |
| 113        | Td (adult), 5 Lf tetanus toxoid, preservative free, adsorbed                                         |
| 114        | meningococcal MCV4P                                                                                  |
| 115        | Tdap                                                                                                 |
| 116        | rotavirus, pentavalent                                                                               |
| 118        | HPV, bivalent                                                                                        |
| 119        | rotavirus, monovalent                                                                                |
| 120        | DTaP-Hib-IPV                                                                                         |
| 121        | zoster live                                                                                          |
| 122        | rotavirus, unspecified formulation                                                                   |
| 125        | Novel Influenza-H1N1-09, nasal                                                                       |
| 126        | Novel influenza-H1N1-09, preservative-free                                                           |
| 127        | Novel influenza-H1N1-09                                                                              |
| 128        | Novel Influenza-H1N1-09, all formulations                                                            |
| 130        | DTaP-IPV                                                                                             |
| 132        | DTaP-IPV-HIB-HEP B, historical                                                                       |
| 133        | Pneumococcal conjugate PCV 13                                                                        |
| 134        | Japanese Encephalitis IM                                                                             |
| 135        | Influenza, high-dose, trivalent, PF                                                                  |
| 136        | Meningococcal MCV4O                                                                                  |
| 137        | HPV, unspecified formulation                                                                         |
| 138        | Td (adult)                                                                                           |
| 139        | Td(adult) unspecified formulation                                                                    |
| 140        | Influenza, split virus, trivalent, PF                                                                |
| 141        | Influenza, split virus, trivalent, preservative                                                      |
| 144        | influenza, seasonal, intradermal, preservative free                                                  |
| 146        | DTaP,IPV,Hib,HepB                                                                                    |
| 147        | meningococcal MCV4, unspecified formulation                                                          |
| 148        | Meningococcal C/Y-HIB PRP                                                                            |
| 149        | Influenza, live, quadrivalent, intranasal                                                            |
| 150        | Influenza, split virus, quadrivalent, PF                                                             |
| 151        | influenza nasal, unspecified formulation                                                             |
| 152        | Pneumococcal Conjugate, unspecified formulation                                                      |
| 153        | Influenza, MDCK, trivalent, PF                                                                       |
| 155        | Influenza, recombinant, trivalent, PF                                                                |
| 158        | Influenza, split virus, quadrivalent, preservative                                                   |
| 161        | Influenza, injectable,quadrivalent, preservative free, pediatric                                     |
| 162        | meningococcal B, recombinant                                                                         |
| 163        | meningococcal B, OMV                                                                                 |
| 164        | meningococcal B, unspecified                                                                         |
| 165        | HPV9                                                                                                 |
| 166        | influenza, intradermal, quadrivalent, preservative free                                              |
| 168        | Influenza, adjuvanted, trivalent, PF                                                                 |
| 170        | DTAP/IPV/HIB - non-US                                                                                |
| 171        | Influenza, MDCK, quadrivalent, PF                                                                    |
| 174        | cholera, live attenuated                                                                             |
| 177        | PCV10                                                                                                |
| 178        | OPV bivalent                                                                                         |
| 179        | OPV ,monovalent, unspecified                                                                         |
| 182        | OPV, Unspecified                                                                                     |
| 183        | Yellow fever vaccine live - alt                                                                      |
| 184        | Yellow fever, unspecified                                                                            |
| 185        | Influenza, recombinant, quadrivalent, PF                                                             |
| 186        | Influenza, MDCK, quadrivalent, preservative                                                          |
| 187        | zoster recombinant                                                                                   |
| 188        | zoster, unspecified formulation                                                                      |
| 189        | HepB-CpG                                                                                             |
| 193        | Hep A-Hep B, pediatric/adolescent                                                                    |
| 194        | Influenza, Southern Hemisphere                                                                       |
| 195        | DT, IPV adsorbed                                                                                     |
| 196        | Td, adsorbed, preservative free, adult use, Lf unspecified                                           |
| 197        | Influenza, high-dose, quadrivalent, PF                                                               |
| 198        | DTP-hepB-Hib Pentavalent Non-US                                                                      |
| 200        | influenza, Southern Hemisphere, pediatric, preservative free                                         |
| 201        | Influenza, Southern Hemisphere, quadrivalent, PF                                                     |
| 202        | influenza, Southern Hemisphere, quadrivalent, with preservative                                      |
| 203        | meningococcal conjugate quadrivalent, MenACWY-TT (MCV4)                                              |
| 205        | Influenza, adjuvanted, quadrivalent, PF                                                              |
| 206        | Vaccinia, smallpox monkeypox vaccine live, PF, SQ or ID injection                                    |
| 207        | COVID-19, mRNA, LNP-S, PF, 100 mcg/0.5mL dose or 50 mcg/0.25mL dose                                  |
| 208        | COVID-19, mRNA, LNP-S, PF, 30 mcg/0.3 mL dose                                                        |
| 210        | COVID-19 vaccine, vector-nr, rS-ChAdOx1, PF, 0.5 mL                                                  |
| 211        | COVID-19, subunit, rS-nanoparticle+Matrix-M1 Adjuvant, PF, 0.5 mL                                    |
| 212        | COVID-19 vaccine, vector-nr, rS-Ad26, PF, 0.5 mL                                                     |
| 213        | SARS-COV-2 (COVID-19) vaccine, UNSPECIFIED                                                           |
| 215        | Pneumococcal conjugate PCV15, polysaccharide CRM197 conjugate, adjuvant, PF                          |
| 216        | Pneumococcal conjugate PCV20, polysaccharide CRM197 conjugate, adjuvant, PF                          |
| 217        | COVID-19, mRNA, LNP-S, PF, 30 mcg/0.3 mL dose, tris-sucrose                                          |
| 218        | COVID-19, mRNA, LNP-S, PF, 10 mcg/0.2 mL dose, tris-sucrose                                          |
| 219        | COVID-19, mRNA, LNP-S, PF, 3 mcg/0.2 mL dose, tris-sucrose                                           |
| 220        | HepB recombinant, 3-antigen, Al(OH)3                                                                 |
| 221        | COVID-19, mRNA, LNP-S, PF, 50 mcg/0.5 mL dose                                                        |
| 227        | COVID-19, mRNA, LNP-S, PF, pediatric 50 mcg/0.5 mL dose                                              |
| 228        | COVID-19, mRNA, LNP-S, PF, pediatric 25 mcg/0.25 mL dose                                             |
| 229        | COVID-19, mRNA, LNP-S, bivalent, PF, 50 mcg/0.5 mL or 25mcg/0.25 mL dose                             |
| 230        | COVID-19, mRNA, LNP-S, bivalent, PF, 10 mcg/0.2 mL                                                   |
| 231        | influenza, Southern Hemisphere, high-dose, quadrivalent                                              |
| 300        | COVID-19, mRNA, LNP-S, bivalent, PF, 30 mcg/0.3 mL dose                                              |
| 301        | COVID-19, mRNA, LNP-S, bivalent, PF, 10 mcg/0.2 mL dose                                              |
| 302        | COVID-19, mRNA, LNP-S, bivalent, PF, 3 mcg/0.2 mL dose                                               |
| 303        | RSV, recombinant, protein subunit RSVpreF, adjuvant reconstituted, 0.5 mL, PF                        |
| 304        | Respiratory syncytial virus (RSV), unspecified                                                       |
| 305        | RSV, bivalent, protein subunit RSVpreF, diluent reconstituted, 0.5 mL, PF                            |
| 306        | RSV, mAb, nirsevimab-alip, 0.5 mL, neonate to 24 months                                              |
| 307        | RSV, mAb, nirsevimab-alip, 1 mL, neonate to 24 months                                                |
| 308        | COVID-19, mRNA, LNP-S, PF, tris-sucrose, 3 mcg/0.3 mL                                                |
| 309        | COVID-19, mRNA, LNP-S, PF, tris-sucrose, 30 mcg/0.3 mL                                               |
| 310        | COVID-19, mRNA, LNP-S, PF, tris-sucrose, 10 mcg/0.3 mL                                               |
| 311        | COVID-19, mRNA, LNP-S, PF, 25 mcg/0.25 mL                                                            |
| 312        | COVID-19, mRNA, LNP-S, PF, 50 mcg/0.5 mL                                                             |
| 313        | COVID-19, subunit, rS-nanoparticle, adjuvanted, PF, 5 mcg/0.5 mL                                     |
| 314        | Respiratory syncytial virus (RSV) vaccine, unspecified                                               |
| 315        | Respiratory syncytial virus (RSV) MAB, unspecified                                                   |
| 316        | Meningococcal polysaccharide (MenACWY-TT conjugate), (MenB), PF                                      |
| 317        | Chikungunya live attenuated vaccine, 0.5 mL, PF                                                      |
| 318        | Anthrax, post-exposure prophylaxis                                                                   |
| 320        | Influenza, MDCK, trivalent, preservative                                                             |
| 324        | Poliovirus, inactivated, fractional-dose (fIPV)                                                      |
| 325        | Vaccinia (smallpox, monkeypox), unspecified                                                          |
| 326        | RSV, mRNA, injectable, PF                                                                            |
| 327        | Pneumococcal conjugate PCV21, polysaccharide CRM197 conjugate, PF                                    |
| 328        | Meningococcal oligosaccharide (MenACWY), (MenB), PF                                                  |
| 331        | Influenza, Southern Hemisphere, trivalent, PF                                                        |
| 332        | RSV, mAb, clesrovimab-cfor, 0.7 mL, neonate and infant, PF                                           |
| 333        | Influenza, live, trivalent, intranasal, self/caregiver admin, PF                                     |
| 334        | COVID-19, mRNA, LNP-S, PF, 10 mcg/0.2 mL                                                             |
| 337        | Influenza, Southern Hemisphere, high-dose, trivalent, PF                                             |
| 338        | Influenza, mRNA, trivalent, PF                                                                       |
| 500        | COVID-19 Non-US Vaccine, UNSPECIFIED                                                                 |
| 501        | COVID-19 IV Non-US Vaccine (QAZCOVID-IN)                                                             |
| 502        | COVID-19 IV Non-US Vaccine (COVAXIN)                                                                 |
| 503        | COVID-19 LAV Non-US Vaccine (COVIVAC)                                                                |
| 504        | COVID-19 VVnr Non-US Vaccine (Sputnik Light)                                                         |
| 505        | COVID-19 VVnr Non-US Vaccine (Sputnik V)                                                             |
| 506        | COVID-19 VVnr Non-US Vaccine (CanSino Biological Inc./Beijing Institute of Biotechnology             |
| 507        | COVID-19 PS Non-US Vaccine (Anhui Zhifei Longcom Biopharm + Inst of Micro, Chinese Acad of Sciences) |
| 508        | COVID-19 PS Non-US Vaccine (Jiangsu Province Centers for Disease Control and Prevention)             |
| 509        | COVID-19 PS Non-US Vaccine (EpiVacCorona)                                                            |
| 510        | COVID-19 IV Non-US Vaccine (BIBP, Sinopharm)                                                         |
| 511        | COVID-19 IV Non-US Vaccine (CoronaVac, Sinovac)                                                      |
| 512        | SARS-COV-2 COVID-19 VLP Non-US Vaccine (Medicago, Covifenz)                                          |
| 513        | SARS-COV-2 COVID-19 PS Non-US Vaccine (Anhui Zhifei Longcom, Zifivax)                                |
| 514        | SARS-COV-2 COVID-19 DNA Non-US Vaccine (Zydus Cadila, ZyCoV-D)                                       |
| 515        | SARS-COV-2 COVID-19 PS Non-US Vaccine (Medigen, MVC-COV1901)                                         |
| 516        | COV-2 COVID-19 Inactivated Non-US Vaccine Product (Minhai Biotechnology Co, KCONVAC)                 |
| 517        | SARS-COV-2 COVID-19 PS Non-US Vaccine (Biological E Limited, Corbevax)                               |
| 518        | COVID-19 Inactivated, Non-US Vaccine (VLA2001, Valneva)                                              |
| 519        | COVID-19 mRNA, bivalent, original/Omicron BA.1, Non-US Vaccine (Spikevax Bivalent), Moderna          |
| 520        | COVID-19 mRNA, bivalent, original/Omicron BA.1, Non-US Vaccine Product, Pfizer-BioNTech              |
| 521        | COVID-19 SP, protein-based, adjuvanted (VidPrevtyn Beta), Sanofi-GSK                                 |

### Vaccines by Vaccine Group

#### Hep A

| CVX Code | Name                                      |
|----------|-------------------------------------------|
| 83       | Hep A, ped/adol, 2 dose                   |
| 84       | Hep A, ped/adol, 3 dose                   |
| 31       | Hep A, pediatric, unspecified formulation |
| 52       | Hep A, adult                              |
| 85       | Hep A, unspecified formulation            |
| 104      | Hep A-Hep B                               |

#### Hep B

| **CVX Code** | **Name**                             |
|--------------|--------------------------------------|
| 08           | Hep B, adolescent or pediatric       |
| 42           | Hep B, adolescent/high risk infant   |
| 45           | Hep B, unspecified formulation       |
| 43           | Hep B, adult                         |
| 44           | Hep B, high-dosage, dialysis or IC   |
| 51           | Hib-Hep B                            |
| 102          | DTP-Hib-Hep B                        |
| 110          | DTaP-Hep B-IPV                       |
| 104          | Hep A-Hep B                          |
| 132          | **DTaP-IPV-HIB-HEP B, historical**   |
| 146          | **DTaP,IPV,Hib,HepB**                |
| 189          | **HepB-CpG**                         |
| 193          | Hep A-Hep B, pediatric/adolescent    |
| 198          | **DTP-hepB-Hib Pentavalent Non-US**  |
| 220          | HepB recombinant, 3-antigen, Al(OH)3 |

#### MMR

| **CVX Code** | **Name**      |
|--------------|---------------|
| 03           | MMR           |
| 05           | measles       |
| 06           | rubella       |
| 07           | mumps         |
| 04           | M/R           |
| 38           | rubella/mumps |
| 94           | MMRV          |

#### Varicella

| **CVX Code** | **Name**  |
|--------------|-----------|
| 21           | varicella |
| 94           | MMRV      |

#### Rotavirus

| **CVX Code** | **Name**                           |
|--------------|------------------------------------|
| 116          | rotavirus, pentavalent             |
| 119          | rotavirus, monovalent              |
| 122          | rotavirus, unspecified formulation |
| 74           | rotavirus, tetravalent             |

#### Hib

| **CVX Code** | **Name**                            |
|--------------|-------------------------------------|
| 46           | Hib (PRP-D)                         |
| 47           | Hib (HbOC)                          |
| 48           | Hib (PRP-T)                         |
| 49           | Hib (PRP-OMP)                       |
| 17           | Hib, unspecified formulation        |
| 50           | DTaP-Hib                            |
| 51           | Hib-Hep B                           |
| 120          | DTaP-Hib-IPV                        |
| 22           | DTP-Hib                             |
| 102          | **DTP-Hib-Hep B**                   |
| 132          | **DTaP-IPV-HIB-HEP B, historical**  |
| 146          | **DTaP,IPV,Hib,HepB**               |
| 148          | **Meningococcal C/Y-HIB PRP**       |
| 170          | **DTAP/IPV/HIB - non-US**           |
| 198          | **DTP-hepB-Hib Pentavalent Non-US** |

#### HPV

| **CVX Code** | **Name**                     |
|--------------|------------------------------|
| 62           | HPV, quadrivalent            |
| 118          | HPV, bivalent                |
| 137          | HPV, unspecified formulation |
| 165          | HPV9                         |

#### Pneumococcal

| **CVX Code** | **Name**                                                                        |
|--------------|---------------------------------------------------------------------------------|
| 100          | **pneumococcal conjugate PCV 7**                                                |
| 133          | **Pneumococcal conjugate PCV 13**                                               |
| 109          | **pneumococcal, unspecified formulation**                                       |
| 152          | **Pneumococcal Conjugate, unspecified formulation**                             |
| 177          | **PCV10**                                                                       |
| 33           | **pneumococcal polysaccharide PPV23**                                           |
| 215          | **Pneumococcal conjugate PCV15, polysaccharide CRM197 conjugate, adjuvant, PF** |
| 216          | **Pneumococcal conjugate PCV20, polysaccharide CRM197 conjugate, adjuvant, PF** |
| 327          | **Pneumococcal conjugate PCV21, polysaccharide CRM197 conjugate, PF**           |

#### Influenza

| **CVX Code** | **Name**                                                         |
|--------------|------------------------------------------------------------------|
| 15           | influenza, split (incl. purified surface antigen)                |
| 16           | influenza, whole                                                 |
| 88           | influenza, unspecified formulation                               |
| 111          | Influenza, live, trivalent, intranasal, PF                       |
| 135          | Influenza, high-dose, trivalent, PF                              |
| 140          | Influenza, split virus, trivalent, PF                            |
| 141          | Influenza, split virus, trivalent, preservative                  |
| 144          | influenza, seasonal, intradermal, preservative free              |
| 149          | Influenza, live, quadrivalent, intranasal                        |
| 150          | Influenza, split virus, quadrivalent, PF                         |
| 151          | influenza nasal, unspecified formulation                         |
| 153          | Influenza, MDCK, trivalent, PF                                   |
| 155          | Influenza, recombinant, trivalent, PF                            |
| 158          | Influenza, split virus, quadrivalent, preservative               |
| 161          | Influenza, injectable,quadrivalent, preservative free, pediatric |
| 166          | influenza, intradermal, quadrivalent, preservative free          |
| 168          | Influenza, adjuvanted, trivalent, PF                             |
| 171          | Influenza, MDCK, quadrivalent, PF                                |
| 185          | Influenza, recombinant, quadrivalent, PF                         |
| 186          | Influenza, MDCK, quadrivalent, preservative                      |
| 194          | Influenza, Southern Hemisphere                                   |
| 197          | Influenza, high-dose, quadrivalent, PF                           |
| 200          | influenza, Southern Hemisphere, pediatric, preservative free     |
| 201          | Influenza, Southern Hemisphere, quadrivalent, PF                 |
| 202          | influenza, Southern Hemisphere, quadrivalent, with preservative  |
| 205          | Influenza, adjuvanted, quadrivalent, PF                          |
| 231          | influenza, Southern Hemisphere, high-dose, quadrivalent          |
| 320          | Influenza, MDCK, trivalent, preservative                         |
| 331          | **Influenza, Southern Hemisphere, trivalent, PF**                |
| 333          | Influenza, live, trivalent, intranasal, self/caregiver admin, PF |
| 337          | Influenza, Southern Hemisphere, high-dose, trivalent, PF         |
| 338          | Influenza, mRNA, trivalent, PF                                   |

#### H1N1

| **CVX Code** | **Name**                                   |
|--------------|--------------------------------------------|
| 125          | Novel Influenza-H1N1-09, nasal             |
| 126          | Novel influenza-H1N1-09, preservative-free |
| 127          | Novel influenza-H1N1-09                    |
| 128          | Novel Influenza-H1N1-09, all formulations  |

#### Meningococcal ACWY

| **CVX Code** | **Name**                                                        |
|--------------|-----------------------------------------------------------------|
| 114          | meningococcal MCV4P                                             |
| 136          | Meningococcal MCV4O                                             |
| 32           | meningococcal MPSV4                                             |
| 108          | meningococcal ACWY, unspecified formulation                     |
| 147          | meningococcal MCV4, unspecified formulation                     |
| 148          | Meningococcal C/Y-HIB PRP                                       |
| 203          | meningococcal conjugate quadrivalent, MenACWY-TT (MCV4)         |
| 316          | Meningococcal polysaccharide (MenACWY-TT conjugate), (MenB), PF |
| 328          | Meningococcal oligosaccharide (MenACWY), (MenB), PF             |

#### Polio

| **CVX Code** | **Name**                                            |
|--------------|-----------------------------------------------------|
| 02           | OPV, trivalent                                      |
| 10           | IPV                                                 |
| 89           | polio, unspecified formulation                      |
| 110          | DTaP-Hep B-IPV                                      |
| 120          | DTaP-Hib-IPV                                        |
| 130          | DTaP-IPV                                            |
| 132          | **DTaP-IPV-HIB-HEP B, historical**                  |
| 146          | **DTaP,IPV,Hib,HepB**                               |
| 170          | **DTAP/IPV/HIB - non-US**                           |
| 178          | **OPV bivalent**                                    |
| 179          | **OPV ,monovalent, unspecified**                    |
| 182          | **OPV, Unspecified**                                |
| 195          | DT, IPV adsorbed                                    |
| 324          | **Poliovirus, inactivated, fractional-dose (fIPV)** |

#### DTP

| **CVX Code** | **Name**                                                     |
|--------------|--------------------------------------------------------------|
| 01           | DTP                                                          |
| 09           | Td (adult), 2 Lf tetanus toxoid, preservative free, adsorbed |
| 20           | DTaP                                                         |
| 22           | **DTP-Hib**                                                  |
| 28           | DT (pediatric)                                               |
| 50           | **DTaP-Hib**                                                 |
| 102          | **DTP-Hib-Hep B**                                            |
| 106          | DTaP, 5 pertussis antigens                                   |
| 107          | DTaP, unspecified formulation                                |
| 110          | **DTaP-Hep B-IPV**                                           |
| 113          | Td (adult), 5 Lf tetanus toxoid, preservative free, adsorbed |
| 115          | Tdap                                                         |
| 120          | **DTaP-Hib-IPV**                                             |
| 130          | **DTaP-IPV**                                                 |
| 132          | **DTaP-IPV-HIB-HEP B, historical**                           |
| 138          | Td (adult)                                                   |
| 139          | Td(adult) unspecified formulation                            |
| 146          | **DTaP,IPV,Hib,HepB**                                        |
| 170          | **DTAP/IPV/HIB - non-US**                                    |
| 195          | DT, IPV adsorbed                                             |
| 196          | Td, adsorbed, preservative free, adult use, Lf unspecified   |
| 198          | **DTP-hepB-Hib Pentavalent Non-US**                          |

#### Zoster

| **CVX Code** | **Name**                        |
|--------------|---------------------------------|
| 121          | zoster live                     |
| 187          | zoster recombinant              |
| 188          | zoster, unspecified formulation |

#### Meningococcal B

| **CVX Code** | **Name**                                                        |
|--------------|-----------------------------------------------------------------|
| 162          | **meningococcal B, recombinant**                                |
| 163          | **meningococcal B, OMV**                                        |
| 316          | Meningococcal polysaccharide (MenACWY-TT conjugate), (MenB), PF |
| 328          | Meningococcal oligosaccharide (MenACWY), (MenB), PF             |

#### COVID-19

| CVX Code | Name                                                                                                     |
|----------|----------------------------------------------------------------------------------------------------------|
| 207      | **COVID-19, mRNA, LNP-S, PF, 100 mcg/0.5mL dose or 50 mcg/0.25mL dose**                                  |
| 208      | **COVID-19, mRNA, LNP-S, PF, 30 mcg/0.3 mL dose**                                                        |
| 210      | **COVID-19 vaccine, vector-nr, rS-ChAdOx1, PF, 0.5 mL**                                                  |
| 211      | **COVID-19, subunit, rS-nanoparticle+Matrix-M1 Adjuvant, PF, 0.5 mL**                                    |
| 212      | **COVID-19 vaccine, vector-nr, rS-Ad26, PF, 0.5 mL**                                                     |
| 213      | **SARS-COV-2 (COVID-19) vaccine, UNSPECIFIED**                                                           |
| 217      | **COVID-19, mRNA, LNP-S, PF, 30 mcg/0.3 mL dose, tris-sucrose**                                          |
| 218      | **COVID-19, mRNA, LNP-S, PF, 10 mcg/0.2 mL dose, tris-sucrose**                                          |
| 219      | **COVID-19, mRNA, LNP-S, PF, 3 mcg/0.2 mL dose, tris-sucrose**                                           |
| 221      | **COVID-19, mRNA, LNP-S, PF, 50 mcg/0.5 mL dose**                                                        |
| 227      | **COVID-19, mRNA, LNP-S, PF, pediatric 50 mcg/0.5 mL dose**                                              |
| 228      | **COVID-19, mRNA, LNP-S, PF, pediatric 25 mcg/0.25 mL dose**                                             |
| 229      | **COVID-19, mRNA, LNP-S, bivalent, PF, 50 mcg/0.5 mL or 25mcg/0.25 mL dose**                             |
| 230      | **COVID-19, mRNA, LNP-S, bivalent, PF, 10 mcg/0.2 mL**                                                   |
| 300      | **COVID-19, mRNA, LNP-S, bivalent, PF, 30 mcg/0.3 mL dose**                                              |
| 301      | **COVID-19, mRNA, LNP-S, bivalent, PF, 10 mcg/0.2 mL dose**                                              |
| 302      | **COVID-19, mRNA, LNP-S, bivalent, PF, 3 mcg/0.2 mL dose**                                               |
| 308      | **COVID-19, mRNA, LNP-S, PF, tris-sucrose, 3 mcg/0.3 mL**                                                |
| 309      | **COVID-19, mRNA, LNP-S, PF, tris-sucrose, 30 mcg/0.3 mL**                                               |
| 310      | **COVID-19, mRNA, LNP-S, PF, tris-sucrose, 10 mcg/0.3 mL**                                               |
| 311      | **COVID-19, mRNA, LNP-S, PF, 25 mcg/0.25 mL**                                                            |
| 312      | **COVID-19, mRNA, LNP-S, PF, 50 mcg/0.5 mL**                                                             |
| 313      | **COVID-19, subunit, rS-nanoparticle, adjuvanted, PF, 5 mcg/0.5 mL**                                     |
| 334      | **COVID-19, mRNA, LNP-S, PF, 10 mcg/0.2 mL**                                                             |
| 500      | **COVID-19 Non-US Vaccine, UNSPECIFIED**                                                                 |
| 501      | **COVID-19 IV Non-US Vaccine (QAZCOVID-IN)**                                                             |
| 502      | **COVID-19 IV Non-US Vaccine (COVAXIN)**                                                                 |
| 503      | **COVID-19 LAV Non-US Vaccine (COVIVAC)**                                                                |
| 504      | **COVID-19 VVnr Non-US Vaccine (Sputnik Light)**                                                         |
| 505      | **COVID-19 VVnr Non-US Vaccine (Sputnik V)**                                                             |
| 506      | **COVID-19 VVnr Non-US Vaccine (CanSino Biological Inc./Beijing Institute of Biotechnology**             |
| 507      | **COVID-19 PS Non-US Vaccine (Anhui Zhifei Longcom Biopharm + Inst of Micro, Chinese Acad of Sciences)** |
| 508      | **COVID-19 PS Non-US Vaccine (Jiangsu Province Centers for Disease Control and Prevention)**             |
| 509      | **COVID-19 PS Non-US Vaccine (EpiVacCorona)**                                                            |
| 510      | **COVID-19 IV Non-US Vaccine (BIBP, Sinopharm)**                                                         |
| 511      | **COVID-19 IV Non-US Vaccine (CoronaVac, Sinovac)**                                                      |
| 512      | **SARS-COV-2 COVID-19 VLP Non-US Vaccine (Medicago, Covifenz)**                                          |
| 513      | **SARS-COV-2 COVID-19 PS Non-US Vaccine (Anhui Zhifei Longcom, Zifivax)**                                |
| 514      | **SARS-COV-2 COVID-19 DNA Non-US Vaccine (Zydus Cadila, ZyCoV-D)**                                       |
| 515      | **SARS-COV-2 COVID-19 PS Non-US Vaccine (Medigen, MVC-COV1901)**                                         |
| 516      | **COV-2 COVID-19 Inactivated Non-US Vaccine Product (Minhai Biotechnology Co, KCONVAC)**                 |
| 517      | **SARS-COV-2 COVID-19 PS Non-US Vaccine (Biological E Limited, Corbevax)**                               |
| 518      | **COVID-19 Inactivated, Non-US Vaccine (VLA2001, Valneva)**                                              |
| 519      | **COVID-19 mRNA, bivalent, original/Omicron BA.1, Non-US Vaccine (Spikevax Bivalent), Moderna**          |
| 520      | **COVID-19 mRNA, bivalent, original/Omicron BA.1, Non-US Vaccine Product, Pfizer-BioNTech**              |
| 521      | **COVID-19 SP, protein-based, adjuvanted (VidPrevtyn Beta), Sanofi-GSK**                                 |

#### Mpox

| **CVX Code** | **Name**                                                              |
|--------------|-----------------------------------------------------------------------|
| 75           | **Vaccinia (smallpox, monkeypox), live**                              |
| 105          | **vaccinia (smallpox) diluted**                                       |
| 206          | **Vaccinia, smallpox monkeypox vaccine live, PF, SQ or ID injection** |
| 325          | **Vaccinia (smallpox, monkeypox), unspecified**                       |

#### RSV

| **CVX Code** | **Name**                                                                          |
|--------------|-----------------------------------------------------------------------------------|
| 303          | **RSV, recombinant, protein subunit RSVpreF, adjuvant reconstituted, 0.5 mL, PF** |
| 304          | **Respiratory syncytial virus (RSV), unspecified**                                |
| 305          | **RSV, bivalent, protein subunit RSVpreF, diluent reconstituted, 0.5 mL, PF**     |
| 306          | **RSV, mAb, nirsevimab-alip, 0.5 mL, neonate to 24 months**                       |
| 307          | **RSV, mAb, nirsevimab-alip, 1 mL, neonate to 24 months**                         |
| 314          | **Respiratory syncytial virus (RSV) vaccine, unspecified**                        |
| 315          | **Respiratory syncytial virus (RSV) MAB, unspecified**                            |
| 326          | **RSV, mRNA, injectable, PF**                                                     |
| 332          | **RSV, mAb, clesrovimab-cfor, 0.7 mL, neonate and infant, PF**                    |

#### Cholera

| **CVX Code** | **Name**                     |
|--------------|------------------------------|
| 174          | **cholera, live attenuated** |

#### Japanese Encephalitis

| **CVX Code** | **Name**                     |
|--------------|------------------------------|
| 134          | **Japanese Encephalitis IM** |

#### Typhoid

| **CVX Code** | **Name**           |
|--------------|--------------------|
| 25           | **typhoid, oral**  |
| 101          | **typhoid, ViCPs** |

#### Yellow Fever

| **CVX Code** | **Name**                            |
|--------------|-------------------------------------|
| 37           | **yellow fever live**               |
| 183          | **Yellow fever vaccine live - alt** |
| 184          | **Yellow fever, unspecified**       |
|              |                                     |
