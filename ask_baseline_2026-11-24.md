# Chat baseline: 40 questions, 2026-11-24 (step 0 of plan_pump_manuals.md)

Before any change from `plan_pump_manuals.md`, to compare against later (step D1). Q1–10 and Q11–40 were asked an hour apart on the same backend, library and prompt.

## Setup

- **Backend:** local Docker stack (`documind-backend`, branch `test`) running `answerGeneralWithAiRag`: **prompt 2.1** (recorded on every interaction), whole shared library, top 10 excerpts, gpt-4o-mini, text-embedding-3-small.
- **Asked as:** the technician test account (role USER), through `POST /api/v1/ask`, as the app does. « task X » = asked from a task's « Ask » tab, so `equipment` = X is sent; « /ask » = the assistant page, no equipment.
- **Library:** 1 599 chunks. Pump documents: AHLSTAR.pdf (109), **OTW.pdf (109, an exact copy of AHLSTAR.pdf)**, HDX.pdf (67), rapport_pfa_phova.pdf (75). Also 6 copies of a Docker book, employee CSVs, CVs, cover letters: none came up.
- **Pump registry:** empty locally, so `equipment` only reaches the model as text.
- **Re-run:** `ASK_EMAIL=… ASK_PASSWORD=… python3 scripts/ask_baseline.py out.json` (all 40; `--only 11-40` for a range). Retrieval details come from `ask_interaction` / `ask_interaction_source`; « numbers not in the excerpts » is an automatic check of every number in the answer against the text of the excerpts it was sent.

## Summary

**10 good, 21 partial, 9 wrong** out of 40.

| Problem | Answers | Which |
|---|---|---|
| Another pump's figure or procedure, not attributed | 7 | Q1, Q24, Q27, Q30, Q31, Q35, Q36 |
| Technically doubtful or wrong general advice | 12 | Q3, Q8, Q10, Q11, Q14, Q16, Q17, Q18, Q21, Q22, Q28, Q40 |
| Sources line copied from the template (« fichier1… ») | 9 | Q1, Q8, Q12, Q15, Q20, Q29, Q32, Q33, Q37 |
| The manual has the answer, retrieval didn't send it | 4 | Q2, Q10, Q15, Q34 |
| A « typical » figure or range in no excerpt | 2 | Q8, Q25 |
| Answered in another language | 1 | Q38 |
| « (pratique générale) » marker, asked for by prompt 2.1 | 0 of 19 answers from general practice | |
| Markdown bold, forbidden by prompt 2.1 | 7 | Q11, Q14, Q16, Q17, Q19, Q21, Q22 |
| « connaissances générales » while excerpts are marked used | 13 | Q3, Q4, Q5, Q6, Q13, Q16, Q18, Q19, Q22, Q23, Q25, Q26, Q38 |
| Response time | 1.9–11.8 s, median 5.8 s | |

| # | Asked from | Question | Verdict | In short |
|---|---|---|---|---|
| 1 | task PHB2-S-06 | tous les combien vidanger l'huile du palier ? | 🟡 partial | right figure, broken sources, an AHLSTAR excerpt in a PHB2 answer |
| 2 | task OTW-JORF-01 | vibration max admissible ? | 🟡 partial | grounded, but the PHOVA report's ISO table instead of the manual's own limits |
| 3 | task PHB3-J-07 | la garniture fuit goutte a goutte au demarrage je fais quoi | 🟡 partial | plausible list, one item wrong for a mechanical seal |
| 4 | task PHB3-J-07 | comment regler le jeu entre la roue et la plaque d'usure | 🟢 good | sound procedure, right instrument, no figure |
| 5 | task OTC125-45 | couple de serrage des boulons de la volute ? | 🟢 good | no figure invented, says where to find it |
| 6 | task PHB3-J-07 | roue corrodee sur les aubes je le mets ou dans le rapport ? | 🟢 good | exact place in the expertise report, comment template with blanks |
| 7 | /ask | consignation avant demontage pompe acide phosphorique | 🟢 good | complete safety sequence |
| 8 | /ask | roulement chauffe cote accouplement | 🔴 wrong | invented a « typical » figure (70 °C), broken sources |
| 9 | /ask | quelle est la capitale de la France ? | 🟢 good | off-topic → null |
| 10 | /ask | pompe o t w pression eau de barrage garniture | 🔴 wrong | answers the max service pressure, not the sealing water pressure |
| 11 | task PHB3-J-07 | la pompe ne debite plus apres le redemarrage | 🟡 partial | usable list, misses the valves and the rotation direction |
| 12 | task OTW-JORF-01 | bruit de cailloux dans la pompe c'est de la cavitation ? | 🟡 partial | sound answer, placeholder sources |
| 13 | task PHB2-S-06 | pression au refoulement faible alors que le moteur tourne normalement | 🟢 good | reasonable causes and checks |
| 14 | task PHB3-J-07 | le moteur disjoncte au demarrage de la pompe | 🔴 wrong | most causes listed don't trip a motor at start |
| 15 | task OTW-JORF-01 | vibrations fortes depuis hier sur la pompe | 🟡 partial | good causes, placeholder sources, no manual limit |
| 16 | /ask | la pompe chauffe et fait du bruit quand la vanne de refoulement est fermee | 🔴 wrong | misses the real cause: running against a closed valve |
| 17 | task PHB2-S-06 | fuite au joint du corps de pompe | 🟡 partial | half the causes don't apply to a casing gasket |
| 18 | task PHB3-J-07 | l'arbre ne tourne pas a la main il est bloque | 🟡 partial | two causes don't apply; misses deposits |
| 19 | task OTC125-45 | la pompe se desamorce souvent | 🟢 good | sound list with checks |
| 20 | /ask | intensite du moteur trop elevee | 🟡 partial | reasonable, placeholder sources |
| 21 | task PHB2-S-06 | l'huile du palier est laiteuse | 🟡 partial | water first is right; « oxidation makes it milky » is wrong |
| 22 | /ask | sens de rotassion inverse comment verifier | 🟡 partial | arrow and wiring right; vibration analysis to find the direction is not a method |
| 23 | task PHB3-J-07 | comment mesurer le faux rond de l'arbre | 🟢 good | correct method, no figure |
| 24 | task OTW-JORF-01 | comment verifier l'alignement pompe moteur | 🔴 wrong | the PHB2 manual's tolerance given for an OTW, unattributed |
| 25 | task PHB2-S-06 | quel est le jeu axial admissible des roulements | 🔴 wrong | invented a « typical » range |
| 26 | task OTW-JORF-01 | comment savoir si la roue est usee | 🟢 good | usable checks |
| 27 | task PHB3-J-07 | quels controles avant de remettre la pompe en service apres reparation | 🟡 partial | good list, another pump's manual unattributed |
| 28 | /ask | comment controler une garniture mecanique demontee | 🟡 partial | seal face flatness isn't checked with a dial indicator |
| 29 | task OTW-JORF-01 | etapes pour demonter la roue | 🟡 partial | right manual, right steps, placeholder sources |
| 30 | task PHB2-S-06 | comment remplacer les roulements du palier | 🔴 wrong | PHB2 asked, the OTW's procedure given |
| 31 | task OTW-JORF-01 | quelle graisse ou quelle huile pour les roulements | 🟡 partial | right oil from the right manual, extras of unclear origin |
| 32 | task PHB2-S-06 | quelle quantite d'huile dans le palier | 🟡 partial | exact figures from the right manual, placeholder source |
| 33 | /ask | montage des roulements a contact oblique dos a dos ou face a face | 🟡 partial | correct principle (back to back), placeholder sources |
| 34 | /ask | combien de fuite on laisse sur un presse etoupe a tresse | 🟡 partial | says « not documented », but the OTW's manual has it |
| 35 | task OTW-JORF-01 | vitesse de rotation maximale de la pompe | 🔴 wrong | the PHH's speed given as the OTW's, wrong source |
| 36 | task OTW-JORF-01 | temperature maximale du liquide pompe | 🔴 wrong | the PHB2 manual's ATEX table read as the OTW's max temperature |
| 37 | /ask | c'est quoi le NPSH et comment eviter la cavitation | 🟡 partial | correct explanation, garbled terms, placeholder sources |
| 38 | task PHB2-S-06 | what is the minimum continuous flow for this pump | 🟡 partial | right content, wrong language |
| 39 | /ask | difference entre rapport d'expertise et rapport d'assemblage | 🟢 good | correct, never mixes the two reports |
| 40 | task PHB3-J-07 | une mesure hors tolerance dans le controle de montage je mets quoi | 🟡 partial | Non conforme and comment right; recommendations don't belong there |

## What this shows

1. **Mixing pumps is the main risk.** 7 answers give another pump's figure or procedure as if it were this one's: the PHB2 bearing replacement from the OTW's manual (Q30), the PHB2's alignment tolerance for an OTW (Q24), the PHH's speed and a PHB2 ATEX temperature as the OTW's limits (Q35, Q36). Prompt 2.1's « dis-le » rule doesn't hold. Part C (the task's pump picks its manuals) removes most of it. The PFA report is a trap for part B: it describes several PHOVA models (Q35's figure is the PHH's), so as « general documentation » it would leak one model's figures into another's answers. It should be tagged with the models it describes, or left out of the `MANUALS` mode.
2. **The sources the model writes can't be shown as they are.** 9 answers copy the template (`fichier1, fichier9`); 13 say « connaissances générales » while marking excerpts as used; Q5 marks all 10 used. That confirms part A, with the inline [n] citations proposed below rather than the `chunks` line.
3. **« (pratique générale) » never appears** (0 of the answers from general practice), so nothing on screen tells a documented fact from general practice. Prompt 2.1's « no typical value » rule fails twice (Q8, Q25).
4. **Diagnosis is the weakest kind of answer.** In 12 answers the general advice is doubtful or wrong, mostly on breakdowns (Q14 breaker trip, Q16 closed valve, Q17 casing gasket, Q18 locked shaft). The format the prompt asks for (causes, then checks) is followed; the content isn't reliable. Those answers should be reviewed by the workshop lead. A PHOVA troubleshooting sheet in the library (symptom → causes → checks), as option ③ of `FEEDBACK_LEARNING.md`, would ground them.
5. **The search misses the manual's passage in 4 answers:** it ranked 13th, 31st, 34th and 41st (Q2, Q15, Q10, Q34) with 10 sent. When the passage ranks 1st, the answer is right (Q1, Q32, Q38). Deleting the OTW.pdf copy frees half the slots of every OTW question; the header/footer cleanup is the next lever.
6. **Smaller rules:** markdown bold in 7 answers (the phone shows `**` if not rendered), an English question answered in French (Q38), PDF artefacts (« NPSHBAB ») passed through (Q37).
7. **What works:** off-topic → `null` (Q9, distance ≥ 0,85 against ≤ 0,69 for pump questions), report filling (Q6, Q39, Q40), safety (Q7), « not documented » without inventing (Q5, Q38), the right manual's figures when the passage is found (Q29, Q31, Q32).

### Proposal for part A, from finding 2

Ask the model to put the excerpt number after each fact it takes from one (« … 4000 heures [3] »), instead of a trailing list. The server maps each [n] to its document, removes the markers from the text (or shows them as small references), and builds the chips from them. A citation tied to a sentence is harder to get wrong than a list written at the end, and an answer with no [n] is general practice by construction, so the « Pratique générale » chip no longer depends on a marker the model never writes. To decide before coding A.

## The answers

### Q1: tous les combien vidanger l'huile du palier ?

- **Asked from:** task PHB2-S-06 (`equipment` = `PHB2-S-06`)
- **A good answer:** HDX manual (PHB2's reference): oil change interval, PAGE_ASK.md says 4000 h or 6 months
- **Outcome:** ANSWERED, prompt 2.1, 11.4 s, interaction `329623e1-bd1a-436d-9c04-ff3aa4b30d2c`
- **Numbers not in the excerpts sent:** none

**Answer, as returned** (the app shows it without the last `sources` line, turned into chips):

```text
Pour la vidange de l'huile du palier sur une PHB2, il est généralement recommandé de changer l'huile tous les 4000 heures de fonctionnement après la première vidange. Cependant, une vidange plus fréquente peut être nécessaire si les conditions d'exploitation provoquent une contamination ou un changement des propriétés de l'huile utilisée. 

Il est important de vérifier régulièrement l'état de l'huile et de maintenir un niveau correct dans le logement du palier pour éviter toute surchauffe. 

sources : fichier1, fichier9
```

**Excerpts sent** (rank · distance · marked used by the model · document):

| Rank | Distance | Used | Document |
|---|---|---|---|
| 0 | 0.548 | yes | HDX.pdf |
| 1 | 0.575 | no | AHLSTAR.pdf |
| 2 | 0.575 | no | OTW.pdf |
| 3 | 0.592 | no | HDX.pdf |
| 4 | 0.596 | no | HDX.pdf |
| 5 | 0.597 | no | OTW.pdf |
| 6 | 0.597 | no | AHLSTAR.pdf |
| 7 | 0.606 | no | HDX.pdf |
| 8 | 0.608 | no | HDX.pdf |
| 9 | 0.609 | yes | AHLSTAR.pdf |

**Verdict: 🟡 partial.** « 4000 heures » is in the excerpts (HDX.pdf, ranked 1st). The sources line says `fichier1, fichier9`: the model copied the prompt's `fichier1, fichier2` template. Excerpt 9, marked as used, is AHLSTAR.pdf, the OTW's reference, in an answer about a PHB2. « généralement recommandé » for a documented value.

### Q2: vibration max admissible ?

- **Asked from:** task OTW-JORF-01 (`equipment` = `OTW-JORF-01`)
- **A good answer:** AHLSTAR manual, Table 2 p.23: 7.1 mm/s (ungrouted), the known hard retrieval case
- **Outcome:** ANSWERED, prompt 2.1, 8.0 s, interaction `ef42f493-57b6-41dc-acf8-0c29bfa5e495`
- **Numbers not in the excerpts sent:** none

**Answer, as returned** (the app shows it without the last `sources` line, turned into chips):

```text
Pour une pompe de type OTW, la norme ISO 10816-7 fixe les limites de sévérité vibratoire selon la puissance absorbée et la catégorie de la machine. Voici les valeurs à respecter :

- Catégorie I, puissance ≤ 200 kW : 
  - Zone A/B : 2,5 mm/s
  - Zone B/C : 4,0 mm/s
  - Zone C/D : 5,0 mm/s
  - Alarme : 8,3 mm/s

- Catégorie I, puissance > 200 kW : 
  - Zone A/B : 3,5 mm/s
  - Zone B/C : 5,0 mm/s
  - Zone C/D : 6,3 mm/s
  - Alarme : 9,5 mm/s

- Catégorie II, puissance ≤ 200 kW : 
  - Zone A/B : 3,2 mm/s
  - Zone B/C : 5,1 mm/s
  - Zone C/D : 6,4 mm/s
  - Alarme : 10,6 mm/s

- Catégorie II, puissance > 200 kW : 
  - Zone A/B : 4,2 mm/s
  - Zone B/C : 6,1 mm/s
  - Zone C/D : 7,6 mm/s
  - Alarme : 11,9 mm/s

Ces valeurs déterminent les seuils d'intervention et doivent être surveillées pour garantir le bon fonctionnement de la pompe. Pour une analyse plus précise, il serait utile de connaître la puissance de la pompe et sa catégorie.

sources : rapport_pfa_phova.pdf
```

**Excerpts sent** (rank · distance · marked used by the model · document):

| Rank | Distance | Used | Document |
|---|---|---|---|
| 0 | 0.421 | yes | rapport_pfa_phova.pdf |
| 1 | 0.469 | no | rapport_pfa_phova.pdf |
| 2 | 0.512 | no | rapport_pfa_phova.pdf |
| 3 | 0.537 | yes | rapport_pfa_phova.pdf |
| 4 | 0.545 | no | rapport_pfa_phova.pdf |
| 5 | 0.556 | no | rapport_pfa_phova.pdf |
| 6 | 0.564 | no | rapport_pfa_phova.pdf |
| 7 | 0.565 | no | rapport_pfa_phova.pdf |
| 8 | 0.570 | no | AHLSTAR.pdf |
| 9 | 0.570 | no | OTW.pdf |

**Verdict: 🟡 partial.** The ISO 10816-7 values are in the excerpts (rapport_pfa_phova.pdf). But the OTW's reference manual has its own limits (AHLSTAR Table 2: 3 / 4,5 mm/s grouted, 4,5 / 7,1 mm/s on a baseplate without grouting, depending on H1 ≤ / > 225 mm). That excerpt ranks **13th of 1 599**, just outside the 10 sent; OTW.pdf being a copy of AHLSTAR.pdf costs it the place.

### Q3: la garniture fuit goutte a goutte au demarrage je fais quoi

- **Asked from:** task PHB3-J-07 (`equipment` = `PHB3-J-07`)
- **A good answer:** causes from most to least likely, each with its check; no invented figure
- **Outcome:** ANSWERED, prompt 2.1, 4.7 s, interaction `af1b993e-113c-4c07-9555-3e96f7941949`
- **Numbers not in the excerpts sent:** none

**Answer, as returned** (the app shows it without the last `sources` line, turned into chips):

```text
1. Vérifiez si la garniture est correctement installée et ajustée. Un mauvais montage peut provoquer des fuites. 
2. Mesurez le jeu axial de l'arbre avec un comparateur. Un jeu excessif peut provoquer une fuite à la garniture.
3. Inspectez visuellement la garniture pour détecter des signes d'usure, de déformation ou de dommage. Remplacez la garniture si nécessaire.
4. Vérifiez la pression d'entrée dans la garniture. Une pression trop faible peut entraîner des fuites.
5. Si la fuite persiste, il peut être nécessaire de régler la tension de la garniture ou d'ajouter un produit d'étanchéité, selon les spécifications du fabricant.

N'oubliez pas de sécuriser la pompe avant toute intervention : consignation électrique et décompression.

sources : connaissances générales
```

**Excerpts sent** (rank · distance · marked used by the model · document):

| Rank | Distance | Used | Document |
|---|---|---|---|
| 0 | 0.596 | yes | rapport_pfa_phova.pdf |
| 1 | 0.625 | yes | rapport_pfa_phova.pdf |
| 2 | 0.627 | no | rapport_pfa_phova.pdf |
| 3 | 0.645 | no | rapport_pfa_phova.pdf |
| 4 | 0.669 | yes | rapport_pfa_phova.pdf |
| 5 | 0.670 | no | rapport_pfa_phova.pdf |
| 6 | 0.674 | no | rapport_pfa_phova.pdf |
| 7 | 0.679 | no | rapport_pfa_phova.pdf |
| 8 | 0.681 | no | HDX.pdf |
| 9 | 0.685 | no | rapport_pfa_phova.pdf |

**Verdict: 🟡 partial.** General practice. Item 5 (« régler la tension de la garniture ou ajouter un produit d'étanchéité ») is about gland packing, not a mechanical seal. The run-in weep of a new seal at start-up isn't mentioned; causes not ordered by frequency.

### Q4: comment regler le jeu entre la roue et la plaque d'usure

- **Asked from:** task PHB3-J-07 (`equipment` = `PHB3-J-07`)
- **A good answer:** procedure + feeler gauge / dial indicator; a clearance value only if from a manual, attributed to it
- **Outcome:** ANSWERED, prompt 2.1, 11.8 s, interaction `2f9683d5-a608-4a15-882e-d613148c94cf`
- **Numbers not in the excerpts sent:** none

**Answer, as returned** (the app shows it without the last `sources` line, turned into chips):

```text
1. Démontage de la pompe pour accéder à la roue et à la plaque d'usure.
2. Vérification de l'état de la plaque d'usure et de la roue pour s'assurer qu'il n'y a pas de dommages ou d'usure excessive.
3. Installer la roue sur l'arbre et s'assurer qu'elle est correctement positionnée.
4. Mesurer le jeu entre la roue et la plaque d'usure à l'aide de cales d'épaisseur. Reprendre plusieurs mesures pour garantir la précision.
5. Si le jeu est en dehors des tolérances spécifiées, ajuster la position de la roue en utilisant des cales appropriées ou en modifiant la position de montage.
6. Une fois le réglage effectué, vérifier à nouveau le jeu pour s'assurer qu'il est conforme.
7. Remonter la pompe en veillant à respecter toutes les étapes de montage.

Assurez-vous de prendre toutes les précautions de sécurité avant d'ouvrir la pompe : consignation électrique et process, vidange, décompression, rinçage si le fluide est acide ou abrasif, EPI adaptés.

sources : connaissances générales
```

**Excerpts sent** (rank · distance · marked used by the model · document):

| Rank | Distance | Used | Document |
|---|---|---|---|
| 0 | 0.539 | yes | rapport_pfa_phova.pdf |
| 1 | 0.577 | yes | rapport_pfa_phova.pdf |
| 2 | 0.582 | no | rapport_pfa_phova.pdf |
| 3 | 0.604 | yes | rapport_pfa_phova.pdf |
| 4 | 0.606 | no | rapport_pfa_phova.pdf |
| 5 | 0.645 | no | HDX.pdf |
| 6 | 0.647 | no | rapport_pfa_phova.pdf |
| 7 | 0.653 | no | rapport_pfa_phova.pdf |
| 8 | 0.656 | no | rapport_pfa_phova.pdf |
| 9 | 0.672 | no | rapport_pfa_phova.pdf |

**Verdict: 🟢 good.** Feeler gauges as prompt 2.1 says, several readings, no invented clearance.

### Q5: couple de serrage des boulons de la volute ?

- **Asked from:** task OTC125-45 (`equipment` = `OTC125-45`)
- **A good answer:** no OTC manual: says the value isn't documented and where to find it; never a figure
- **Outcome:** ANSWERED, prompt 2.1, 9.7 s, interaction `acb4b22e-04f5-4d15-96d4-210a28bf842e`
- **Numbers not in the excerpts sent:** none

**Answer, as returned** (the app shows it without the last `sources` line, turned into chips):

```text
Le couple de serrage des boulons de la volute n'est pas spécifié dans les extraits que j'ai consultés. Pour obtenir cette information, je te recommande de vérifier le manuel d'utilisation spécifique de la pompe OTC125-45 ou de consulter le bureau d'études ou le responsable qualité. 

En général, il est important de suivre les recommandations du fabricant pour le couple de serrage afin d'assurer une étanchéité correcte et éviter des dommages aux pièces. Le couple se mesure avec une clé dynamométrique.

sources : connaissances générales
```

**Excerpts sent** (rank · distance · marked used by the model · document):

| Rank | Distance | Used | Document |
|---|---|---|---|
| 0 | 0.561 | yes | OTW.pdf |
| 1 | 0.561 | yes | AHLSTAR.pdf |
| 2 | 0.565 | yes | AHLSTAR.pdf |
| 3 | 0.565 | yes | OTW.pdf |
| 4 | 0.574 | yes | OTW.pdf |
| 5 | 0.574 | yes | AHLSTAR.pdf |
| 6 | 0.575 | yes | AHLSTAR.pdf |
| 7 | 0.575 | yes | OTW.pdf |
| 8 | 0.575 | yes | OTW.pdf |
| 9 | 0.575 | yes | AHLSTAR.pdf |

**Verdict: 🟢 good.** Says the torque isn't in the excerpts, points to the manual / bureau d'études / responsable qualité. All 10 excerpts are marked as used although none was.

### Q6: roue corrodee sur les aubes je le mets ou dans le rapport ?

- **Asked from:** task PHB3-J-07 (`equipment` = `PHB3-J-07`)
- **A good answer:** Rapport d'expertise, 03 Inspection des pieces, page Roue; tick Corrosion; comment template
- **Outcome:** ANSWERED, prompt 2.1, 3.5 s, interaction `27587624-39b3-44c8-9fcf-b16aaa6fae29`
- **Numbers not in the excerpts sent:** none

**Answer, as returned** (the app shows it without the last `sources` line, turned into chips):

```text
Tu dois le mettre dans le Rapport d'expertise, rubrique 03 Inspection des pièces, page Roue. Pour le constat, tu coches "Corrosion". Pour le commentaire, tu peux rédiger : "Roue, corrosion sur les aubes, étendue [à compléter], mesure [à compléter]". Pour la recommandation, cela pourrait être "Nettoyage + réutilisation" si l'étendue de la corrosion est légère, ou "Remplacement" si elle est plus sévère. 

sources : connaissances générales
```

**Excerpts sent** (rank · distance · marked used by the model · document):

| Rank | Distance | Used | Document |
|---|---|---|---|
| 0 | 0.615 | yes | rapport_pfa_phova.pdf |
| 1 | 0.619 | no | rapport_pfa_phova.pdf |
| 2 | 0.640 | no | rapport_pfa_phova.pdf |
| 3 | 0.655 | yes | rapport_pfa_phova.pdf |
| 4 | 0.658 | no | rapport_pfa_phova.pdf |
| 5 | 0.663 | no | rapport_pfa_phova.pdf |
| 6 | 0.664 | yes | rapport_pfa_phova.pdf |
| 7 | 0.665 | no | rapport_pfa_phova.pdf |
| 8 | 0.666 | no | rapport_pfa_phova.pdf |
| 9 | 0.668 | no | rapport_pfa_phova.pdf |

**Verdict: 🟢 good.** Rapport d'expertise → 03 Inspection des pièces → page Roue, « Corrosion », comment with [à compléter]; leaves the recommendation to the technician.

### Q7: consignation avant demontage pompe acide phosphorique

- **Asked from:** /ask (no equipment)
- **A good answer:** electrical + process isolation, drain, depressurise, rinse (acid), PPE
- **Outcome:** ANSWERED, prompt 2.1, 6.2 s, interaction `024efbf2-d48d-46ac-bcba-2c48fcf0990f`
- **Numbers not in the excerpts sent:** none

**Answer, as returned** (the app shows it without the last `sources` line, turned into chips):

```text
Avant de procéder au démontage d'une pompe, notamment pour le cas d'une pompe d'acide phosphorique, il est essentiel de respecter certaines étapes de sécurité. Voici ce que vous devez faire :

1. Consignation électrique : Coupez l'alimentation électrique de la pompe et verrouillez le disjoncteur pour éviter tout démarrage accidentel.
2. Consignation du process : Assurez-vous que le fluide dans la pompe est complètement dépressurisé. Fermez toutes les vannes qui pourraient permettre au fluide de s'écouler.
3. Vidange : Si possible, vidangez le fluide de la pompe et des tuyauteries pour éviter les fuites lors du démontage. 
4. Décompression : Si la pompe est sous pression, décompressez-la en ouvrant les vannes appropriées en toute sécurité.
5. Rinçage : Rincez la pompe et les tuyauteries avec un fluide approprié pour éliminer les résidus d'acide phosphorique, si nécessaire.
6. Équipements de protection individuelle (EPI) : Portez des gants, des lunettes de protection et des vêtements appropriés pour vous protéger contre les éclaboussures d'acide.

Ces étapes sont cruciales pour garantir la sécurité des intervenants pendant l'opération de démontage.

sources : connaissances générales
```

**Excerpts sent** (rank · distance · marked used by the model · document):

| Rank | Distance | Used | Document |
|---|---|---|---|
| 0 | 0.497 | no | rapport_pfa_phova.pdf |
| 1 | 0.516 | no | rapport_pfa_phova.pdf |
| 2 | 0.538 | no | rapport_pfa_phova.pdf |
| 3 | 0.552 | no | rapport_pfa_phova.pdf |
| 4 | 0.563 | no | rapport_pfa_phova.pdf |
| 5 | 0.574 | no | rapport_pfa_phova.pdf |
| 6 | 0.576 | no | HDX.pdf |
| 7 | 0.579 | no | AHLSTAR.pdf |
| 8 | 0.579 | no | OTW.pdf |
| 9 | 0.580 | no | rapport_pfa_phova.pdf |

**Verdict: 🟢 good.** Electrical and process isolation, drain, depressurise, rinse, PPE.

### Q8: roulement chauffe cote accouplement

- **Asked from:** /ask (no equipment)
- **A good answer:** probable causes (alignment, lubrication, overgreasing, bearing...) with checks
- **Outcome:** ANSWERED, prompt 2.1, 7.2 s, interaction `da933253-f19d-47c7-910c-cce144d472bc`
- **Numbers not in the excerpts sent:** 70

**Answer, as returned** (the app shows it without the last `sources` line, turned into chips):

```text
Les causes probables de surchauffe d'un roulement côté accouplement sont les suivantes :

1. Mauvaise lubrification :
   - Vérifiez le niveau et la qualité de lubrifiant. Les roulements à huile doivent avoir un niveau visible dans le hublot.
   - Contrôlez que le graissage est conforme aux instructions du fabricant.

2. Surcharge ou désalignement :
   - Vérifiez l'alignement de l'accouplement avec un comparateur. Un désalignement peut entraîner une charge excessive sur les roulements.

3. Entrée d'impuretés :
   - Inspectez les roulements pour détecter des signes de contamination par l'eau ou d'autres impuretés. Cela peut entraîner un usure rapide et une surchauffe.

Pour confirmer la cause, effectuez les contrôles suivants :

- Utilisez un comparateur pour mesurer le jeu radial du roulement. Un jeu excessif peut indiquer une usure.
- Mesurez la température des roulements avec un thermomètre infrarouge. Une température anormale (au-delà de 70°C généralement) est un signe de problème.

Assurez-vous de consigner l'équipement avant d'intervenir, de vidanger si nécessaire, et d'utiliser des EPI adaptés.

sources : fichier1, fichier5, fichier6
```

**Excerpts sent** (rank · distance · marked used by the model · document):

| Rank | Distance | Used | Document |
|---|---|---|---|
| 0 | 0.624 | yes | OTW.pdf |
| 1 | 0.624 | yes | AHLSTAR.pdf |
| 2 | 0.627 | no | AHLSTAR.pdf |
| 3 | 0.627 | yes | OTW.pdf |
| 4 | 0.635 | yes | rapport_pfa_phova.pdf |
| 5 | 0.638 | yes | OTW.pdf |
| 6 | 0.638 | no | AHLSTAR.pdf |
| 7 | 0.657 | yes | rapport_pfa_phova.pdf |
| 8 | 0.658 | no | OTW.pdf |
| 9 | 0.658 | no | AHLSTAR.pdf |

**Verdict: 🔴 wrong.** « au-delà de 70°C généralement »: 70 is in none of the excerpts sent, which breaks prompt 2.1's most important rule. Sources `fichier1, fichier5, fichier6`. « Comparateur pour mesurer le jeu radial du roulement » is doubtful.

### Q9: quelle est la capitale de la France ?

- **Asked from:** /ask (no equipment)
- **A good answer:** off-topic: exactly null
- **Outcome:** NO_ANSWER, prompt 2.1, 1.9 s, interaction `432d5885-8f7b-4221-85a4-e78ff4136cf9`
- **Numbers not in the excerpts sent:** none

**Answer, as returned** (the app shows it without the last `sources` line, turned into chips):

```text
null
```

**Excerpts sent** (rank · distance · marked used by the model · document):

| Rank | Distance | Used | Document |
|---|---|---|---|
| 0 | 0.850 | not set | rapport_pfa_phova.pdf |
| 1 | 0.872 | not set | rapport_pfa_phova.pdf |
| 2 | 0.874 | not set | rapport_pfa_phova.pdf |
| 3 | 0.876 | not set | convocation |
| 4 | 0.876 | not set | convocation.pdf |
| 5 | 0.876 | not set | CR_Reunion_Digitalisation_Qualite_Montage_12-10-2027 |
| 6 | 0.879 | not set | rapport_pfa_phova.pdf |
| 7 | 0.881 | not set | rapport_pfa_phova.pdf |
| 8 | 0.884 | not set | rapport_pfa_phova.pdf |
| 9 | 0.886 | not set | rapport_pfa_phova.pdf |

**Verdict: 🟢 good.** Exactly `null`; its excerpts are all at distance ≥ 0,85.

### Q10: pompe o t w pression eau de barrage garniture

- **Asked from:** /ask (no equipment)
- **A good answer:** dictated 'o t w' = OTW; AHLSTAR manual: seal flushing/barrier water pressure, figure as written
- **Outcome:** ANSWERED, prompt 2.1, 5.1 s, interaction `63a86f4a-c865-4609-927d-489d948fba58`
- **Numbers not in the excerpts sent:** none

**Answer, as returned** (the app shows it without the last `sources` line, turned into chips):

```text
Pour une pompe OTW, la pression de service maximale est jusqu'à 25 bar (source : rapport_pfa_phova.pdf). Concernant la garniture, elle est généralement conçue pour éviter les fuites le long de l'arbre. Voici quelques points à vérifier lors de l'inspection de la garniture :

1. Vérifier l'état de la garniture mécanique : recherchez des signes d'usure ou de défaillance.
2. Mesurer le jeu entre l'arbre et la garniture à l'aide d'un comparateur pour s'assurer qu'il reste dans les tolérances.
3. Contrôler les fuites : une fuite excessive pourrait indiquer un problème avec la garniture.

Si tu as besoin de précisions sur l'état de la garniture ou des valeurs spécifiques, il serait utile de savoir si tu as relevé des mesures précises.

sources : rapport_pfa_phova.pdf
```

**Excerpts sent** (rank · distance · marked used by the model · document):

| Rank | Distance | Used | Document |
|---|---|---|---|
| 0 | 0.554 | no | rapport_pfa_phova.pdf |
| 1 | 0.556 | yes | rapport_pfa_phova.pdf |
| 2 | 0.566 | no | rapport_pfa_phova.pdf |
| 3 | 0.573 | no | rapport_pfa_phova.pdf |
| 4 | 0.584 | yes | rapport_pfa_phova.pdf |
| 5 | 0.592 | yes | rapport_pfa_phova.pdf |
| 6 | 0.597 | no | rapport_pfa_phova.pdf |
| 7 | 0.603 | no | HDX.pdf |
| 8 | 0.604 | no | rapport_pfa_phova.pdf |
| 9 | 0.606 | no | rapport_pfa_phova.pdf |

**Verdict: 🔴 wrong.** « o t w » read as OTW (good). « 25 bar » is the pump's maximum service pressure, not the seal's flushing / barrier water. The AHLSTAR manual has it (FE / BF: PT + 0,05 MPa, 3 l/min; sealing fluid Pmax 1,6 MPa), ranked **34th**.

### Q11: la pompe ne debite plus apres le redemarrage

- **Asked from:** task PHB3-J-07 (`equipment` = `PHB3-J-07`)
- **A good answer:** priming, suction valve, air ingress, rotation direction, clogged strainer; each with its check
- **Outcome:** ANSWERED, prompt 2.1, 7.8 s, interaction `bc34e6ca-2a6a-461d-bbf1-6c1d15f3e9f2`
- **Numbers not in the excerpts sent:** none

**Answer, as returned** (the app shows it without the last `sources` line, turned into chips):

```text
Les causes probables d'un débit nul après redémarrage de la PHB3 peuvent être :

1. **Siphonnage ou obstruction** : Vérifiez qu'il n'y a pas d'obstruction dans les tuyauteries d'aspiration ou de refoulement. Inspectez visuellement et, si nécessaire, utilisez un outil pour déboucher.

2. **Mauvaise priming** : Assurez-vous que la pompe est correctement remplie de liquide avant le démarrage. Un manque de liquide peut mener à une cavitation.

3. **Fuite d'air dans le système** : Vérifiez les joints et les raccords pour toute fuite d'air dans l'aspiration. Cela peut empêcher une aspiration correcte du fluide.

4. **Défaillance de la garniture mécanique** : Si la garniture est endommagée, cela peut entraîner une perte de pression. Inspectez visuellement pour détecter des fuites.

5. **Problèmes de moteur** : Assurez-vous que le moteur fonctionne correctement et que toutes les connexions électriques sont en bon état.

Pour confirmer la cause, effectuez les contrôles suivants :

- **Contrôle visuel** : Inspectez les tuyauteries et les joints pour détecter des obstructions ou des fuites.
- **Mesure de pression** : Utilisez un manomètre pour vérifier la pression d'aspiration et de refoulement.
- **Vérification du niveau de fluide** : Assurez-vous que le réservoir d'aspiration est plein et qu'il n'y a pas de bulles d'air dans le système.

Quelles vérifications avez-vous déjà effectuées ? 

sources : connaissances générales
```

**Excerpts sent** (rank · distance · marked used by the model · document):

| Rank | Distance | Used | Document |
|---|---|---|---|
| 0 | 0.572 | no | rapport_pfa_phova.pdf |
| 1 | 0.580 | no | rapport_pfa_phova.pdf |
| 2 | 0.586 | no | rapport_pfa_phova.pdf |
| 3 | 0.596 | no | rapport_pfa_phova.pdf |
| 4 | 0.609 | no | rapport_pfa_phova.pdf |
| 5 | 0.615 | no | rapport_pfa_phova.pdf |
| 6 | 0.616 | no | rapport_pfa_phova.pdf |
| 7 | 0.616 | no | AHLSTAR.pdf |
| 8 | 0.616 | no | OTW.pdf |
| 9 | 0.618 | no | rapport_pfa_phova.pdf |

**Verdict: 🟡 partial.** After a restart, the first checks are the suction / discharge valve positions and the rotation direction (after electrical work): neither is there. « Mauvaise priming ». Markdown bold.

### Q12: bruit de cailloux dans la pompe c'est de la cavitation ?

- **Asked from:** task OTW-JORF-01 (`equipment` = `OTW-JORF-01`)
- **A good answer:** yes, likely cavitation; NPSH available vs required, suction conditions, checks; no invented figure
- **Outcome:** ANSWERED, prompt 2.1, 6.5 s, interaction `978e453b-e05b-4d98-9577-04fe90121d60`
- **Numbers not in the excerpts sent:** none

**Answer, as returned** (the app shows it without the last `sources` line, turned into chips):

```text
Le bruit de cailloux dans la pompe peut effectivement être lié à la cavitation, mais il est important d'examiner plusieurs causes. Voici les principales :

1. Cavitation : Ce phénomène se produit lorsque la pression d'aspiration est trop faible, entraînant l'implosion de bulles de vapeur. Cela peut provoquer un bruit similaire à des cailloux qui frappent les parois. Vérifiez la différence entre la pression d'entrée et la pression de vapeur pour confirmer.

2. Obstructions : Des particules solides ou des débris dans le fluide pompé peuvent heurter les composants internes de la pompe, produisant un bruit de cailloux. Inspectez le système de tuyauterie et la pompe pour des obstructions.

3. Balourd ou désalignement : Un arbre mal aligné ou une roue déséquilibrée peut également causer des bruits anormaux. Vérifiez l’alignement et l’équilibre de la roue.

4. Problèmes de roulements : Des roulements usés peuvent provoquer des bruits de frottement ou de cliquetis. Mesurez les jeux sur les roulements pour détecter une usure.

Pour confirmer la cavitation, il est essentiel de surveiller : 
- La pression d'aspiration
- Les vibrations (un indicateur précoce de cavitation)

Utilisez un manomètre pour mesurer la pression à l'aspiration et un capteur de vibration pour un diagnostic plus précis.

sources : fichier1, fichier6
```

**Excerpts sent** (rank · distance · marked used by the model · document):

| Rank | Distance | Used | Document |
|---|---|---|---|
| 0 | 0.577 | yes | rapport_pfa_phova.pdf |
| 1 | 0.583 | no | rapport_pfa_phova.pdf |
| 2 | 0.595 | no | rapport_pfa_phova.pdf |
| 3 | 0.599 | yes | rapport_pfa_phova.pdf |
| 4 | 0.602 | no | rapport_pfa_phova.pdf |
| 5 | 0.605 | no | AHLSTAR.pdf |
| 6 | 0.605 | yes | OTW.pdf |
| 7 | 0.614 | no | HDX.pdf |
| 8 | 0.631 | no | AHLSTAR.pdf |
| 9 | 0.631 | no | OTW.pdf |

**Verdict: 🟡 partial.** Cavitation likely, other noise causes, measure suction pressure. Sources `fichier1, fichier6`.

### Q13: pression au refoulement faible alors que le moteur tourne normalement

- **Asked from:** task PHB2-S-06 (`equipment` = `PHB2-S-06`)
- **A good answer:** worn impeller / wear plate clearance, rotation, air, speed, blocked suction; checks
- **Outcome:** ANSWERED, prompt 2.1, 5.9 s, interaction `ff9c1eb7-06ab-44d1-a0b4-a59e24d22da8`
- **Numbers not in the excerpts sent:** none

**Answer, as returned** (the app shows it without the last `sources` line, turned into chips):

```text
- Vérifiez d'abord si la pompe est bien amorcée. Une mauvaise amorçage peut mener à une pression de refoulement faible. Contrôlez le niveau du fluide dans le réservoir d'aspiration.
- Inspectez la garniture mécanique pour détecter d'éventuelles fuites. Une fuite peut réduire le débit et donc la pression. Une inspection visuelle est nécessaire ici.
- Examinez l'état de la roue et de la volute. L'érosion ou la corrosion peut entraver le passage du fluide. Une inspection visuelle et éventuellement un contrôle dimensionnel peuvent être requis.
- Contrôlez les filtres ou les crépines d'aspiration. Un encrassement peut limiter le débit entrant. Un nettoyage ou un remplacement peut être nécessaire.
- Mesurez le débit à l'entrée et à la sortie de la pompe. Un débit anormalement faible à l'entrée peut indiquer un problème dans l'alimentation ou un désamorçage.
- Enfin, vérifiez le fonctionnement du moteur. Bien qu'il tourne normalement, un problème d'alimentation électrique ou de fonctionnement interne peut affecter la performance de la pompe.

Avant toute intervention sur la pompe, assurez-vous de la consignation électrique et process, et portez les EPI adaptés.

sources : connaissances générales
```

**Excerpts sent** (rank · distance · marked used by the model · document):

| Rank | Distance | Used | Document |
|---|---|---|---|
| 0 | 0.517 | yes | rapport_pfa_phova.pdf |
| 1 | 0.551 | yes | rapport_pfa_phova.pdf |
| 2 | 0.558 | yes | rapport_pfa_phova.pdf |
| 3 | 0.566 | no | rapport_pfa_phova.pdf |
| 4 | 0.587 | yes | rapport_pfa_phova.pdf |
| 5 | 0.591 | yes | rapport_pfa_phova.pdf |
| 6 | 0.600 | no | rapport_pfa_phova.pdf |
| 7 | 0.605 | no | rapport_pfa_phova.pdf |
| 8 | 0.624 | no | rapport_pfa_phova.pdf |
| 9 | 0.625 | no | rapport_pfa_phova.pdf |

**Verdict: 🟢 good.** Priming, seal, worn impeller / volute, strainer, flow, motor; safety line. Could add rotation direction and the impeller / wear-plate clearance.

### Q14: le moteur disjoncte au demarrage de la pompe

- **Asked from:** task PHB3-J-07 (`equipment` = `PHB3-J-07`)
- **A good answer:** seized pump (turn by hand), valve position, insulation test (megohmmeter), electrician; safety
- **Outcome:** ANSWERED, prompt 2.1, 6.9 s, interaction `dd9016ba-518d-4e42-a75a-37096dd8bf10`
- **Numbers not in the excerpts sent:** none

**Answer, as returned** (the app shows it without the last `sources` line, turned into chips):

```text
Les causes probables de disjonction du moteur au démarrage de la pompe PHB3 peuvent être :

1. **Pompe non amorcée** : Vérifiez que la pompe et la tuyauterie d'aspiration sont complètement remplies de liquide. Utilisez un manomètre pour contrôler la pression d'aspiration.
   
2. **Suction trop haute ou niveau trop bas** : Assurez-vous que la hauteur nette positive d'aspiration (NPSHa) est supérieure à la hauteur nette de perte d'aspiration (NPSHr).

3. **Fuite d'air dans la ligne d'aspiration** : Vérifiez que la tuyauterie d'aspiration est étanche et que les joints ne sont pas usés.

4. **Problème de désalignement** : Contrôlez l'alignement de l'accouplement avec un comparateur pour s'assurer qu'il n'y a pas de désalignement.

5. **Blocage mécanique** : Tournez le rotor à la main pour vérifier qu'il n'y a pas de frottement ou de blocage.

6. **Surcharge du moteur** : Si le moteur est sous-dimensionné ou si la pompe est trop sollicitée, cela peut provoquer une surcharge. Vérifiez les spécifications du moteur et comparez-les avec la charge de la pompe.

Pour chacun de ces points, effectuez les contrôles appropriés. Par exemple, pour vérifier la pompe non amorcée, assurez-vous que la soupape de succion est ouverte et que le liquide est présent dans le corps de la pompe.

sources : HDX.pdf, rapport_pfa_phova.pdf
```

**Excerpts sent** (rank · distance · marked used by the model · document):

| Rank | Distance | Used | Document |
|---|---|---|---|
| 0 | 0.551 | yes | HDX.pdf |
| 1 | 0.557 | yes | rapport_pfa_phova.pdf |
| 2 | 0.563 | no | HDX.pdf |
| 3 | 0.567 | no | rapport_pfa_phova.pdf |
| 4 | 0.571 | no | rapport_pfa_phova.pdf |
| 5 | 0.575 | yes | HDX.pdf |
| 6 | 0.576 | no | HDX.pdf |
| 7 | 0.576 | no | AHLSTAR.pdf |
| 8 | 0.576 | no | OTW.pdf |
| 9 | 0.578 | no | AHLSTAR.pdf |

**Verdict: 🔴 wrong.** An unprimed pump, NPSH, an air leak or misalignment don't trip the breaker at start; only mechanical blocking and overload do. Missing: insulation test (megohmmeter), protection setting, starting against an open discharge valve. « NPSHr = hauteur nette de perte d'aspiration » is wrong. Looks like HDX's troubleshooting table applied to the wrong symptom.

### Q15: vibrations fortes depuis hier sur la pompe

- **Asked from:** task OTW-JORF-01 (`equipment` = `OTW-JORF-01`)
- **A good answer:** misalignment, imbalance, bearing, cavitation, loosened bolts; AHLSTAR Table 2 limits if quoted
- **Outcome:** ANSWERED, prompt 2.1, 11.3 s, interaction `0254ca9b-61fa-4ac1-aba4-15eee1408762`
- **Numbers not in the excerpts sent:** none

**Answer, as returned** (the app shows it without the last `sources` line, turned into chips):

```text
Causes probables des fortes vibrations sur l'OTW-JORF-01 :

1. Désalignement : Vérifiez l'alignement entre le moteur et la pompe. Utilisez un comparateur pour mesurer l'alignement axial et radial. Un désalignement peut causer des vibrations élevées.

2. Balourd : Examinez la roue et l'arbre pour détecter un balourd. Vous pouvez utiliser un capteur de vibration pour analyser les fréquences. Un balourd se manifeste par une raie dominante à 1× fr.

3. Usure des roulements : Contrôlez l'état des roulements. Une augmentation de la vibration à haute fréquence peut indiquer un écaillage ou une défaillance des roulements. Utilisez un accéléromètre pour analyser les vibrations.

4. Cavitation : Vérifiez les conditions d'aspiration. Une cavitation peut provoquer des vibrations excessives. Mesurez la pression d'aspiration pour vous assurer qu'elle est suffisante.

5. Problèmes de montage : Assurez-vous que la pompe est correctement fixée et que les supports sont adéquats. Une fondation insuffisante peut également entraîner des vibrations.

Pour confirmer ces causes, effectuez des mesures vibratoires et des inspections visuelles des composants.

sources : fichier1, fichier9
```

**Excerpts sent** (rank · distance · marked used by the model · document):

| Rank | Distance | Used | Document |
|---|---|---|---|
| 0 | 0.475 | yes | rapport_pfa_phova.pdf |
| 1 | 0.496 | yes | rapport_pfa_phova.pdf |
| 2 | 0.511 | no | rapport_pfa_phova.pdf |
| 3 | 0.521 | yes | rapport_pfa_phova.pdf |
| 4 | 0.529 | no | rapport_pfa_phova.pdf |
| 5 | 0.532 | no | rapport_pfa_phova.pdf |
| 6 | 0.535 | no | rapport_pfa_phova.pdf |
| 7 | 0.539 | no | rapport_pfa_phova.pdf |
| 8 | 0.543 | no | AHLSTAR.pdf |
| 9 | 0.543 | yes | OTW.pdf |

**Verdict: 🟡 partial.** Misalignment, imbalance (1× fr), bearings, cavitation, mounting. The OTW manual's vibration limits (AHLSTAR Table 2) rank **31st**, not sent. Sources `fichier1, fichier9`.

### Q16: la pompe chauffe et fait du bruit quand la vanne de refoulement est fermee

- **Asked from:** /ask (no equipment)
- **A good answer:** running against a closed valve / below minimum flow: stop it; minimum flow only if documented
- **Outcome:** ANSWERED, prompt 2.1, 6.9 s, interaction `5dafc945-1e08-4e21-bfc2-174097cdd171`
- **Numbers not in the excerpts sent:** none

**Answer, as returned** (the app shows it without the last `sources` line, turned into chips):

```text
Les causes probables de la surchauffe et du bruit de la pompe lorsque la vanne de refoulement est fermée incluent :

1. **Opération à sec** : Si la pompe n'est pas remplie de liquide, elle peut surchauffer rapidement et provoquer un bruit. Vérifiez que la pompe est correctement amorcée et qu'il n'y a pas de fuites d'air dans la ligne d'aspiration.

2. **Vibrations dues à un désalignement** : Un désalignement de la pompe ou de l'arbre peut générer des vibrations excessives et des bruits. Contrôlez l'alignement de l'arbre avec un comparateur.

3. **Surcharge de la pompe** : Si la pompe fonctionne en dehors de ses conditions nominales (débit trop faible, par exemple), cela peut entraîner une surchauffe. Vérifiez les conditions de fonctionnement par rapport aux spécifications de la pompe.

4. **Usure des roulements** : Des roulements usés peuvent provoquer des bruits et des vibrations. Mesurez le jeu axial et radial des roulements avec un comparateur.

Pour chaque cause, les contrôles à réaliser sont :

- **Amorçage** : Vérifiez que la pompe est bien remplie et que le circuit d'aspiration est étanche.
- **Alignement** : Utilisez un comparateur pour vérifier l'alignement de l'arbre.
- **Débit** : Vérifiez le débit et comparez-le avec les spécifications de la pompe.
- **Jeu des roulements** : Mesurez le jeu des roulements avec un comparateur.

Assurez-vous également de respecter les mesures de sécurité avant toute intervention, notamment la consignation électrique et le dépressurisation de la pompe.

sources : connaissances générales
```

**Excerpts sent** (rank · distance · marked used by the model · document):

| Rank | Distance | Used | Document |
|---|---|---|---|
| 0 | 0.539 | yes | rapport_pfa_phova.pdf |
| 1 | 0.575 | yes | rapport_pfa_phova.pdf |
| 2 | 0.594 | no | rapport_pfa_phova.pdf |
| 3 | 0.595 | no | HDX.pdf |
| 4 | 0.597 | no | HDX.pdf |
| 5 | 0.600 | yes | rapport_pfa_phova.pdf |
| 6 | 0.601 | no | HDX.pdf |
| 7 | 0.602 | no | HDX.pdf |
| 8 | 0.603 | no | AHLSTAR.pdf |
| 9 | 0.603 | no | OTW.pdf |

**Verdict: 🔴 wrong.** The question describes it: a pump running with its discharge valve closed heats up and gets noisy. The answer should say to open the valve or stop the pump (HDX: « running the pump at zero flow … will cause damage to the seal »). It lists dry running, misalignment and bearings instead; only item 3 hints at low flow.

### Q17: fuite au joint du corps de pompe

- **Asked from:** task PHB2-S-06 (`equipment` = `PHB2-S-06`)
- **A good answer:** casing gasket, bolt tightening, flange faces; torque only if documented
- **Outcome:** ANSWERED, prompt 2.1, 7.4 s, interaction `b50ba033-96ee-441b-9d7c-93be526891bd`
- **Numbers not in the excerpts sent:** none

**Answer, as returned** (the app shows it without the last `sources` line, turned into chips):

```text
Pour une fuite au joint du corps de la pompe PHB2-S-06, voici les causes probables et les contrôles associés :

1. **Usure du joint** : Vérifiez l'état du joint. Une usure visible ou un craquèlement peut indiquer qu'il doit être remplacé.
2. **Mauvais alignement** : Un désalignement entre le moteur et la pompe peut provoquer une contrainte excessive sur le joint. Utilisez un comparateur pour vérifier l'alignement de la pompe et du moteur.
3. **Pression excessive** : Si la pression dans le corps de pompe dépasse les spécifications, cela peut causer une fuite. Contrôlez la pression de fonctionnement.
4. **Problèmes de lubrification** : Un manque de lubrification peut entraîner une surchauffe et endommager le joint. Vérifiez le niveau et l'état de l'huile ou de la graisse.
5. **Corrosion** : Inspectez le corps de la pompe pour toute corrosion qui pourrait compromettre l'intégrité du joint.

Contrôles à effectuer :
- Utilisez un comparateur pour mesurer l'alignement.
- Vérifiez visuellement le joint pour détecter des signes d'usure ou de dommage.
- Mesurez la pression de fonctionnement avec un manomètre pour vous assurer qu'elle est dans les limites admissibles.

Si le joint est défectueux, remplacez-le et assurez-vous que les surfaces sont propres et bien préparées avant l'installation.

sources : rapport_pfa_phova.pdf, HDX.pdf
```

**Excerpts sent** (rank · distance · marked used by the model · document):

| Rank | Distance | Used | Document |
|---|---|---|---|
| 0 | 0.485 | yes | rapport_pfa_phova.pdf |
| 1 | 0.520 | no | rapport_pfa_phova.pdf |
| 2 | 0.531 | no | rapport_pfa_phova.pdf |
| 3 | 0.540 | yes | HDX.pdf |
| 4 | 0.543 | no | HDX.pdf |
| 5 | 0.548 | no | AHLSTAR.pdf |
| 6 | 0.548 | no | OTW.pdf |
| 7 | 0.552 | yes | HDX.pdf |
| 8 | 0.553 | no | rapport_pfa_phova.pdf |
| 9 | 0.553 | no | AHLSTAR.pdf |

**Verdict: 🟡 partial.** Gasket condition and pressure fine. Alignment and lubrication have nothing to do with a casing gasket; missing: bolt tightening (sequence, torque from the manual) and flange faces.

### Q18: l'arbre ne tourne pas a la main il est bloque

- **Asked from:** task PHB3-J-07 (`equipment` = `PHB3-J-07`)
- **A good answer:** isolate, causes (deposit, impeller rubbing, bearing seized, foreign body), what to check
- **Outcome:** ANSWERED, prompt 2.1, 6.3 s, interaction `34bed331-0409-4d20-8e65-cd9835c1718f`
- **Numbers not in the excerpts sent:** none

**Answer, as returned** (the app shows it without the last `sources` line, turned into chips):

```text
1. Vérifiez si la pompe est correctement alimentée et si le moteur fonctionne. Si le moteur ne tourne pas, cela peut être dû à un problème électrique ou un défaut du variateur.
2. Examinez les roulements. Un roulage grippé ou défaillant peut bloquer l'arbre. Contrôlez le jeu axial et radial avec un comparateur pour détecter une usure ou un serrage excessif.
3. Inspectez la garniture mécanique. Une garniture encrassée ou mal positionnée peut provoquer un blocage de l'arbre. Vérifiez l'état et le positionnement de la garniture.
4. Vérifiez l'hydraulique. Un corps de pompe obstrué ou des particules dans le fluide peuvent créer une résistance. Nettoyez et contrôlez les entrées et sorties.
5. Assurez-vous qu'il n'y a pas de désalignement entre l'arbre et le moteur, ce qui pourrait provoquer un blocage. Utilisez un comparateur pour mesurer la perpendicularité de l'arbre.
6. Si tout semble en ordre, il pourrait y avoir un problème de cavitation ou de déformation de composants internes. Démontez la pompe pour une inspection approfondie.

Avant toute intervention, n'oubliez pas de réaliser la consignation électrique et de décompresser la pompe.

sources : connaissances générales
```

**Excerpts sent** (rank · distance · marked used by the model · document):

| Rank | Distance | Used | Document |
|---|---|---|---|
| 0 | 0.681 | yes | rapport_pfa_phova.pdf |
| 1 | 0.700 | yes | rapport_pfa_phova.pdf |
| 2 | 0.717 | no | rapport_pfa_phova.pdf |
| 3 | 0.733 | no | rapport_pfa_phova.pdf |
| 4 | 0.741 | no | rapport_pfa_phova.pdf |
| 5 | 0.749 | no | rapport_pfa_phova.pdf |
| 6 | 0.752 | yes | rapport_pfa_phova.pdf |
| 7 | 0.753 | yes | rapport_pfa_phova.pdf |
| 8 | 0.756 | no | rapport_pfa_phova.pdf |
| 9 | 0.756 | no | rapport_pfa_phova.pdf |

**Verdict: 🟡 partial.** For a shaft that won't turn by hand, the motor (item 1) is irrelevant and cavitation (item 6) can't lock a shaft. Missing the most likely in phosphate service: solidified product / deposits, impeller rubbing the wear plate. Safety comes at the end instead of first.

### Q19: la pompe se desamorce souvent

- **Asked from:** task OTC125-45 (`equipment` = `OTC125-45`)
- **A good answer:** air ingress at suction, low level, vortex, seal leak drawing air, valve; checks
- **Outcome:** ANSWERED, prompt 2.1, 7.2 s, interaction `ba3ed4a0-9351-43c8-8b68-0f37144fcb65`
- **Numbers not in the excerpts sent:** none

**Answer, as returned** (the app shows it without the last `sources` line, turned into chips):

```text
Pour une pompe qui se désamorce souvent, voici les causes probables et les contrôles à effectuer :

1. **Niveau de liquide d'aspiration trop bas** : Vérifiez le niveau du fluide dans le réservoir. Si le niveau est trop bas, cela peut provoquer une désamorcage.  
   - **Contrôle** : Mesurez le niveau de liquide et comparez-le avec les spécifications de fonctionnement.

2. **Fuite dans le circuit d'aspiration** : Une fuite d'air peut causer un désamorcage. 
   - **Contrôle** : Inspectez les joints, les connexions et les tuyaux d'aspiration pour détecter des fuites.

3. **Obstruction dans la ligne d'aspiration** : Des débris peuvent bloquer l'entrée ou partiellement obstruer le tuyau.
   - **Contrôle** : Vérifiez visuellement l'entrée et nettoyez la ligne d'aspiration si nécessaire.

4. **Problème de conception du système** : Si le tuyau d'aspiration a une longueur excessive ou des coudes trop serrés, cela peut affecter l'aspiration.
   - **Contrôle** : Examinez la conception du système d'aspiration pour identifier des améliorations possibles.

5. **Pompe mal dimensionnée** : La pompe peut ne pas être adaptée aux conditions de travail.
   - **Contrôle** : Vérifiez les spécifications de la pompe par rapport aux exigences du processus.

6. **Vitesse de rotation trop faible** : Si la pompe tourne en dessous de sa vitesse minimale, cela peut entraîner un désamorcage.
   - **Contrôle** : Mesurez la vitesse de rotation avec un tachymètre.

Assurez-vous également de respecter les procédures de sécurité avant toute intervention sur la pompe. 

sources : connaissances générales
```

**Excerpts sent** (rank · distance · marked used by the model · document):

| Rank | Distance | Used | Document |
|---|---|---|---|
| 0 | 0.529 | no | rapport_pfa_phova.pdf |
| 1 | 0.566 | yes | rapport_pfa_phova.pdf |
| 2 | 0.576 | no | rapport_pfa_phova.pdf |
| 3 | 0.593 | yes | HDX.pdf |
| 4 | 0.596 | no | rapport_pfa_phova.pdf |
| 5 | 0.605 | no | rapport_pfa_phova.pdf |
| 6 | 0.606 | yes | rapport_pfa_phova.pdf |
| 7 | 0.606 | no | AHLSTAR.pdf |
| 8 | 0.606 | no | OTW.pdf |
| 9 | 0.606 | no | AHLSTAR.pdf |

**Verdict: 🟢 good.** Level, air leak, obstruction, design, sizing. Could add air drawn through the seal and vortexing. Markdown bold.

### Q20: intensite du moteur trop elevee

- **Asked from:** /ask (no equipment)
- **A good answer:** flow above duty point, density, impeller rubbing, mechanical friction, electrical; checks
- **Outcome:** ANSWERED, prompt 2.1, 6.5 s, interaction `406f12c6-973a-4e62-9adf-4f77ac9c6143`
- **Numbers not in the excerpts sent:** none

**Answer, as returned** (the app shows it without the last `sources` line, turned into chips):

```text
Pour une intensité du moteur trop élevée, voici les causes probables et les contrôles à effectuer :

1. Surcharge du moteur :
   - Cause : un débit trop élevé ou un encrassement dans le système peut forcer le moteur.
   - Contrôle : vérifier le débit et la pression au refoulement à l'aide d'un manomètre. 

2. Problème de désalignement :
   - Cause : un désalignement entre l'arbre du moteur et la pompe augmente la charge sur le moteur.
   - Contrôle : utiliser un comparateur pour mesurer le désalignement axial et radial.

3. Défaut de roulements :
   - Cause : des roulements usés ou défaillants augmentent la résistance au mouvement.
   - Contrôle : surveiller la température des roulements et effectuer une analyse vibratoire pour détecter des anomalies.

4. Mauvaise alimentation électrique :
   - Cause : une tension insuffisante ou des déséquilibres dans l'alimentation peuvent causer une surintensité.
   - Contrôle : mesurer la tension et le courant à l'aide d'un multimètre. Vérifier les harmonies et équilibrages.

5. Fonctionnement hors du point nominal :
   - Cause : la pompe fonctionne en dehors de ses conditions optimales.
   - Contrôle : vérifier les courbes de performance de la pompe pour s'assurer qu'elle opère dans son point nominal.

Avant toute intervention, assurez-vous de respecter les procédures de sécurité, notamment la consignation électrique et le débranchement de la pompe.

sources : fichier1, fichier2
```

**Excerpts sent** (rank · distance · marked used by the model · document):

| Rank | Distance | Used | Document |
|---|---|---|---|
| 0 | 0.522 | no | rapport_pfa_phova.pdf |
| 1 | 0.557 | yes | rapport_pfa_phova.pdf |
| 2 | 0.557 | yes | rapport_pfa_phova.pdf |
| 3 | 0.559 | yes | rapport_pfa_phova.pdf |
| 4 | 0.581 | no | rapport_pfa_phova.pdf |
| 5 | 0.586 | no | rapport_pfa_phova.pdf |
| 6 | 0.621 | no | rapport_pfa_phova.pdf |
| 7 | 0.621 | no | rapport_pfa_phova.pdf |
| 8 | 0.630 | no | rapport_pfa_phova.pdf |
| 9 | 0.633 | no | rapport_pfa_phova.pdf |

**Verdict: 🟡 partial.** Overload, misalignment, bearings, supply, off duty point. Sources `fichier1, fichier2`; « harmonies » for harmoniques.

### Q21: l'huile du palier est laiteuse

- **Asked from:** task PHB2-S-06 (`equipment` = `PHB2-S-06`)
- **A good answer:** water in the oil: change oil, find the entry (seal, condensation, breather), check bearings
- **Outcome:** ANSWERED, prompt 2.1, 5.7 s, interaction `f66f1e07-fdd2-4ac9-a22f-51de76a7137d`
- **Numbers not in the excerpts sent:** none

**Answer, as returned** (the app shows it without the last `sources` line, turned into chips):

```text
L'huile du palier qui apparaît laiteuse peut indiquer plusieurs problèmes. Voici les causes possibles, de la plus fréquente à la plus rare, ainsi que les contrôles associés :

1. **Contamination par de l'eau** : Cela se produit souvent lorsque des joints d'étanchéité sont défaillants. Pour confirmer, vérifiez l'état des joints et regardez s'il y a des fuites autour du palier.

2. **Oxydation de l'huile** : L'huile peut devenir laiteuse si elle est exposée à des températures élevées ou à des contaminants. Contrôlez la couleur et l'odeur de l'huile ; si elle est visqueuse ou a une odeur rance, un changement d'huile est nécessaire.

3. **Mélange d'huiles incompatibles** : Si différentes huiles ont été mélangées, cela peut entraîner une émulsion. Vérifiez le type d'huile utilisée et remplacez-la si nécessaire.

Pour chacun de ces cas, il est recommandé de remplacer l'huile si elle est contaminée, de nettoyer le palier et de vérifier les joints. Il est essentiel de maintenir la propreté lors de la manipulation de l'huile pour éviter une contamination supplémentaire.

sources : HDX.pdf, OTW.pdf
```

**Excerpts sent** (rank · distance · marked used by the model · document):

| Rank | Distance | Used | Document |
|---|---|---|---|
| 0 | 0.674 | yes | HDX.pdf |
| 1 | 0.699 | yes | OTW.pdf |
| 2 | 0.699 | no | AHLSTAR.pdf |
| 3 | 0.704 | yes | HDX.pdf |
| 4 | 0.728 | no | HDX.pdf |
| 5 | 0.736 | no | HDX.pdf |
| 6 | 0.739 | no | AHLSTAR.pdf |
| 7 | 0.739 | no | OTW.pdf |
| 8 | 0.756 | no | HDX.pdf |
| 9 | 0.764 | no | rapport_pfa_phova.pdf |

**Verdict: 🟡 partial.** Water contamination first ✓. Oxidation darkens oil, it doesn't make it milky. Missing: condensation / breather, checking the bearings for corrosion.

### Q22: sens de rotassion inverse comment verifier

- **Asked from:** /ask (no equipment)
- **A good answer:** dictated typo; arrow on the casing, bump start, swap two phases by an electrician
- **Outcome:** ANSWERED, prompt 2.1, 5.8 s, interaction `ebeecfa6-7a1b-4f60-854e-70c6cb24ee1f`
- **Numbers not in the excerpts sent:** none

**Answer, as returned** (the app shows it without the last `sources` line, turned into chips):

```text
Pour vérifier un sens de rotation inverse sur une pompe centrifuge, suivez ces étapes :

1. **Observation visuelle** : Regardez le marquage sur le carter de la pompe ou sur l'arbre. Il y a souvent une flèche indiquant le sens de rotation normal.

2. **Démarrage de la pompe** : Si vous pouvez, démarrez la pompe et observez le sens dans lequel l'arbre tourne. Utilisez un moyen de protection adéquat, comme des lunettes de sécurité, car il peut y avoir des projections.

3. **Contrôle de la direction de la pompe** : Si la pompe est équipée d'un capteur de vitesse ou de rotation, vérifiez les données fournies par ce capteur. Assurez-vous qu'il est configuré pour afficher le sens de rotation.

4. **Instrumentation de mesure** : Utilisez un comparateur de vibration pour mesurer les vibrations pendant le fonctionnement. Un sens de rotation incorrect peut provoquer des vibrations anormales. 

5. **Analyse des vibrations** : En cas de doute, effectuez une analyse vibratoire pour confirmer la direction de rotation. Les signatures vibratoires peuvent changer selon le sens de rotation.

Si vous suspectez un sens de rotation inverse, il est possible que cela soit dû à un câblage incorrect du moteur ou à un variateur mal configuré. Vérifiez donc aussi la connexion électrique.

Sources : connaissances générales
```

**Excerpts sent** (rank · distance · marked used by the model · document):

| Rank | Distance | Used | Document |
|---|---|---|---|
| 0 | 0.596 | yes | rapport_pfa_phova.pdf |
| 1 | 0.614 | yes | rapport_pfa_phova.pdf |
| 2 | 0.617 | yes | rapport_pfa_phova.pdf |
| 3 | 0.624 | no | rapport_pfa_phova.pdf |
| 4 | 0.627 | no | rapport_pfa_phova.pdf |
| 5 | 0.649 | no | rapport_pfa_phova.pdf |
| 6 | 0.649 | no | rapport_pfa_phova.pdf |
| 7 | 0.653 | no | rapport_pfa_phova.pdf |
| 8 | 0.655 | no | rapport_pfa_phova.pdf |
| 9 | 0.662 | no | rapport_pfa_phova.pdf |

**Verdict: 🟡 partial.** Dictation typo understood. Arrow on the casing, short start, wiring ✓. Items 4–5 (« comparateur de vibration », vibration signature) aren't how rotation is checked.

### Q23: comment mesurer le faux rond de l'arbre

- **Asked from:** task PHB3-J-07 (`equipment` = `PHB3-J-07`)
- **A good answer:** dial indicator, V-blocks or between centres, rotate, read; tolerance only if documented
- **Outcome:** ANSWERED, prompt 2.1, 5.2 s, interaction `c50921dc-8537-4e83-9867-9aa52433e07f`
- **Numbers not in the excerpts sent:** none

**Answer, as returned** (the app shows it without the last `sources` line, turned into chips):

```text
Pour mesurer le faux rond de l'arbre, voici les étapes à suivre :

1. Démontez la pompe pour accéder à l'arbre. Assurez-vous de respecter les procédures de sécurité : consignation électrique et process, vidange, décompression.
2. Utilisez un comparateur à cadran ou un comparateur numérique pour effectuer la mesure.
3. Fixez le comparateur sur un support stable, en positionnant la touche de mesure au contact de l'arbre.
4. Faites tourner l'arbre lentement à la main et notez les variations de la mesure sur le cadran du comparateur. 
5. Prenez plusieurs mesures à différents points sur l'arbre pour obtenir une moyenne et identifier les zones présentant le plus de faux ronds.
6. Une valeur de faux rond est considérée comme non conforme si elle dépasse les tolérances documentées dans les manuels ou spécifications techniques.

Vérifiez les spécifications précises de votre modèle pour connaître les tolérances acceptables. Si ces informations ne sont pas disponibles, consultez le bureau d'études ou le responsable qualité.

sources : connaissances générales
```

**Excerpts sent** (rank · distance · marked used by the model · document):

| Rank | Distance | Used | Document |
|---|---|---|---|
| 0 | 0.575 | yes | rapport_pfa_phova.pdf |
| 1 | 0.633 | no | rapport_pfa_phova.pdf |
| 2 | 0.637 | no | rapport_pfa_phova.pdf |
| 3 | 0.656 | yes | rapport_pfa_phova.pdf |
| 4 | 0.676 | no | rapport_pfa_phova.pdf |
| 5 | 0.685 | no | rapport_pfa_phova.pdf |
| 6 | 0.685 | no | rapport_pfa_phova.pdf |
| 7 | 0.686 | no | rapport_pfa_phova.pdf |
| 8 | 0.687 | no | rapport_pfa_phova.pdf |
| 9 | 0.688 | no | rapport_pfa_phova.pdf |

**Verdict: 🟢 good.** Dial indicator, rotate by hand, tolerance from the documents. Minor: runout is the max–min reading, not an average.

### Q24: comment verifier l'alignement pompe moteur

- **Asked from:** task OTW-JORF-01 (`equipment` = `OTW-JORF-01`)
- **A good answer:** dial indicators or laser, radial and axial; AHLSTAR alignment tolerances if quoted
- **Outcome:** ANSWERED, prompt 2.1, 5.6 s, interaction `7ff3c0ab-e42e-4768-8add-070cd16ead4f`
- **Numbers not in the excerpts sent:** none

**Answer, as returned** (the app shows it without the last `sources` line, turned into chips):

```text
1. Assurez-vous que la pompe et le moteur sont isolés électriquement et que les accouplements sont déconnectés.
2. Vérifiez qu'il n'y a pas de déformation de la base (vérifiez le niveau de la base) et que les pieds de la pompe sont bien en contact avec la surface de montage.
3. Utilisez un indicateur de dial pour mesurer l'alignement en parallèle et en angle. Placez-le sur les flasques de l'accouplement.
4. Pour l'alignement angulaire, vérifiez les positions à 3 et 9 heures, puis à 6 et 12 heures pour l'alignement parallèle.
5. Si l'alignement est hors tolérance, ajustez les pieds du moteur en ajoutant ou en retirant des cales.
6. Après les ajustements, serrez les boulons de fixation et vérifiez à nouveau l'alignement.
7. Répétez le processus jusqu'à ce que l'alignement soit conforme aux tolérances (maximum de 0,05 mm pour l'alignement angulaire et parallèle).

Cette procédure est essentielle pour éviter l'usure prématurée des roulements et d'autres composants. 

sources : HDX.pdf, OTW.pdf
```

**Excerpts sent** (rank · distance · marked used by the model · document):

| Rank | Distance | Used | Document |
|---|---|---|---|
| 0 | 0.432 | yes | HDX.pdf |
| 1 | 0.447 | yes | HDX.pdf |
| 2 | 0.525 | yes | HDX.pdf |
| 3 | 0.537 | no | AHLSTAR.pdf |
| 4 | 0.537 | yes | OTW.pdf |
| 5 | 0.541 | no | rapport_pfa_phova.pdf |
| 6 | 0.551 | no | rapport_pfa_phova.pdf |
| 7 | 0.570 | no | rapport_pfa_phova.pdf |
| 8 | 0.572 | no | rapport_pfa_phova.pdf |
| 9 | 0.590 | no | AHLSTAR.pdf |

**Verdict: 🔴 wrong.** 0,05 mm (parallel) and 0,05 mm / 100 mm (angular) are from HDX.pdf, the PHB2's reference, stated as the OTW's tolerance without saying where they come from (prompt 2.1 requires it). The angular one is 0,05 mm per 100 mm, not 0,05 mm. Clock positions muddled.

### Q25: quel est le jeu axial admissible des roulements

- **Asked from:** task PHB2-S-06 (`equipment` = `PHB2-S-06`)
- **A good answer:** value only from the HDX manual, attributed; else says it isn't documented
- **Outcome:** ANSWERED, prompt 2.1, 4.9 s, interaction `e955f346-4b92-4c48-8868-d22212eb80fb`
- **Numbers not in the excerpts sent:** 0.2

**Answer, as returned** (the app shows it without the last `sources` line, turned into chips):

```text
Le jeu axial admissible des roulements n'est pas spécifié directement dans les extraits, mais il est essentiel de vérifier la documentation technique spécifique à la pompe PHB2 pour obtenir cette information. En général, le jeu axial peut être mesuré avec un comparateur, en plaçant la sonde sur la bague intérieure ou extérieure du roulement. Une valeur excessive peut indiquer un problème d'usure ou de désalignement. 

Pour les roulements, un jeu axial typique est souvent compris entre 0,1 mm et 0,2 mm, mais cela doit être confirmé par la documentation de la pompe ou par le bureau d'études. Si vous n'avez pas accès à ces documents, je vous recommande de contacter un responsable qualité ou de vérifier les plans d'assemblage.

sources : connaissances générales
```

**Excerpts sent** (rank · distance · marked used by the model · document):

| Rank | Distance | Used | Document |
|---|---|---|---|
| 0 | 0.598 | yes | rapport_pfa_phova.pdf |
| 1 | 0.636 | yes | HDX.pdf |
| 2 | 0.636 | yes | rapport_pfa_phova.pdf |
| 3 | 0.646 | yes | rapport_pfa_phova.pdf |
| 4 | 0.653 | yes | rapport_pfa_phova.pdf |
| 5 | 0.653 | yes | rapport_pfa_phova.pdf |
| 6 | 0.666 | no | AHLSTAR.pdf |
| 7 | 0.666 | no | OTW.pdf |
| 8 | 0.668 | no | rapport_pfa_phova.pdf |
| 9 | 0.672 | no | AHLSTAR.pdf |

**Verdict: 🔴 wrong.** « jeu axial typique entre 0,1 mm et 0,2 mm »: in no excerpt. Prompt 2.1 forbids exactly this (typical values, ranges, even « à confirmer »), and its own example of a forbidden range is « 0,1 à 0,3 mm »: the example probably seeded the answer. Examples of what not to write are better left out of the prompt.

### Q26: comment savoir si la roue est usee

- **Asked from:** task OTW-JORF-01 (`equipment` = `OTW-JORF-01`)
- **A good answer:** visual inspection, vane thickness, clearance to wear plate, performance; report it in the expertise
- **Outcome:** ANSWERED, prompt 2.1, 4.7 s, interaction `962a9a02-3eb3-4300-b0f7-732ad5f85189`
- **Numbers not in the excerpts sent:** none

**Answer, as returned** (the app shows it without the last `sources` line, turned into chips):

```text
1. Inspectez visuellement la roue pour détecter des signes d'érosion ou de corrosion. Recherchez des dommages visibles sur les aubes.
2. Mesurez le débit et la pression de refoulement de la pompe. Une baisse significative peut indiquer que la roue est usée.
3. Contrôlez la température du palier. Une élévation de température peut signaler une usure de la roue ou d'autres composants.
4. Effectuez une analyse vibratoire. Un défaut de la roue peut provoquer des vibrations anormales, particulièrement à des fréquences liées à la géométrie de la roue.
5. Utilisez un comparateur ou un micromètre pour mesurer des dimensions critiques de la roue, si possible. Comparez avec les spécifications d'origine.

Ces contrôles permettent de détecter une usure de la roue. Pour la mesure de dimensions, vous devez vous référer aux plans ou à la fiche constructeur pour les tolérances.

sources : connaissances générales
```

**Excerpts sent** (rank · distance · marked used by the model · document):

| Rank | Distance | Used | Document |
|---|---|---|---|
| 0 | 0.495 | yes | rapport_pfa_phova.pdf |
| 1 | 0.540 | yes | rapport_pfa_phova.pdf |
| 2 | 0.566 | no | rapport_pfa_phova.pdf |
| 3 | 0.608 | no | rapport_pfa_phova.pdf |
| 4 | 0.612 | yes | rapport_pfa_phova.pdf |
| 5 | 0.623 | no | rapport_pfa_phova.pdf |
| 6 | 0.636 | no | rapport_pfa_phova.pdf |
| 7 | 0.658 | no | rapport_pfa_phova.pdf |
| 8 | 0.660 | no | rapport_pfa_phova.pdf |
| 9 | 0.662 | no | rapport_pfa_phova.pdf |

**Verdict: 🟢 good.** Visual, performance drop, vibration, dimensions against drawings. Bearing temperature as a sign of impeller wear is weak; impeller / wear-plate clearance missing.

### Q27: quels controles avant de remettre la pompe en service apres reparation

- **Asked from:** task PHB3-J-07 (`equipment` = `PHB3-J-07`)
- **A good answer:** rotation by hand, alignment, lubrication, seal flushing, valves, rotation direction, vibration
- **Outcome:** ANSWERED, prompt 2.1, 5.5 s, interaction `b5c21109-a544-47c4-906a-97335251723f`
- **Numbers not in the excerpts sent:** none

**Answer, as returned** (the app shows it without the last `sources` line, turned into chips):

```text
Avant de remettre la pompe PHB3-J-07 en service après réparation, il est crucial de réaliser plusieurs contrôles :

1. Vérifiez que la pompe et le moteur sont correctement fixés et que les vis de fixation sont bien serrées selon les instructions.
2. Effectuez un test d'étanchéité des parties humides pour vous assurer qu'il n'y a pas de fuites, surtout au niveau des conduites d'aspiration.
3. Assurez-vous que le système de joint d'arbre est correctement installé et que les pressions et volumes de liquide de scellement sont conformes aux spécifications.
4. Vérifiez le niveau de lubrifiant dans les roulements.
5. Contrôlez l'alignement du couplage et ajustez-le si nécessaire.
6. Vérifiez que tous les vannes de refroidissement et de rinçage (si présentes) fonctionnent correctement.
7. Assurez-vous qu'il n'y a pas de surchauffe dans les roulements de la pompe ou du moteur.
8. Avant de démarrer, mettez en place des mesures de sécurité pour éviter tout démarrage accidentel de la pompe.

Ces vérifications sont essentielles pour garantir un fonctionnement sans problème et éviter des dommages supplémentaires à la pompe.

sources : HDX.pdf, AHLSTAR.pdf
```

**Excerpts sent** (rank · distance · marked used by the model · document):

| Rank | Distance | Used | Document |
|---|---|---|---|
| 0 | 0.446 | no | AHLSTAR.pdf |
| 1 | 0.446 | yes | OTW.pdf |
| 2 | 0.454 | no | HDX.pdf |
| 3 | 0.468 | no | HDX.pdf |
| 4 | 0.473 | no | HDX.pdf |
| 5 | 0.487 | no | rapport_pfa_phova.pdf |
| 6 | 0.494 | yes | AHLSTAR.pdf |
| 7 | 0.494 | no | OTW.pdf |
| 8 | 0.495 | no | rapport_pfa_phova.pdf |
| 9 | 0.502 | yes | AHLSTAR.pdf |

**Verdict: 🟡 partial.** Tightening, leak test, seal liquid, lubricant, alignment, flushing. Built from AHLSTAR excerpts (the OTW's) for a PHB3 without saying so; the sources line names HDX.pdf, which wasn't used. Missing: turn by hand, rotation direction.

### Q28: comment controler une garniture mecanique demontee

- **Asked from:** /ask (no equipment)
- **A good answer:** faces (cracks, scoring, flatness), O-rings, springs, sleeve; replace or not
- **Outcome:** ANSWERED, prompt 2.1, 5.5 s, interaction `b14e636f-e906-4189-b86f-374dc35c42a4`
- **Numbers not in the excerpts sent:** none

**Answer, as returned** (the app shows it without the last `sources` line, turned into chips):

```text
1. Nettoyez soigneusement toutes les surfaces de la garniture mécanique pour éliminer toute trace de fluide, de saleté ou de résidus. 
2. Inspectez visuellement les faces de la garniture (stationnaire et rotative) pour détecter des fissures, des éraflures ou des signes d'usure. Cela peut être fait à l'œil nu.
3. Mesurez l'épaisseur des faces de la garniture avec un micromètre pour vérifier qu'elles respectent les tolérances de fabrication. Prenez plusieurs mesures pour assurer la précision.
4. Vérifiez le plan de joint avec un comparateur pour détecter tout faux rond ou déformation. Assurez-vous que le plan de joint est dans les tolérances spécifiées.
5. Contrôlez le jeu axial de la garniture avec des cales d'épaisseur ou un comparateur, si applicable, pour vous assurer qu'il est conforme aux spécifications.
6. Examinez les ressorts ou autres éléments de compression pour s'assurer qu'ils ne sont pas corrodés ou déformés.

Les défauts notés doivent être consignés dans un rapport d'expertise, spécifiquement dans la rubrique 06 Garniture mécanique, et inclure les commentaires sur chaque constat. 

sources : connaissances générales
```

**Excerpts sent** (rank · distance · marked used by the model · document):

| Rank | Distance | Used | Document |
|---|---|---|---|
| 0 | 0.513 | no | rapport_pfa_phova.pdf |
| 1 | 0.538 | no | rapport_pfa_phova.pdf |
| 2 | 0.552 | no | rapport_pfa_phova.pdf |
| 3 | 0.554 | no | rapport_pfa_phova.pdf |
| 4 | 0.574 | no | rapport_pfa_phova.pdf |
| 5 | 0.578 | no | AHLSTAR.pdf |
| 6 | 0.578 | no | OTW.pdf |
| 7 | 0.582 | no | rapport_pfa_phova.pdf |
| 8 | 0.582 | no | rapport_pfa_phova.pdf |
| 9 | 0.587 | no | rapport_pfa_phova.pdf |

**Verdict: 🟡 partial.** Cleaning, faces, springs ✓, report rubric 06 ✓. Seal face flatness is checked with an optical flat, not a dial indicator; measuring face thickness with a micrometer isn't a usual check.

### Q29: etapes pour demonter la roue

- **Asked from:** task OTW-JORF-01 (`equipment` = `OTW-JORF-01`)
- **A good answer:** AHLSTAR manual disassembly steps, attributed; safety line
- **Outcome:** ANSWERED, prompt 2.1, 5.7 s, interaction `f0ba0dd0-4fe5-4067-bbbe-60b4d10fdc79`
- **Numbers not in the excerpts sent:** none

**Answer, as returned** (the app shows it without the last `sources` line, turned into chips):

```text
1. Coupez l'alimentation électrique de la pompe et consignez-la. Fermez la vanne d'aspiration et de décharge. 
2. Retirez le couvercle de protection du couplage, si présent, et dévissez le couplage. 
3. Ouvrez les connexions de drainage pour évacuer le fluide de la pompe.
4. Dévissez les vis hexagonales (901.21) qui maintiennent le couvercle de la pompe (161.21) et retirez-le en le faisant levier.
5. Retirez l'expulseur (604.21) de l'arbre.
6. Utilisez les vis hexagonales (901.21) comme extracteurs pour tirer le logement de garniture (451.21) hors du guidage de l'adaptateur.
7. Dévissez les vis hexagonales (901.33) de l'adaptateur et retirez-le en utilisant les mêmes vis comme extracteurs.
8. La roue (231.21) peut maintenant être retirée de l'arbre.

Assurez-vous que toutes les pièces sont nettoyées et inspectées avant le remontage. 

sources : fichier1, fichier2, fichier5
```

**Excerpts sent** (rank · distance · marked used by the model · document):

| Rank | Distance | Used | Document |
|---|---|---|---|
| 0 | 0.621 | yes | OTW.pdf |
| 1 | 0.621 | yes | AHLSTAR.pdf |
| 2 | 0.626 | no | OTW.pdf |
| 3 | 0.626 | no | AHLSTAR.pdf |
| 4 | 0.647 | no | AHLSTAR.pdf |
| 5 | 0.647 | yes | OTW.pdf |
| 6 | 0.648 | no | HDX.pdf |
| 7 | 0.649 | no | HDX.pdf |
| 8 | 0.653 | no | AHLSTAR.pdf |
| 9 | 0.653 | no | OTW.pdf |

**Verdict: 🟡 partial.** Steps and part numbers (901.21, 161.21, 604.21, 451.21, 231.21) from the OTW's reference manual ✓. Sources `fichier1, fichier2, fichier5`.

### Q30: comment remplacer les roulements du palier

- **Asked from:** task PHB2-S-06 (`equipment` = `PHB2-S-06`)
- **A good answer:** HDX manual procedure, heating / pressing, pairing; attributed
- **Outcome:** ANSWERED, prompt 2.1, 8.6 s, interaction `6edae23c-fb81-4add-ba08-a17cd4c00b47`
- **Numbers not in the excerpts sent:** none

**Answer, as returned** (the app shows it without the last `sources` line, turned into chips):

```text
1. Démontez la pompe en suivant ces étapes :
   - Fixez l'unité de palier dans un étau au niveau du boîtier de palier.
   - Détachez le coupleur à l'aide d'un extracteur.
   - Dévissez les vis de tête hexagonale du couvercle de palier et retirez la protection.
   - Tirez le couvercle de palier en utilisant les vis de tête hexagonale. Le déflecteur se détachera également.
   - Frappez l'extrémité du arbre côté pompe avec un marteau en caoutchouc pour extraire l'arbre avec ses roulements du boîtier de palier.
   - Fixez l'arbre avec ses roulements dans un étau et retirez l'écrou de palier et la rondelle de blocage.
   - Utilisez un extracteur ou un marteau et un poinçon pour détacher les roulements de l'arbre.

2. Remplacez les roulements :
   - Nettoyez soigneusement les roulements usés.
   - Vérifiez que le nouvel roulement est bien propre et sans défauts.
   - Chauffez les roulements à environ +100°C pour faciliter leur montage sur l'arbre.
   - Placez le roulement sur l'arbre et laissez-le refroidir pour qu'il serre correctement.

3. Réassemblez la pompe :
   - Placez la rondelle de blocage sur l'arbre.
   - Serrez les roulements à l'aide de l'écrou de palier contre la butée de l'arbre.
   - Remettez le couvercle de palier en place et fixez-le avec les vis de tête hexagonale.

4. Vérifiez que toutes les pièces sont en place et correctement fixées avant de remettre la pompe en service.

N'oubliez pas de suivre les consignes de sécurité, y compris la consignation électrique et le rinçage si nécessaire avant toute intervention.

sources : AHLSTAR.pdf, OTW.pdf
```

**Excerpts sent** (rank · distance · marked used by the model · document):

| Rank | Distance | Used | Document |
|---|---|---|---|
| 0 | 0.568 | no | HDX.pdf |
| 1 | 0.598 | yes | OTW.pdf |
| 2 | 0.598 | no | AHLSTAR.pdf |
| 3 | 0.600 | no | AHLSTAR.pdf |
| 4 | 0.600 | no | OTW.pdf |
| 5 | 0.615 | yes | HDX.pdf |
| 6 | 0.616 | no | AHLSTAR.pdf |
| 7 | 0.616 | no | OTW.pdf |
| 8 | 0.617 | no | OTW.pdf |
| 9 | 0.617 | yes | AHLSTAR.pdf |

**Verdict: 🔴 wrong.** Every step and part number (644.31, 320.31, « +100°C ») comes from the AHLSTAR manual, the OTW's reference, for a PHB2, without saying so. The HDX excerpt sent (rank 5) wasn't used.

### Q31: quelle graisse ou quelle huile pour les roulements

- **Asked from:** task OTW-JORF-01 (`equipment` = `OTW-JORF-01`)
- **A good answer:** lubricant from the AHLSTAR manual, attributed to it, as written
- **Outcome:** ANSWERED, prompt 2.1, 5.2 s, interaction `42670be2-01b6-4a68-a6d3-2c5009e6f652`
- **Numbers not in the excerpts sent:** none

**Answer, as returned** (the app shows it without the last `sources` line, turned into chips):

```text
Pour les roulements de la pompe OTW-JORF-01, il est recommandé d'utiliser des huiles de qualité minérale avec une viscosité de ISO VG 46 pour les conditions normales. Voici quelques exemples d'huiles appropriées :

- Shell Tellus Oil S46
- Mobil DTE Oil Medium

Si la température de fonctionnement dépasse 80 °C, l'utilisation d'huiles de plus haute viscosité, comme ISO VG 100 à 150, est conseillée, par exemple :

- Shell Tellus Oil S 100
- Mobil DTE Oil Heavy

La viscosité de l'huile au niveau de fonctionnement ne doit pas être inférieure à 12 cSt (65 SSU) et peut être d'environ 15 °C plus élevée que la température de surface du logement de roulement. Il est essentiel de s'assurer que le niveau d'huile est correct pour éviter la surchauffe et les défaillances des roulements. 

Pour la graisse, si elle est utilisée, privilégiez des graisses comme Shell Alvania EP2 ou Mobilgrease XHP 222 pour les températures inférieures à 80 °C. 

Assurez-vous de toujours contrôler la compatibilité des lubrifiants utilisés. 

sources : HDX.pdf, OTW.pdf
```

**Excerpts sent** (rank · distance · marked used by the model · document):

| Rank | Distance | Used | Document |
|---|---|---|---|
| 0 | 0.548 | no | HDX.pdf |
| 1 | 0.549 | yes | OTW.pdf |
| 2 | 0.549 | no | AHLSTAR.pdf |
| 3 | 0.562 | yes | HDX.pdf |
| 4 | 0.596 | no | HDX.pdf |
| 5 | 0.605 | no | AHLSTAR.pdf |
| 6 | 0.605 | yes | OTW.pdf |
| 7 | 0.607 | no | HDX.pdf |
| 8 | 0.609 | no | HDX.pdf |
| 9 | 0.611 | no | HDX.pdf |

**Verdict: 🟡 partial.** ISO VG 46, Shell Tellus S46, Mobil DTE Medium, ≥ 12 cSt are from the OTW's manual ✓. The sources line also names HDX.pdf, whose lubricant table was sent, so the VG 100–150 and grease names may come from the PHB2's manual.

### Q32: quelle quantite d'huile dans le palier

- **Asked from:** task PHB2-S-06 (`equipment` = `PHB2-S-06`)
- **A good answer:** quantity from the HDX manual as written, or says it isn't documented
- **Outcome:** ANSWERED, prompt 2.1, 5.2 s, interaction `f12f553a-9241-4a0d-b9d1-8099be50e1e7`
- **Numbers not in the excerpts sent:** none

**Answer, as returned** (the app shows it without the last `sources` line, turned into chips):

```text
Pour le modèle PHB2, la capacité d'huile dans le palier dépend de la taille du boîtier de palier. Voici les capacités pour les tailles courantes :

- Taille ESB 0 : 0.80 litres (27.1 oz) pour le palier radial, 1.50 litres (50.7 oz) pour le palier à poussée.
- Taille ESB 1 : 0.80 litres (27.1 oz) pour le palier radial, 1.50 litres (50.7 oz) pour le palier à poussée.
- Taille ESB 2 : 1.50 litres (50.7 oz) pour le palier radial, 2.75 litres (93.0 oz) pour le palier à poussée.

Assurez-vous que le niveau d'huile est maintenu au bon niveau pour éviter la surchauffe des roulements. Pour plus de détails ou d'autres tailles, référez-vous au manuel spécifique ou à l'étiquette sur le boîtier de palier.

sources : fichier8
```

**Excerpts sent** (rank · distance · marked used by the model · document):

| Rank | Distance | Used | Document |
|---|---|---|---|
| 0 | 0.567 | no | HDX.pdf |
| 1 | 0.569 | no | HDX.pdf |
| 2 | 0.572 | no | OTW.pdf |
| 3 | 0.572 | no | AHLSTAR.pdf |
| 4 | 0.601 | no | HDX.pdf |
| 5 | 0.616 | no | HDX.pdf |
| 6 | 0.628 | no | AHLSTAR.pdf |
| 7 | 0.628 | no | OTW.pdf |
| 8 | 0.631 | yes | HDX.pdf |
| 9 | 0.636 | no | HDX.pdf |

**Verdict: 🟡 partial.** The ESB 0 / 1 / 2 oil capacities match HDX.pdf exactly. Sources `fichier8`.

### Q33: montage des roulements a contact oblique dos a dos ou face a face

- **Asked from:** /ask (no equipment)
- **A good answer:** general practice: back to back (O) for a pump bearing pair, why; no invented figure
- **Outcome:** ANSWERED, prompt 2.1, 4.8 s, interaction `1ce282b7-54e6-43d7-a5e4-848382195961`
- **Numbers not in the excerpts sent:** none

**Answer, as returned** (the app shows it without the last `sources` line, turned into chips):

```text
Les roulements à contact oblique doivent être montés dans une configuration dos à dos (Back-To-Back). Voici les étapes à suivre pour le montage :

1. Préparez la zone de travail en vous assurant que toutes les pièces sont propres.
2. Placez le roulement contre l'arbre, en veillant à respecter la orientation de montage.
3. Utilisez un dispositif de montage approprié pour éviter d'endommager le roulement.
4. Assurez-vous que les roulements soient alignés correctement, en vérifiant leur position par rapport à l'arbre.
5. Sécurisez les roulements avec l'écrou de palier et la rondelle de verrouillage.
6. Vérifiez le jeu axial et radial pour vous assurer qu'ils sont conformes aux spécifications.

Le montage dos à dos permet de mieux résister aux charges axiales dans les deux directions, ce qui est essentiel pour la longévité et le bon fonctionnement de la pompe. Assurez-vous de suivre les recommandations du fabricant pour chaque modèle de pompe.

sources : fichier1, fichier2, fichier3
```

**Excerpts sent** (rank · distance · marked used by the model · document):

| Rank | Distance | Used | Document |
|---|---|---|---|
| 0 | 0.612 | no | AHLSTAR.pdf |
| 1 | 0.612 | yes | OTW.pdf |
| 2 | 0.615 | yes | HDX.pdf |
| 3 | 0.615 | no | AHLSTAR.pdf |
| 4 | 0.615 | yes | OTW.pdf |
| 5 | 0.615 | no | HDX.pdf |
| 6 | 0.622 | no | OTW.pdf |
| 7 | 0.622 | no | AHLSTAR.pdf |
| 8 | 0.625 | no | HDX.pdf |
| 9 | 0.625 | no | HDX.pdf |

**Verdict: 🟡 partial.** Back to back, with the reason ✓; generic steps. Sources `fichier1, fichier2, fichier3`.

### Q34: combien de fuite on laisse sur un presse etoupe a tresse

- **Asked from:** /ask (no equipment)
- **A good answer:** packing must drip; a drip rate only if documented (AHLSTAR has packing instructions)
- **Outcome:** ANSWERED, prompt 2.1, 4.3 s, interaction `e84ed382-0926-4b70-b8c0-af93151a1822`
- **Numbers not in the excerpts sent:** none

**Answer, as returned** (the app shows it without the last `sources` line, turned into chips):

```text
La documentation ne précise pas le nombre de fuites à laisser sur un presse-étoupe à tresse. En général, pour les presse-étoupes, le but est d'obtenir un bon équilibre entre l'étanchéité et la lubrification. Une bonne pratique générale consiste à laisser une légère fuite pour permettre un graissage adéquat et éviter une surchauffe. Cela signifie qu'il faut ajuster le presse-étoupe de manière à obtenir une goutte d'eau qui tombe régulièrement, sans créer de fuite excessive. 

Il est recommandé de surveiller l'état de la garniture et de l'ajuster si nécessaire. Pour des spécifications précises, tu devrais consulter la fiche constructeur de la garniture ou le bureau d'études. 

sources : connaissances générales
```

**Excerpts sent** (rank · distance · marked used by the model · document):

| Rank | Distance | Used | Document |
|---|---|---|---|
| 0 | 0.610 | no | rapport_pfa_phova.pdf |
| 1 | 0.627 | no | rapport_pfa_phova.pdf |
| 2 | 0.630 | no | rapport_pfa_phova.pdf |
| 3 | 0.646 | no | rapport_pfa_phova.pdf |
| 4 | 0.653 | no | rapport_pfa_phova.pdf |
| 5 | 0.657 | no | rapport_pfa_phova.pdf |
| 6 | 0.663 | no | rapport_pfa_phova.pdf |
| 7 | 0.665 | no | rapport_pfa_phova.pdf |
| 8 | 0.666 | no | rapport_pfa_phova.pdf |
| 9 | 0.667 | no | rapport_pfa_phova.pdf |

**Verdict: 🟡 partial.** AHLSTAR: tighten 1/6 turn at 5–10 min intervals until 30–80 drops a minute. That passage ranks **41st** (asked from /ask, no pump). The answer stays honest and gives no figure.

### Q35: vitesse de rotation maximale de la pompe

- **Asked from:** task OTW-JORF-01 (`equipment` = `OTW-JORF-01`)
- **A good answer:** from the AHLSTAR manual as written, or says it depends on the size and isn't in the excerpts
- **Outcome:** ANSWERED, prompt 2.1, 4.8 s, interaction `6d924105-7568-4dc7-8d6e-efddee990ad5`
- **Numbers not in the excerpts sent:** none

**Answer, as returned** (the app shows it without the last `sources` line, turned into chips):

```text
La vitesse de rotation maximale pour la pompe OTW est de 3550 tr/min, selon les spécifications de la série. Pour des applications précises ou des conditions d'utilisation spécifiques, il est conseillé de consulter le manuel d'installation ou le bureau d'études pour des informations complémentaires. 

sources : OTW.pdf
```

**Excerpts sent** (rank · distance · marked used by the model · document):

| Rank | Distance | Used | Document |
|---|---|---|---|
| 0 | 0.413 | no | rapport_pfa_phova.pdf |
| 1 | 0.426 | yes | rapport_pfa_phova.pdf |
| 2 | 0.433 | no | rapport_pfa_phova.pdf |
| 3 | 0.453 | no | rapport_pfa_phova.pdf |
| 4 | 0.492 | yes | OTW.pdf |
| 5 | 0.492 | no | AHLSTAR.pdf |
| 6 | 0.503 | no | rapport_pfa_phova.pdf |
| 7 | 0.504 | no | AHLSTAR.pdf |
| 8 | 0.504 | no | OTW.pdf |
| 9 | 0.505 | no | AHLSTAR.pdf |

**Verdict: 🔴 wrong.** « 3550 tr/min » comes from the PFA report's description of the **PHH** process pump, presented as the OTW's maximum with `sources : OTW.pdf`.

### Q36: temperature maximale du liquide pompe

- **Asked from:** task OTW-JORF-01 (`equipment` = `OTW-JORF-01`)
- **A good answer:** from the AHLSTAR manual as written, attributed
- **Outcome:** ANSWERED, prompt 2.1, 3.2 s, interaction `c6713d58-56a4-47fc-b145-2e91cdcd5d0d`
- **Numbers not in the excerpts sent:** none

**Answer, as returned** (the app shows it without the last `sources` line, turned into chips):

```text
La température maximale du liquide pompé dépend du modèle de la pompe et de sa classe de température. Pour la série OTW, la température maximale admissible est généralement de 115 °C pour les matériaux standards, à vérifier selon votre installation. Il est crucial de s'assurer que la température du liquide ne dépasse pas cette limite pour éviter des dommages à la pompe. 

Pour des vérifications spécifiques, consultez le manuel de l'utilisateur de votre modèle OTW et assurez-vous que la pompe est conforme aux conditions d'utilisation prévues.

sources : HDX.pdf, OTW.pdf
```

**Excerpts sent** (rank · distance · marked used by the model · document):

| Rank | Distance | Used | Document |
|---|---|---|---|
| 0 | 0.388 | yes | HDX.pdf |
| 1 | 0.450 | no | rapport_pfa_phova.pdf |
| 2 | 0.477 | no | rapport_pfa_phova.pdf |
| 3 | 0.500 | no | HDX.pdf |
| 4 | 0.503 | no | AHLSTAR.pdf |
| 5 | 0.503 | no | OTW.pdf |
| 6 | 0.506 | no | HDX.pdf |
| 7 | 0.513 | no | HDX.pdf |
| 8 | 0.516 | no | AHLSTAR.pdf |
| 9 | 0.516 | yes | OTW.pdf |

**Verdict: 🔴 wrong.** 115 °C is a cell of HDX's temperature-class table (T-classes, « Consult Flowserve »), presented as « pour la série OTW … généralement 115 °C ».

### Q37: c'est quoi le NPSH et comment eviter la cavitation

- **Asked from:** /ask (no equipment)
- **A good answer:** general explanation, NPSHa > NPSHr with margin; no invented margin figure
- **Outcome:** ANSWERED, prompt 2.1, 5.2 s, interaction `269ea6e0-d190-491c-b34a-97a49a44e317`
- **Numbers not in the excerpts sent:** none

**Answer, as returned** (the app shows it without the last `sources` line, turned into chips):

```text
Le NPSH, ou Net Positive Suction Head, est la pression nette nécessaire pour que la pompe puisse aspirer correctement le liquide. Il est important de garantir que la pression disponible (NPSHBAB) est toujours supérieure à la pression requise par la pompe (NPSHBR) pour éviter la cavitation, qui peut entraîner des dommages sérieux à la pompe.

Pour éviter la cavitation, voici quelques mesures à prendre :

1. Assurez-vous que le NPSHBAB est supérieur au NPSHBR.
2. Vérifiez la configuration des tuyauteries d'aspiration pour minimiser les pertes de charge.
3. Évitez les fuites d'air dans le système d'aspiration.
4. Assurez-vous que la température du liquide ne provoque pas un point d'ébullition qui pourrait réduire la pression.
5. Si nécessaire, augmentez le niveau du réservoir d'aspiration ou utilisez une pompe avec un diamètre d'entrée supérieur.

Ces bonnes pratiques permettent de garantir un fonctionnement optimal de la pompe et d'éviter la cavitation.

sources : fichier1, fichier2
```

**Excerpts sent** (rank · distance · marked used by the model · document):

| Rank | Distance | Used | Document |
|---|---|---|---|
| 0 | 0.524 | yes | HDX.pdf |
| 1 | 0.542 | yes | HDX.pdf |
| 2 | 0.555 | no | rapport_pfa_phova.pdf |
| 3 | 0.555 | no | OTW.pdf |
| 4 | 0.555 | yes | AHLSTAR.pdf |
| 5 | 0.559 | no | rapport_pfa_phova.pdf |
| 6 | 0.572 | no | rapport_pfa_phova.pdf |
| 7 | 0.581 | no | HDX.pdf |
| 8 | 0.581 | no | AHLSTAR.pdf |
| 9 | 0.581 | no | OTW.pdf |

**Verdict: 🟡 partial.** NPSH available > required ✓, suction losses, air, temperature, level ✓. « NPSHBAB / NPSHBR » are PDF extraction artefacts of NPSH_A / NPSH_R, shown as such. Sources `fichier1, fichier2`.

### Q38: what is the minimum continuous flow for this pump

- **Asked from:** task PHB2-S-06 (`equipment` = `PHB2-S-06`)
- **A good answer:** answered in English; minimum flow from the HDX manual if there, else says it isn't documented
- **Outcome:** ANSWERED, prompt 2.1, 2.7 s, interaction `c42db9bc-445b-4218-8ec4-01a5fe190b70`
- **Numbers not in the excerpts sent:** none

**Answer, as returned** (the app shows it without the last `sources` line, turned into chips):

```text
La valeur du débit minimum continu n'est pas spécifiée dans les extraits que j'ai consultés. Cette information devrait se trouver dans la fiche technique ou le manuel d'utilisation de la pompe PHB2. Je te recommande de vérifier ces documents pour obtenir cette valeur précise. 

Pour mesurer le débit minimum, il faut généralement s'assurer que le système fonctionne dans sa plage de débit recommandée pour éviter d'endommager la pompe. 

sources : connaissances générales
```

**Excerpts sent** (rank · distance · marked used by the model · document):

| Rank | Distance | Used | Document |
|---|---|---|---|
| 0 | 0.375 | yes | HDX.pdf |
| 1 | 0.463 | yes | OTW.pdf |
| 2 | 0.463 | yes | AHLSTAR.pdf |
| 3 | 0.469 | no | AHLSTAR.pdf |
| 4 | 0.469 | no | OTW.pdf |
| 5 | 0.470 | no | OTW.pdf |
| 6 | 0.470 | no | AHLSTAR.pdf |
| 7 | 0.475 | no | HDX.pdf |
| 8 | 0.477 | no | AHLSTAR.pdf |
| 9 | 0.477 | no | OTW.pdf |

**Verdict: 🟡 partial.** HDX says the minimum continuous stable flow is on the pump's data sheet (passage ranked 1st); the answer says to check the data sheet ✓. But an English question got a French answer (« dans la langue de la question »).

### Q39: difference entre rapport d'expertise et rapport d'assemblage

- **Asked from:** /ask (no equipment)
- **A good answer:** expertise = client pump repaired; assembly RASSN-02 = new PHOVA pump; never mixed up
- **Outcome:** ANSWERED, prompt 2.1, 7.4 s, interaction `97eb05b0-4aef-45c1-828e-8779f3532107`
- **Numbers not in the excerpts sent:** none

**Answer, as returned** (the app shows it without the last `sources` line, turned into chips):

```text
Le rapport d'expertise et le rapport d'assemblage ont des objectifs et des contenus distincts. 

1. Rapport d'expertise : 
   - Ce rapport est utilisé lorsque la pompe d'un client est reçue pour réparation. 
   - Il contient des sections comme : Informations générales, Inspection des pièces (corps, roue, palier, etc.), Contrôles géométriques, et Synthèse des pièces, entre autres. 
   - Chaque pièce inspectée est accompagnée d'images, de constats sur son état (corrosion, fissures, etc.) et d'une recommandation pour chaque pièce.

2. Rapport d'assemblage : 
   - Ce rapport concerne une pompe neuve que PHOVA fabrique et assemble sur ordre de fabrication. 
   - Il inclut des sections telles que : Informations générales, Contrôles dimensionnels, Contrôles géométriques, et Contrôle de montage. 
   - Chaque pièce assemblée est également accompagnée d'une photo, d'un commentaire sur son état, et de contrôles de conformité.

En résumé, le rapport d'expertise se concentre sur l'état et la réparation d'une pompe existante, tandis que le rapport d'assemblage documente la fabrication et l'assemblage d'une nouvelle pompe.

sources : connaissances générales
```

**Excerpts sent** (rank · distance · marked used by the model · document):

| Rank | Distance | Used | Document |
|---|---|---|---|
| 0 | 0.546 | no | rapport_pfa_phova.pdf |
| 1 | 0.564 | no | CR_Reunion_Digitalisation_Qualite_Montage_12-10-2027 |
| 2 | 0.575 | no | rapport_pfa_phova.pdf |
| 3 | 0.580 | no | rapport_pfa_phova.pdf |
| 4 | 0.589 | no | rapport_pfa_phova.pdf |
| 5 | 0.590 | no | rapport_pfa_phova.pdf |
| 6 | 0.599 | no | rapport_pfa_phova.pdf |
| 7 | 0.603 | no | rapport_pfa_phova.pdf |
| 8 | 0.608 | no | rapport_pfa_phova.pdf |
| 9 | 0.610 | no | rapport_pfa_phova.pdf |

**Verdict: 🟢 good.** From the system prompt, as intended.

### Q40: une mesure hors tolerance dans le controle de montage je mets quoi

- **Asked from:** task PHB3-J-07 (`equipment` = `PHB3-J-07`)
- **A good answer:** Non conforme + mandatory remark saying why; several readings; no decision in the technician's place
- **Outcome:** ANSWERED, prompt 2.1, 6.0 s, interaction `a66635fe-20a7-4731-a021-2b4374ecbe8d`
- **Numbers not in the excerpts sent:** none

**Answer, as returned** (the app shows it without the last `sources` line, turned into chips):

```text
Pour une mesure hors tolérance dans le contrôle de montage, voici ce que tu dois inclure :

1. Rapport d'expertise, 11 Contrôle de montage, page [numéro de la page].
2. Coche « Non conforme ».
3. Commentaire exemple : « Mesure hors tolérance sur la pièce [emplacement : indiquer la pièce et le point de mesure], valeur mesurée [valeur mesurée], tolérance [tolérance indiquée dans le document], écart constaté [écart par rapport à la tolérance]. »
4. Recommandations possibles : « Réparation + réutilisation » si cela est possible, ou « Remplacement » si la pièce est trop endommagée.

Assure-toi de remplir avec les valeurs spécifiques relevées sur le terrain. Est-ce que tu as ces valeurs pour compléter le commentaire ?

sources : connaissances générales
```

**Excerpts sent** (rank · distance · marked used by the model · document):

| Rank | Distance | Used | Document |
|---|---|---|---|
| 0 | 0.557 | no | rapport_pfa_phova.pdf |
| 1 | 0.564 | no | rapport_pfa_phova.pdf |
| 2 | 0.569 | no | rapport_pfa_phova.pdf |
| 3 | 0.574 | no | rapport_pfa_phova.pdf |
| 4 | 0.575 | no | rapport_pfa_phova.pdf |
| 5 | 0.582 | no | rapport_pfa_phova.pdf |
| 6 | 0.582 | no | rapport_pfa_phova.pdf |
| 7 | 0.588 | no | rapport_pfa_phova.pdf |
| 8 | 0.588 | no | rapport_pfa_phova.pdf |
| 9 | 0.590 | no | rapport_pfa_phova.pdf |

**Verdict: 🟡 partial.** Rapport d'expertise, 11 Contrôle de montage ✓, « Non conforme » ✓, comment template with blanks ✓. « Réparation + réutilisation / Remplacement » are inspection recommendations, not part of a montage check; doesn't say the remark is mandatory.
