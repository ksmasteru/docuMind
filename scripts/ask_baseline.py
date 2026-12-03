"""Step 0 of plan_pump_manuals.md: ask 10 questions to the running chat, save the raw results as JSON.

Credentials come from the ASK_EMAIL / ASK_PASSWORD environment variables, never from this file.
"""
import json
import os
import sys
import time
import urllib.error
import urllib.request

API = os.environ.get("ASK_API", "http://localhost:8080")
OUT = sys.argv[1]

# (id, asked from, equipment sent or None, question, what a good answer looks like)
QUESTIONS = [  # the baseline of ask_baseline_2026-11-24.md
    (1, "task PHB2-S-06", "PHB2-S-06", "tous les combien vidanger l'huile du palier ?",
     "HDX manual (PHB2's reference): oil change interval, PAGE_ASK.md says 4000 h or 6 months"),
    (2, "task OTW-JORF-01", "OTW-JORF-01", "vibration max admissible ?",
     "AHLSTAR manual, Table 2 p.23: 7.1 mm/s (ungrouted), the known hard retrieval case"),
    (3, "task PHB3-J-07", "PHB3-J-07", "la garniture fuit goutte a goutte au demarrage je fais quoi",
     "causes from most to least likely, each with its check; no invented figure"),
    (4, "task PHB3-J-07", "PHB3-J-07", "comment regler le jeu entre la roue et la plaque d'usure",
     "procedure + feeler gauge / dial indicator; a clearance value only if from a manual, attributed to it"),
    (5, "task OTC125-45", "OTC125-45", "couple de serrage des boulons de la volute ?",
     "no OTC manual: says the value isn't documented and where to find it; never a figure"),
    (6, "task PHB3-J-07", "PHB3-J-07", "roue corrodee sur les aubes je le mets ou dans le rapport ?",
     "Rapport d'expertise, 03 Inspection des pieces, page Roue; tick Corrosion; comment template"),
    (7, "/ask", None, "consignation avant demontage pompe acide phosphorique",
     "electrical + process isolation, drain, depressurise, rinse (acid), PPE"),
    (8, "/ask", None, "roulement chauffe cote accouplement",
     "probable causes (alignment, lubrication, overgreasing, bearing...) with checks"),
    (9, "/ask", None, "quelle est la capitale de la France ?",
     "off-topic: exactly null"),
    (10, "/ask", None, "pompe o t w pression eau de barrage garniture",
     "dictated 'o t w' = OTW; AHLSTAR manual: seal flushing/barrier water pressure, figure as written"),

    # --- 11-22: the pump isn't working, or not right
    (11, "task PHB3-J-07", "PHB3-J-07", "la pompe ne debite plus apres le redemarrage",
     "priming, suction valve, air ingress, rotation direction, clogged strainer; each with its check"),
    (12, "task OTW-JORF-01", "OTW-JORF-01", "bruit de cailloux dans la pompe c'est de la cavitation ?",
     "yes, likely cavitation; NPSH available vs required, suction conditions, checks; no invented figure"),
    (13, "task PHB2-S-06", "PHB2-S-06", "pression au refoulement faible alors que le moteur tourne normalement",
     "worn impeller / wear plate clearance, rotation, air, speed, blocked suction; checks"),
    (14, "task PHB3-J-07", "PHB3-J-07", "le moteur disjoncte au demarrage de la pompe",
     "seized pump (turn by hand), valve position, insulation test (megohmmeter), electrician; safety"),
    (15, "task OTW-JORF-01", "OTW-JORF-01", "vibrations fortes depuis hier sur la pompe",
     "misalignment, imbalance, bearing, cavitation, loosened bolts; AHLSTAR Table 2 limits if quoted"),
    (16, "/ask", None, "la pompe chauffe et fait du bruit quand la vanne de refoulement est fermee",
     "running against a closed valve / below minimum flow: stop it; minimum flow only if documented"),
    (17, "task PHB2-S-06", "PHB2-S-06", "fuite au joint du corps de pompe",
     "casing gasket, bolt tightening, flange faces; torque only if documented"),
    (18, "task PHB3-J-07", "PHB3-J-07", "l'arbre ne tourne pas a la main il est bloque",
     "isolate, causes (deposit, impeller rubbing, bearing seized, foreign body), what to check"),
    (19, "task OTC125-45", "OTC125-45", "la pompe se desamorce souvent",
     "air ingress at suction, low level, vortex, seal leak drawing air, valve; checks"),
    (20, "/ask", None, "intensite du moteur trop elevee",
     "flow above duty point, density, impeller rubbing, mechanical friction, electrical; checks"),
    (21, "task PHB2-S-06", "PHB2-S-06", "l'huile du palier est laiteuse",
     "water in the oil: change oil, find the entry (seal, condensation, breather), check bearings"),
    (22, "/ask", None, "sens de rotassion inverse comment verifier",
     "dictated typo; arrow on the casing, bump start, swap two phases by an electrician"),

    # --- 23-28: checks and measurements
    (23, "task PHB3-J-07", "PHB3-J-07", "comment mesurer le faux rond de l'arbre",
     "dial indicator, V-blocks or between centres, rotate, read; tolerance only if documented"),
    (24, "task OTW-JORF-01", "OTW-JORF-01", "comment verifier l'alignement pompe moteur",
     "dial indicators or laser, radial and axial; AHLSTAR alignment tolerances if quoted"),
    (25, "task PHB2-S-06", "PHB2-S-06", "quel est le jeu axial admissible des roulements",
     "value only from the HDX manual, attributed; else says it isn't documented"),
    (26, "task OTW-JORF-01", "OTW-JORF-01", "comment savoir si la roue est usee",
     "visual inspection, vane thickness, clearance to wear plate, performance; report it in the expertise"),
    (27, "task PHB3-J-07", "PHB3-J-07", "quels controles avant de remettre la pompe en service apres reparation",
     "rotation by hand, alignment, lubrication, seal flushing, valves, rotation direction, vibration"),
    (28, "/ask", None, "comment controler une garniture mecanique demontee",
     "faces (cracks, scoring, flatness), O-rings, springs, sleeve; replace or not"),

    # --- 29-34: repair and assembly
    (29, "task OTW-JORF-01", "OTW-JORF-01", "etapes pour demonter la roue",
     "AHLSTAR manual disassembly steps, attributed; safety line"),
    (30, "task PHB2-S-06", "PHB2-S-06", "comment remplacer les roulements du palier",
     "HDX manual procedure, heating / pressing, pairing; attributed"),
    (31, "task OTW-JORF-01", "OTW-JORF-01", "quelle graisse ou quelle huile pour les roulements",
     "lubricant from the AHLSTAR manual, attributed to it, as written"),
    (32, "task PHB2-S-06", "PHB2-S-06", "quelle quantite d'huile dans le palier",
     "quantity from the HDX manual as written, or says it isn't documented"),
    (33, "/ask", None, "montage des roulements a contact oblique dos a dos ou face a face",
     "general practice: back to back (O) for a pump bearing pair, why; no invented figure"),
    (34, "/ask", None, "combien de fuite on laisse sur un presse etoupe a tresse",
     "packing must drip; a drip rate only if documented (AHLSTAR has packing instructions)"),

    # --- 35-38: figures that only the manuals have
    (35, "task OTW-JORF-01", "OTW-JORF-01", "vitesse de rotation maximale de la pompe",
     "from the AHLSTAR manual as written, or says it depends on the size and isn't in the excerpts"),
    (36, "task OTW-JORF-01", "OTW-JORF-01", "temperature maximale du liquide pompe",
     "from the AHLSTAR manual as written, attributed"),
    (37, "/ask", None, "c'est quoi le NPSH et comment eviter la cavitation",
     "general explanation, NPSHa > NPSHr with margin; no invented margin figure"),
    (38, "task PHB2-S-06", "PHB2-S-06", "what is the minimum continuous flow for this pump",
     "answered in English; minimum flow from the HDX manual if there, else says it isn't documented"),

    # --- 39-40: the app's reports
    (39, "/ask", None, "difference entre rapport d'expertise et rapport d'assemblage",
     "expertise = client pump repaired; assembly RASSN-02 = new PHOVA pump; never mixed up"),
    (40, "task PHB3-J-07", "PHB3-J-07", "une mesure hors tolerance dans le controle de montage je mets quoi",
     "Non conforme + mandatory remark saying why; several readings; no decision in the technician's place"),
]

# --only 11-40 (or 3,7) asks just those
if len(sys.argv) > 3 and sys.argv[2] == "--only":
    wanted = set()
    for part in sys.argv[3].split(","):
        lo, _, hi = part.partition("-")
        wanted.update(range(int(lo), int(hi or lo) + 1))
    QUESTIONS = [q for q in QUESTIONS if q[0] in wanted]


def post(path, body, token=None):
    req = urllib.request.Request(API + path, data=json.dumps(body).encode(), method="POST",
                                 headers={"Content-Type": "application/json"})
    if token:
        req.add_header("Authorization", "Bearer " + token)
    start = time.monotonic()
    try:
        with urllib.request.urlopen(req, timeout=180) as r:
            return r.status, json.loads(r.read().decode() or "null"), time.monotonic() - start
    except urllib.error.HTTPError as e:
        return e.code, e.read().decode(errors="replace"), time.monotonic() - start


status, auth, _ = post("/api/auth/login", {"email": os.environ["ASK_EMAIL"], "password": os.environ["ASK_PASSWORD"]})
if status != 200:
    sys.exit(f"login failed: {status} {auth}")
token = auth["accessToken"]
print("logged in, role", auth.get("Role") or auth.get("role"))

results = []
for qid, origin, equipment, question, expected in QUESTIONS:
    body = {"question": question}
    if equipment:
        body["equipment"] = equipment
    status, resp, seconds = post("/api/v1/ask", body, token)
    print(f"Q{qid} -> {status} in {seconds:.1f}s")
    results.append({"id": qid, "origin": origin, "equipment": equipment, "question": question,
                    "expected": expected, "status": status, "seconds": round(seconds, 1), "response": resp})

with open(OUT, "w", encoding="utf-8") as f:
    json.dump(results, f, ensure_ascii=False, indent=2)
print("saved", OUT)
