# Manuals and the PHOVA pumps they are linked to

Which manual in the documind library is ticked for which PHOVA pump model, and why. State of the local library
on 2026-11-24; the links are made by the admin on « Importer » or « Documents » (see `plan_pump_manuals.md`).

## How to read a link

Every manual below is a **Sulzer** manual, so none of them is PHOVA's own document. Each is ticked as
**« pompe comparable »**: the manual of a similar pump, used as a reference for a PHOVA model.

- It shows in the « Documentation » tab of that model's pump page, labelled « Pompe comparable ».
- The assistant may use it to answer about that model. With part C of the plan, every figure taken from it is
  labelled « pompe comparable » in the answer, because a Sulzer value is not a PHOVA value.
- What a PHOVA model can actually do is in its **spec sheet** (« Fiches techniques »), not in these manuals.

The comparison is based on the PHOVA spec sheets (taken from the PFA report, section 2.4), the PHOVA pump
photos used by the app (`my-react-app/public/`), and each manual's cover page and « 1.3.1 Performance
values » table.

## Summary

| Manual (title in the app) | Sulzer pump | Ticked for | As |
|---|---|---|---|
| AHLSTAR_IOM_ISO_EN | AHLSTAR, process pumps, series 2.15 | **OTW** | pompe comparable |
| AHLSTAR_CC_IOM_ISO_EN | AHLSTAR CC, close-coupled process pumps | **OTW** | pompe comparable |
| MBN_IOM_EN | MBN, multistage ring section pump | **PHB3** | pompe comparable |
| MBN_RO_IOM_EN | MBN RO, multistage ring section pump (reverse osmosis), series 3.26 | **PHB3** | pompe comparable |
| ZPP_IOM_Horizontal_Design_EN | ZPP, double suction pump, horizontal, series 4.10 | **PHB2** | pompe comparable |

Not uploaded: ZPP vertical design and the Sulzer cantilever pumps (see the end).

## AHLSTAR → OTW

- **Manual:** Sulzer AHLSTAR, Process pumps, Series 2.15, installation, operation and maintenance
  instruction (SPP id 200401, N32197/10).
- **Why OTW:** same construction as the OTW in PHOVA's photo:
  - single stage, end suction, discharge on top of the volute, feet under the casing;
  - its own bearing housing with oil-bath bearings (the OTW photo shows a constant-level oiler);
  - a support foot under the bearing housing, and a free shaft end for a coupling to the motor.
- **Why not another model:**
  - OTC and OTS sit on a bearing pedestal, OTS with a bolted split slurry casing;
  - PHH is centreline-mounted (API 610);
  - PHB2 and PHB3 are between-bearings pumps.
- **Applies to the OTW:** casing, impeller, wear parts, shaft seal, bearings and lubrication, alignment,
  start-up, troubleshooting.
- **Does not apply:** AHLSTAR's own figures (sizes, clearances, torques, limits) are not the OTW's. The OTW's
  limits are on its spec sheet: up to 1250 m³/h, 160 m, 25 bar, 200 °C.
- This is the main reference for the OTW. It also matches the earlier pairing in the chat code (AHLSTAR ↔ OTW).

## AHLSTAR CC → OTW

- **Manual:** Sulzer AHLSTAR CC, Process pumps (« CC »: close-coupled).
- **Why OTW:** same hydraulic end as the AHLSTAR above: single stage, end suction, top discharge, feet under
  the casing, mechanical seal.
  - Its « Intended use » table (Table 1) names no liquid: the liquid and the duty come from each pump's
    product specification and nameplate. So the match is made on the type of pump.
  - Among PHOVA's models, the OTW (water pump: water treatment, seawater, desalination) fits a clean-liquid
    process pump best.
- **Why not another model:**
  - OTC (chemicals, abrasive and corrosive) fits the « chemicals, solids » wording of Table 1 only in part,
    on a heavier pedestal-mounted design. Its closer reference is Durco Mark 3.
  - PHH is called a « pompe de process », but it is an API 610 centreline-mounted pump for up to 50 bar and
    450 °C.
  - OTS is a slurry pump; PHB2 and PHB3 are between-bearings pumps.
- **Applies to the OTW:** casing, impeller, wear parts, mechanical seal, start-up, troubleshooting.
- **Does not apply:** the CC has no bearing housing and no coupling (the impeller sits on the motor's shaft
  end). Its bearing, lubrication and coupling-alignment sections do not describe the OTW: use the standard
  AHLSTAR manual for those.

## MBN → PHB3

- **Manual:** Sulzer Type MBN, multistage ring section pump (SPP id 200213, N31060/10); sizes MBN25, MBN40,
  MBN50, MBN80, MBN100, MBN150.
- **Why PHB3:** the PHB3 is PHOVA's only multistage pump. Both are high-pressure multistage pumps.

  | | Sulzer MBN | PHOVA PHB3 |
  |---|---|---|
  | Construction | ring section (stacked stages, tie bolts) | axially split, double volute, opposed impellers (API 610 BB3) |
  | Flow | 5.5 – 650 m³/h | up to 1250 m³/h (50 Hz), 1500 m³/h (60 Hz) |
  | Head | 80 – 900 m | up to 1550 m (50 Hz), 2200 m (60 Hz) |
  | Pressure | 10 MPa (100 bar) | up to 255 bar |
  | Temperature | max. 180 °C | up to 205 °C |

- **Applies to the PHB3:** the general principles of a high-pressure multistage pump: minimum flow, start-up,
  venting, running against a closed valve, mechanical seals, bearings, much of the troubleshooting.
- **Does not apply:**
  - disassembly and reassembly: the MBN is taken apart stage by stage, while the PHB3's upper casing half
    lifts off;
  - axial thrust balancing: the MBN uses a balance drum or disc, the PHB3 its opposed impellers;
  - the MBN's tie-bolt torques and stage clearances.
- The MBN covers the lower part of the PHB3's range.

## MBN RO → PHB3

- **Manual:** Sulzer Type MBN RO, multistage ring section pump, Series 3.26 (SPP id 190325, N33016/2); sizes
  MBN RO 150 and MBN RO 200.
- **Why PHB3:** same reasons as the MBN, and the use matches too. « RO » is reverse osmosis, and the PHOVA
  report says of the PHB3: « Elle équipe les unités de dessalement, l'osmose inverse et l'exhaure minière ».

  | | Sulzer MBN RO | PHOVA PHB3 |
  |---|---|---|
  | Flow | 200 – 1300 m³/h | up to 1250 m³/h (50 Hz), 1500 m³/h (60 Hz) |
  | Head | 300 – 800 m | up to 1550 m (50 Hz) |
  | Pressure | 10 MPa (100 bar) | up to 255 bar |
  | Temperature | max. 70 °C | up to 205 °C |

- **Applies / does not apply:** as for the MBN, since the construction differs the same way (ring section
  against axially split).
- Its temperature limit (70 °C) belongs to cold reverse-osmosis duty, and is not a PHB3 limit.
- **Why not the OTW:** it also lists desalination, but it is single stage with heads up to 160 m, far below
  300 – 800 m.

## ZPP (horizontal) → PHB2

- **Manual:** Sulzer Type ZPP, double suction pumps, horizontal design, Series 4.10 (SPP id 150508,
  N31066/4).
- **Why PHB2:** the PHB2 is PHOVA's only double-suction pump. Both are single stage, double suction (the
  double-entry impeller balances axial thrust), with a bearing at each end.

  | | Sulzer ZPP | PHOVA PHB2 |
  |---|---|---|
  | Casing | axially split (the upper half lifts off) | « corps radialement fendu » (radially split, API 610 BB2): the rotor comes out without touching the piping |
  | Flow | 100 – 6000 l/s (360 – 21 600 m³/h) | up to 1000 m³/h (2 pôles), 2000 m³/h (4 pôles) |
  | Head | 15 – 180 m | up to 400 m (2 pôles), 200 m (4 pôles) |
  | Pressure | 0.8 – 1.6 MPa (2 MPa for ZPP33-300) | up to 100 bar |
  | Temperature | −20 to +120 °C | up to 450 °C |

- **Applies to the PHB2:** the double-suction principle, bearings at both ends, alignment, start-up, venting,
  minimum flow, much of the troubleshooting.
- **Does not apply:**
  - disassembly and reassembly (axially split against radially split);
  - the ZPP's pressure and temperature limits: it is a large low-pressure water and pulp pump, while the
    PHB2 is a high-pressure, high-temperature machine;
  - the « stock consistency » (pulp, up to 2 %) sections: the PHOVA report gives no paper-pulp use.
- A looser match than the others. The **Flowserve HDX** (the earlier pairing in the chat code, also a
  radially split BB2) is the closer reference for the PHB2. If it is uploaded, the ZPP stays as a second
  reference.

## Not uploaded

- **ZPP, vertical design** (same performance table as the horizontal ZPP): every PHOVA model is horizontal.
  - Its vertical-only content has no PHOVA equivalent: the frame, a bearing layout that carries the rotor's
    weight, lubrication and alignment of a vertical drive.
  - Ticked PHB2, it would mostly bring that content into PHB2 answers. The horizontal ZPP already covers what
    is useful.
- **Sulzer cantilever pumps** (NKP, NKT, WKP, WKT; SPP id 141001, N04300/7): vertical pumps hanging into a
  sump, with a long overhung shaft and no submerged bearing. PHOVA has no such pump.
  - The closest by duty would be the OTS (slurry), but the machine is too different to call comparable.
  - Uploaded with no model ticked, it would count as general documentation, used for every pump, so it stays
    out.
- If the workshop repairs these pumps for clients, they need a kind of link that does not exist yet:
  « autre pompe (non PHOVA) », used only when the question is about that pump.

## Models still without a manual

| PHOVA | Has | Reference to look for (earlier pairing in the chat code) |
|---|---|---|
| OTC | spec sheet only | Durco Mark 3 (chemical process pump) |
|   | spec sheet only | Weir Minerals Warman AH (slurry pump) |
| PHH | spec sheet only | Flowserve HPX (API 610 centreline-mounted process pump) |
| PHB2 | spec sheet + ZPP | Flowserve HDX (closer than the ZPP) |
| PHB3 | spec sheet + MBN, MBN RO | Flowserve DMX (axially split, like the PHB3) |
| OTW | spec sheet + AHLSTAR, AHLSTAR CC | covered |

`HDX` appears in the app's model list but is not a PHOVA model (it is the Flowserve pump behind the PHB2).
Nothing is ticked for it.
