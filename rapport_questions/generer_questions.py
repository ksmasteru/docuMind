"""Builds the « questions / réponses attendues » PDFs of every report on the rapports platform.

For each form: every question the technician is asked, in the wizard's order (rubrique, page, group),
with the answer expected (type, choices, unit, format, suggested values, what is mandatory). Content
only, no screenshots (plan_rapport_questions.md).

Sources: the JSON files init-server.sh loads, and what the wizard adds on top of them
(my-react-app/src/reportV2.js, expertiseComplet.js, ReportWizard.jsx). Keep SUGGESTIONS, FORMATS and
EXTRA_PART_* in step with those files.

    python3 rapport_questions/generer_questions.py
"""
import json
import re
from pathlib import Path

from reportlab.lib import colors
from reportlab.lib.pagesizes import A4
from reportlab.lib.styles import ParagraphStyle
from reportlab.lib.units import cm
from reportlab.pdfbase import pdfmetrics
from reportlab.pdfbase.ttfonts import TTFont
from reportlab.platypus import CondPageBreak, KeepTogether, PageBreak, Paragraph as _Paragraph, SimpleDocTemplate, Spacer, Table, TableStyle

HERE = Path(__file__).parent
REPO = HERE.parent
OUT_ALL = HERE / "questions_reponses_rapports.pdf"
OUT_EACH = HERE / "par_rapport"
DATE = "27 novembre 2026"

# the reports in the order of the PDF: (file, family)
FORMS = [
    ("rapport_v2_demontage.json", "Expertise (pompe client)"),
    ("rapport_v2_montage.json", "Expertise (pompe client)"),
    ("rapport_v2_complet.json", "Expertise (pompe client)"),
    ("forms/workshop/RASSN-02_rapport_assemblage_pompe.json", "Assemblage (pompe neuve PHOVA)"),
    ("forms/quality/EN-CPE-QU-01_controle_qualite_echantillonnage.json", "Fiche de contrôle qualité"),
    ("forms/quality/EN-PFD-MIC-01_controle_usinage.json", "Fiche de contrôle qualité"),
    ("forms/quality/EN-PFD-MIC-03_controle_ressuage.json", "Fiche de contrôle qualité"),
    ("forms/quality/EN-PFD-MIC-04_certificat_epreuve_hydrostatique.json", "Fiche de contrôle qualité"),
    ("forms/quality/EN-PNC-QU-01_fiche_non_conformite.json", "Fiche qualité (ticket)"),
    ("forms/quality/EN-PNC-QU-02_fiche_reclamation_client.json", "Fiche qualité (ticket)"),
    ("forms/quality/EN-PNC-QU-03_demande_derogation.json", "Fiche qualité (ticket)"),
    ("forms/quality/EN-PNC-QU-04_fiche_reclamation_fournisseur.json", "Fiche qualité (ticket)"),
]

ROLES = {
    "USER": "Technicien", "QUALITY": "Qualité", "MANAGER": "Manager", "SALES": "Commercial",
    "BUSINESS_OPS": "Business ops", "CONTRACT_ADMIN": "Administration des contrats", "PROJECT_LEAD": "Chef de projet",
    "WORKSHOP_LEAD": "Chef d'atelier", "HSE": "HSE", "STOREKEEPER": "Magasinier", "BILLING": "Facturation",
}
ALL_STAFF = len(ROLES)

# expertiseComplet.js SUGGESTIONS: a short field's usual values, by "Rubrique : Champ" (whatever the sub-page)
SUGGESTIONS = {
    "Informations générales : Client": ["OCP S.A"],
    "Informations générales : Adresse client": ["Complexe industriel Jorf Lasfar, El Jadida", "Complexe industriel Safi"],
    "Informations générales : Fabricant": ["PHOVA", "Flowserve", "Sulzer", "KSB", "ITT Goulds", "Weir Minerals (Warman)", "Düchting"],
    "Informations générales : Type": ["PHOVA OTC", "PHOVA OTW", "PHOVA PHB2", "PHOVA PHB3", "PHOVA PHH",
                                      "Sulzer AHLSTAR", "Flowserve HDX", "Flowserve ME", "Goulds AF", "Goulds IC"],
    "Informations générales : Fluide pompé": ["Eau de mer", "Acide phosphorique", "Acide sulfurique", "Pulpe de phosphate",
                                              "Bouillie de gypse", "Eau traitée"],
    "Informations générales : Raison de la demande d'expertise": [
        "Fuite à la garniture", "Vibrations", "Bruit anormal", "Échauffement des roulements",
        "Cavitation", "Baisse de débit", "Arbre bloqué", "Révision préventive"],
    "Garniture mécanique : Fabricant": ["John Crane", "EagleBurgmann", "Flowserve", "AESSEAL", "Sulzer"],
    "Garniture mécanique : Type": ["Simple", "Double", "Cartouche simple", "Cartouche double", "À soufflet"],
    "Garniture mécanique : N° de plan": ["Plan 11", "Plan 13", "Plan 21", "Plan 23", "Plan 32", "Plan 52", "Plan 53A",
                                         "Plan 53B", "Plan 53C", "Plan 54", "Plan 62", "Plan 65"],
}
SUGGESTION_ALIASES = {"Informations générales : Adresse": "Informations générales : Adresse client"}

# reportV2.js FIELD_FORMATS: the example shown in the empty field, and whether the shape is imposed
FORMATS = {
    "Informations générales : N° de commande": ("4000XXXX", "ex. 40001523", False),
    "Informations générales : N° d'opération": ("WO-RO-055xxx", "ex. WO-RO-055214", False),
    "Informations générales : Matricule": ("11xx11xx", "ex. 11251130", False),
    "Informations générales : Type": ("OTC125-43", "ex. OTC150-40", True),
    "Informations générales : Fluide pompé": ("acide 53%", "ex. Acide 29%", False),
    "Informations générales : Repère géographique": ("03XYP03", "ex. 04ABP01", False),
}
FORMAT_ALIASES = {"Informations générales : Matricule équipement": "Informations générales : Matricule"}

SEARCHABLE_GROUP = "Client / dossier"
INSPECTION_RUBRIQUE = "Inspection des pièces"
EXTRA_PART_FINDINGS = ["Bon état", "Dégradé"]
EXTRA_PART_RECOMMENDATIONS = ["Nettoyage et réutilisation", "Réparation et réutilisation", "Remplacement"]

DRAWINGS = {
    "concentricite-arbre": "concentricité de l'arbre",
    "deplacement-axial": "déplacement axial",
    "deplacement-radial": "déplacement radial",
    "perpendicularite": "perpendicularité",
    "perpendicularite-chaise": "perpendicularité arbre / chaise",
    "concentricite-boite": "concentricité de la boîte à garniture",
    "concentricite-chaise": "concentricité arbre / chaise",
    "coupe-pompe": "coupe de la pompe (J, X)",
    "arbre-palier": "arbre et palier (J5 à J8, C1 à C5)",
    "assemblage-arbre-palier": "arbre et palier (J1 à J4, C1 à C5)",
    "jeu-hydraulique": "jeu hydraulique (X, J)",
}

COLUMN_TYPES = {"text": "texte", "number": "nombre", "date": "date", "choice": "choix", "result": "calculé"}

# ---------------------------------------------------------------- styles

BLUE = colors.HexColor("#1A75BC")
NAVY = colors.HexColor("#0F2A49")
INK = colors.HexColor("#1E293B")
MUTED = colors.HexColor("#64748B")
LINE = colors.HexColor("#CBD5E1")
WASH = colors.HexColor("#EEF5FB")
GROUP = colors.HexColor("#F1F5F9")
RED = colors.HexColor("#B91C1C")

FONTS = "/System/Library/Fonts/Supplemental"
pdfmetrics.registerFont(TTFont("Arial", f"{FONTS}/Arial.ttf"))
pdfmetrics.registerFont(TTFont("Arial-Bold", f"{FONTS}/Arial Bold.ttf"))
pdfmetrics.registerFont(TTFont("Arial-Italic", f"{FONTS}/Arial Italic.ttf"))
pdfmetrics.registerFont(TTFont("Arial-BoldItalic", f"{FONTS}/Arial Bold Italic.ttf"))
pdfmetrics.registerFontFamily("Arial", normal="Arial", bold="Arial-Bold", italic="Arial-Italic", boldItalic="Arial-BoldItalic")

PAGE_W, PAGE_H = A4
MARGIN = 1.6 * cm
FRAME_W = PAGE_W - 2 * MARGIN
COLS = [1.25 * cm, 6.3 * cm, FRAME_W - 7.55 * cm]

S = {
    "title": ParagraphStyle("title", fontName="Arial-Bold", fontSize=22, leading=27, textColor=NAVY, spaceAfter=6),
    "subtitle": ParagraphStyle("subtitle", fontName="Arial", fontSize=11.5, leading=16, textColor=MUTED, spaceAfter=14),
    "h1": ParagraphStyle("h1", fontName="Arial-Bold", fontSize=16, leading=20, textColor=NAVY, spaceAfter=4),
    "family": ParagraphStyle("family", fontName="Arial-Bold", fontSize=8.5, leading=11, textColor=BLUE, spaceAfter=2),
    "h2": ParagraphStyle("h2", fontName="Arial-Bold", fontSize=12.5, leading=16, textColor=NAVY, spaceBefore=10, spaceAfter=4),
    "h3": ParagraphStyle("h3", fontName="Arial-Bold", fontSize=10.5, leading=14, textColor=INK, spaceBefore=6, spaceAfter=3),
    "body": ParagraphStyle("body", fontName="Arial", fontSize=9.5, leading=13.5, textColor=INK, spaceAfter=4),
    "bullet": ParagraphStyle("bullet", fontName="Arial", fontSize=9.5, leading=13.5, textColor=INK, leftIndent=12, bulletIndent=2, spaceAfter=2),
    "cell": ParagraphStyle("cell", fontName="Arial", fontSize=8.8, leading=11.8, textColor=INK),
    "cellBold": ParagraphStyle("cellBold", fontName="Arial-Bold", fontSize=8.8, leading=11.8, textColor=INK),
    "cellNum": ParagraphStyle("cellNum", fontName="Arial-Bold", fontSize=8.5, leading=11.8, textColor=MUTED),
    "cellHead": ParagraphStyle("cellHead", fontName="Arial-Bold", fontSize=8.8, leading=11.8, textColor=colors.white),
    "cellGroup": ParagraphStyle("cellGroup", fontName="Arial-BoldItalic", fontSize=8.5, leading=11, textColor=BLUE),
    "note": ParagraphStyle("note", fontName="Arial-Italic", fontSize=8.5, leading=11.5, textColor=MUTED, spaceAfter=4),
}


def esc(text):
    return str(text).replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;")


def Paragraph(text, style, **kw):
    """reportlab's Paragraph, with non-breaking spaces inside « »: a quote never ends a line alone."""
    text = str(text).replace("« ", "«\u00a0").replace(" »", "\u00a0»").replace("+ Ajouter", "+\u00a0Ajouter").replace("+ Autre", "+\u00a0Autre")
    return _Paragraph(text, style, **kw)


def quoted(values):
    # non-breaking spaces: a value never splits from its quotes at the end of a line
    return " · ".join(f"«\u00a0{esc(v)}\u00a0»" for v in values)


# ---------------------------------------------------------------- the forms

def load(path):
    text = re.sub(r"^\s*//.*$", "", (REPO / path).read_text(encoding="utf-8"), flags=re.M)
    form = json.loads(text)
    for position, item in enumerate(form["items"], start=1):
        item["position"] = position
        item["options"] = item.get("options") or {}
    return form


def split_label(label):
    """reportV2.js splitLabel: "Inspection des pièces > Corps de pompe : Photos" → (rubrique, page, field)."""
    at = label.find(" : ")
    head, field = (label, label) if at == -1 else (label[:at], label[at + 3:])
    rubrique, *rest = head.split(" > ")
    return rubrique.strip(), (" > ".join(rest).strip() if rest else None), field.strip()


def rubriques_of(items):
    """[(rubrique, [(page, [items])])] in the form's order, like buildPages."""
    out = []
    for item in items:
        rubrique, page, _ = split_label(item["labelFr"])
        # a rubrique met again later stays where it first appeared (buildPages)
        if not any(r[0] == rubrique for r in out):
            out.append((rubrique, []))
        pages = next(r for r in out if r[0] == rubrique)[1]
        found = next((p for p in pages if p[0] == page), None)
        if found is None:
            found = (page, [])
            pages.append(found)
        found[1].append(item)
    return out


def suggestions_of(item):
    rubrique, _, field = split_label(item["labelFr"])
    key = f"{rubrique} : {field}"
    return item["options"].get("suggestions") or SUGGESTIONS.get(SUGGESTION_ALIASES.get(key, key))


def format_of(item):
    rubrique, _, field = split_label(item["labelFr"])
    key = f"{rubrique} : {field}"
    return FORMATS.get(FORMAT_ALIASES.get(key, key))


def drawing_name(path):
    stem = Path(path).stem
    return DRAWINGS.get(stem, stem.replace("-", " "))


def expected_answer(item):
    """The « Réponse attendue » cell: the answer type in bold, then one line per detail."""
    t, o = item["answerType"], item["options"]
    lines = []
    must = []  # what's mandatory, shown in red

    if o.get("meta") == "equipment":
        must.append("Obligatoire pour envoyer : identifie l'équipement du rapport")
    if o.get("meta") == "inspectionDate":
        must.append("Obligatoire pour envoyer : date du rapport")

    if t == "TEXT":
        lines.append("<b>Texte libre</b>, saisi ou dicté au micro")
        fmt = format_of(item)
        if fmt:
            example, spoken, imposed = fmt
            lines.append(f"Format attendu : <b>{esc(example)}</b> ({esc(spoken)})"
                         + (" — format imposé, remis en forme automatiquement" if imposed else ""))
        sugg = suggestions_of(item)
        if sugg:
            lines.append(f"Valeurs proposées : {quoted(sugg)}")
        if o.get("group") == SEARCHABLE_GROUP:
            lines.append("Liste avec recherche : valeurs proposées + valeurs déjà saisies dans les rapports précédents")
    elif t == "DATE":
        lines.append("<b>Date</b>")
    elif t == "IMAGE":
        most = o.get("maxPhotos", 30)
        lines.append(f"<b>Photos</b> : une ou plusieurs (jusqu'à {most})")
        lines.append("Pour chaque photo : un titre et un commentaire" if o.get("photoComments") else "Pour chaque photo : un titre")
    elif t == "SINGLE_CHOICE":
        lines.append(f"<b>Un seul choix</b> parmi : {quoted(o.get('choices', []))}")
        if o.get("allowOther"):
            lines.append("ou « + Autre » : une valeur saisie librement")
        if o.get("remark"):
            lines.append("Une remarque peut être écrite à côté du choix")
        bad = o.get("nonConforming") or []
        if bad and item.get("critical"):
            must.append(f"Remarque obligatoire si {quoted(bad)}")
            lines.append(f"Point critique : {quoted(bad)} rend le rapport NON CONFORME")
    elif t == "MULTI_CHOICE":
        lines.append(f"<b>Plusieurs choix possibles</b> parmi : {quoted(o.get('choices', []))}")
        if o.get("exclusive"):
            lines.append(f"« {esc(o['exclusive'])} » exclut les autres choix (cocher une anomalie le décoche)")
        if o.get("allowOther"):
            lines.append("« + Autre » : ajouter des valeurs saisies librement")
    elif t == "MEASURE":
        unit = o.get("unit", "")
        lines.append(f"<b>Mesure</b> en {esc(unit) or 'valeur numérique'} : une ou plusieurs prises (ex. 0,08)")
        lines.append("La moyenne des prises est calculée ; la mesure peut être marquée « hors tolérance »")
        if o.get("drawing"):
            lines.append(f"Schéma affiché au technicien : {esc(drawing_name(o['drawing']))}")
    elif t == "PARTS_SUMMARY":
        lines.append("<b>Tableau récapitulatif</b>, une ligne par pièce (« + Ajouter une ligne »)")
        lines.append("Colonnes : Qté · Pièce · Code · Recommandation · Décision client · Remarque")
        lines.append(f"Recommandation : {quoted(o.get('recommendations', []))}")
        lines.append(f"Décision client : {quoted(o.get('decisions', []))}")
        lines.append(f"Remarque : {quoted(o.get('remarks', []))}")
        lines.append("Pré-rempli avec chaque pièce inspectée dont une recommandation a été choisie")
    elif t == "TABLE":
        rows = o.get("rows", 3)
        lines.append(f"<b>Tableau</b> : {rows} lignes vides au départ comme sur la fiche papier, « + Ajouter une ligne » pour plus")
        for c in o.get("columns", []):
            kind = COLUMN_TYPES.get(c.get("type"), c.get("type"))
            detail = f" : {quoted(c['choices'])}" if c.get("choices") else ""
            lines.append(f"• {esc(c['label'])} ({kind}{detail})")
        tol = o.get("tolerance")
        if tol:
            lines.append("Conformité calculée par ligne : valeur sur plan + tol. inf ≤ valeur contrôlée ≤ valeur sur plan + tol. sup "
                         "(tolérances signées, ex. −0,05 / +0,02)")
        if item.get("critical"):
            lines.append("Point critique : une ligne « Non conforme » rend la fiche NON CONFORME")
    elif t == "BON_MAUVAIS":
        lines.append("<b>Bon / Mauvais</b>")
    else:
        lines.append(f"<b>{esc(t)}</b>")

    body = "<br/>".join(lines)
    if must:
        body += "<br/>" + "<br/>".join(f'<font color="{RED.hexval()}"><b>{esc(m)}</b></font>' for m in must)
    return Paragraph(body, S["cell"])


# ---------------------------------------------------------------- the PDF

def question_table(rows, group_rows):
    table = Table(rows, colWidths=COLS, repeatRows=1)
    style = [
        ("BACKGROUND", (0, 0), (-1, 0), NAVY),
        ("VALIGN", (0, 0), (-1, -1), "TOP"),
        ("GRID", (0, 0), (-1, -1), 0.4, LINE),
        ("TOPPADDING", (0, 0), (-1, -1), 4),
        ("BOTTOMPADDING", (0, 0), (-1, -1), 4),
        ("LEFTPADDING", (0, 0), (-1, -1), 5),
        ("RIGHTPADDING", (0, 0), (-1, -1), 5),
    ]
    for r in group_rows:
        style += [("SPAN", (0, r), (-1, r)), ("BACKGROUND", (0, r), (-1, r), GROUP)]
    table.setStyle(TableStyle(style))
    return table


def header_row():
    return [Paragraph("N°", S["cellHead"]), Paragraph("Question posée", S["cellHead"]), Paragraph("Réponse attendue", S["cellHead"])]


def page_block(items):
    rows, group_rows = [header_row()], []
    last_group = object()
    for item in items:
        group = item["options"].get("group")
        if group != last_group and group:
            group_rows.append(len(rows))
            rows.append([Paragraph(esc(group), S["cellGroup"]), "", ""])
        last_group = group
        _, _, field = split_label(item["labelFr"])
        rows.append([
            Paragraph(f"Q{item['position']}", S["cellNum"]),
            Paragraph(esc(field), S["cellBold"]),
            expected_answer(item),
        ])
    return question_table(rows, group_rows)


def extra_part_block():
    rows = [header_row()]
    entries = [
        ("Nom de la pièce", "<b>Texte libre</b><br/>"
         f'<font color="{RED.hexval()}"><b>Obligatoire pour chaque pièce ajoutée</b></font>'),
        ("Photos", "<b>Photos</b> : une ou plusieurs, chacune avec un titre"),
        ("Constats", f"<b>Plusieurs choix possibles</b> parmi : {quoted(EXTRA_PART_FINDINGS)}<br/>« + Autre » : valeurs saisies librement"),
        ("Commentaire", "<b>Texte libre</b>, saisi ou dicté au micro"),
        ("Recommandation", f"<b>Un seul choix</b> parmi : {quoted(EXTRA_PART_RECOMMENDATIONS)}<br/>ou « + Autre » : une valeur saisie librement"),
    ]
    for field, answer in entries:
        rows.append([Paragraph("+", S["cellNum"]), Paragraph(esc(field), S["cellBold"]), Paragraph(answer, S["cell"])])
    return question_table(rows, [])


def roles_text(roles):
    if not roles:
        return None
    if len(set(roles)) >= ALL_STAFF:
        return "Tout le personnel PHOVA"
    return ", ".join(ROLES.get(r, r) for r in roles)


def send_rules(form):
    items = form["items"]
    rules = []
    equipment = next((i for i in items if i["options"].get("meta") == "equipment"), None)
    date = next((i for i in items if i["options"].get("meta") == "inspectionDate"), None)
    if equipment:
        rules.append(f"« {esc(split_label(equipment['labelFr'])[2])} » (Q{equipment['position']}) doit être renseigné.")
    if date:
        rules.append(f"« {esc(split_label(date['labelFr'])[2])} » (Q{date['position']}) doit être renseignée.")
    critical = [i for i in items if i.get("critical") and i["answerType"] == "SINGLE_CHOICE" and i["options"].get("nonConforming")]
    if critical:
        bad = sorted({v for i in critical for v in i["options"]["nonConforming"]})
        rules.append(f"Chaque point critique ({len(critical)} questions) répondu {quoted(bad)} demande une remarque, "
                     "et rend le rapport NON CONFORME.")
    if any(i["answerType"] == "TABLE" and i["options"].get("tolerance") for i in items):
        rules.append("Dans le tableau des cotes, une tolérance inférieure au-dessus de la supérieure bloque l'envoi "
                     "(écrire les tolérances signées : −0,05 / +0,02).")
    if any(split_label(i["labelFr"])[0] == INSPECTION_RUBRIQUE for i in items):
        rules.append("Une pièce ajoutée avec « + Ajouter une pièce » doit avoir un nom.")
    if any(i["answerType"] == "IMAGE" for i in items) or any(split_label(i["labelFr"])[0] == INSPECTION_RUBRIQUE for i in items):
        rules.append("Les photos doivent avoir fini d'être envoyées.")
    rules.append("Toutes les autres questions peuvent rester vides : le rapport garde sa structure.")
    return rules


def form_story(form, family, number):
    story = []
    ref = form.get("paperReference") or ("RASSN-02" if form["title"].startswith("Rapport d'assemblage") else None)
    story.append(Paragraph(esc(f"{number}. {family}"), S["family"]))
    story.append(Paragraph(esc(form["title"]) + (f" — {esc(ref)}" if ref else ""), S["h1"]))

    facts = []
    if form.get("paperReference"):
        facts.append(("Fiche papier", f"{esc(form['paperReference'])}, édition {esc(form.get('paperEdition', '—'))} "
                                      f"du {esc(form.get('paperDate', '—'))}"))
    facts.append(("Rempli par", esc(roles_text(form.get("fillRoles")) or "Technicien")))
    if form.get("readRoles"):
        facts.append(("Consulté aussi par", esc(roles_text(form["readRoles"]))))
    facts.append(("Questions", str(len(form["items"]))))
    facts.append(("Consigne affichée", esc(form.get("instructions", ""))))
    facts_table = Table([[Paragraph(k, S["cellBold"]), Paragraph(v, S["cell"])] for k, v in facts],
                        colWidths=[3.4 * cm, FRAME_W - 3.4 * cm])
    facts_table.setStyle(TableStyle([
        ("BACKGROUND", (0, 0), (0, -1), WASH), ("GRID", (0, 0), (-1, -1), 0.4, LINE), ("VALIGN", (0, 0), (-1, -1), "TOP"),
        ("TOPPADDING", (0, 0), (-1, -1), 4), ("BOTTOMPADDING", (0, 0), (-1, -1), 4),
    ]))
    story += [Spacer(1, 4), facts_table, Spacer(1, 6)]

    for r_index, (rubrique, pages) in enumerate(rubriques_of(form["items"]), start=1):
        count = sum(len(items) for _, items in pages)
        heading = Paragraph(f"{r_index}. {esc(rubrique)} <font size=9 color='{MUTED.hexval()}'>({count} question{"s" if count > 1 else ""})</font>", S["h2"])
        for p_index, (page, items) in enumerate(pages, start=1):
            parts = [heading] if p_index == 1 else []
            if page:
                parts.append(Paragraph(f"{r_index}.{p_index} {esc(page)}", S["h3"]))
            # the headings stay with their table; a table longer than a page still splits across pages
            # short tables stay whole with their headings; a long one starts on this page if 6 cm are left
            if len(items) <= 6:
                story.append(KeepTogether(parts + [page_block(items)]))
            else:
                story += [CondPageBreak(6 * cm), *parts, page_block(items)]
        if rubrique == INSPECTION_RUBRIQUE:
            story.append(KeepTogether([
                Paragraph(f"{r_index}.{len(pages) + 1} « + Ajouter une pièce » (pièce supplémentaire, autant que nécessaire)", S["h3"]),
                Paragraph("Une page de plus par pièce ajoutée, avec ces questions :", S["note"]),
                extra_part_block(),
            ]))

    story.append(KeepTogether([
        Paragraph("Dernière page : envoi du rapport", S["h2"]),
        question_table([header_row(), [Paragraph("+", S["cellNum"]), Paragraph("Remarques générales", S["cellBold"]),
                                       Paragraph("<b>Texte libre</b>, saisi ou dicté au micro ; facultatif", S["cell"])]], []),
        Spacer(1, 6),
        Paragraph("<b>Pour pouvoir envoyer :</b>", S["body"]),
        *[Paragraph(rule, S["bullet"], bulletText="•") for rule in send_rules(form)],
    ]))
    return story


def cover(forms):
    story = [
        Spacer(1, 1.5 * cm),
        Paragraph("Rapports PHOVA : questions posées et réponses attendues", S["title"]),
        Paragraph(f"Plateforme « rapports » — les {len(forms)} rapports en service · {DATE}", S["subtitle"]),
        Paragraph(
            "Ce document reprend, rapport par rapport, chaque question que l'application pose au technicien et la "
            "réponse attendue : type de réponse, choix proposés, unité, format, valeurs suggérées et ce qui est "
            "obligatoire. Les questions sont dans l'ordre de l'application : rubrique, puis page, puis groupe. Il est tiré "
            "directement des définitions des formulaires de l'application, pas de captures d'écran.", S["body"]),
        Spacer(1, 6),
        Paragraph("<b>Comment lire les tableaux</b>", S["body"]),
        Paragraph("<b>N°</b> : numéro de la question dans le rapport (Q1, Q2…) ; « + » : élément ajouté par l'application "
                  "en plus des questions du formulaire.", S["bullet"], bulletText="•"),
        Paragraph("<b>Réponse attendue</b> : le type de réponse en gras, puis les détails ; "
                  f'<font color="{RED.hexval()}"><b>en rouge</b></font> ce qui est obligatoire.', S["bullet"], bulletText="•"),
        Paragraph("Les lignes grisées en italique bleu sont les groupes de questions affichés ensemble à l'écran.",
                  S["bullet"], bulletText="•"),
        Spacer(1, 10),
    ]
    rows = [[Paragraph(h, S["cellHead"]) for h in ("N°", "Rapport", "Famille", "Rempli par", "Nb de questions")]]
    for n, (form, family) in enumerate(forms, start=1):
        ref = form.get("paperReference") or ("RASSN-02" if form["title"].startswith("Rapport d'assemblage") else "")
        rows.append([
            Paragraph(str(n), S["cellNum"]),
            Paragraph(esc(form["title"]) + (f"<br/><font color='{MUTED.hexval()}'>{esc(ref)}</font>" if ref else ""), S["cellBold"]),
            Paragraph(esc(family), S["cell"]),
            Paragraph(esc(roles_text(form.get("fillRoles")) or "Technicien"), S["cell"]),
            Paragraph(str(len(form["items"])), S["cell"]),
        ])
    table = Table(rows, colWidths=[0.9 * cm, 6.6 * cm, 4.2 * cm, FRAME_W - 13.9 * cm, 2.2 * cm], repeatRows=1)
    table.setStyle(TableStyle([
        ("BACKGROUND", (0, 0), (-1, 0), NAVY), ("GRID", (0, 0), (-1, -1), 0.4, LINE), ("VALIGN", (0, 0), (-1, -1), "TOP"),
        ("TOPPADDING", (0, 0), (-1, -1), 4), ("BOTTOMPADDING", (0, 0), (-1, -1), 4),
    ]))
    story.append(table)
    return story


def footer(title):
    def draw(canvas, doc):
        canvas.saveState()
        canvas.setFont("Arial", 7.5)
        canvas.setFillColor(MUTED)
        canvas.drawString(MARGIN, 1.0 * cm, title)
        canvas.drawRightString(PAGE_W - MARGIN, 1.0 * cm, f"Page {doc.page}")
        canvas.restoreState()
    return draw


def build(path, story, title):
    doc = SimpleDocTemplate(str(path), pagesize=A4, leftMargin=MARGIN, rightMargin=MARGIN,
                            topMargin=MARGIN, bottomMargin=1.6 * cm, title=title, author="PHOVA")
    doc.build(story, onFirstPage=footer(title), onLaterPages=footer(title))


def file_name(title):
    plain = title.lower()
    for a, b in (("é", "e"), ("è", "e"), ("ê", "e"), ("à", "a"), ("ç", "c"), ("ô", "o"), ("'", "_")):
        plain = plain.replace(a, b)
    return re.sub(r"[^a-z0-9]+", "_", plain).strip("_")


def main():
    forms = [(load(path), family) for path, family in FORMS]
    title = "Rapports PHOVA — questions et réponses attendues"
    story = cover(forms)
    for n, (form, family) in enumerate(forms, start=1):
        story.append(PageBreak())
        story += form_story(form, family, n)
    build(OUT_ALL, story, title)

    OUT_EACH.mkdir(exist_ok=True)
    for n, (form, family) in enumerate(forms, start=1):
        ref = form.get("paperReference") or ("RASSN-02" if form["title"].startswith("Rapport d'assemblage") else None)
        name = f"{n:02d}_{file_name((ref + ' ' if ref else '') + form['title'])}.pdf"
        build(OUT_EACH / name, form_story(form, family, n), f"{form['title']} — questions et réponses attendues")
    print(f"{OUT_ALL} and {len(forms)} PDFs in {OUT_EACH}")


if __name__ == "__main__":
    main()
