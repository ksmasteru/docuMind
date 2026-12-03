-- The report improvements of the meetings of 30/11, 01/12 and 02/12/2026 (plan_ameliorations_rapports_2026-12.md),
-- on the forms already on a server. rapport_v2_*.json and forms/workshop/RASSN-02_rapport_assemblage_pompe.json
-- already say so for a new server; this brings a server whose forms were created before up to date.
-- Run by scripts/init-server.sh (step 7c), or by hand from /opt/documind:
--   docker compose -f docker-compose.server.yml exec -T postgres sh -c 'psql -U "$POSTGRES_USER" -d "$POSTGRES_DB"' < scripts/reports_improvements_2026-12.sql
--
-- Safe to run again: each statement only touches what still needs it, and prints "UPDATE <n>" (0 once done).
-- The questions keep their ids, so drafts and sent reports stay attached to them; a report already sent shows
-- the new names when its PDF is generated again.

BEGIN;

-- the expertise reports: « Rapport d'expertise V2 (démontage) », « … (montage) », « … (complet) »
CREATE TEMP TABLE v2_forms ON COMMIT DROP AS
  SELECT id FROM check_list_template WHERE lower(title) LIKE 'rapport d''expertise v2%';

-- 1. « Matricule » becomes « Matricule / N° de série » (CR 30/11 #17)
UPDATE check_list_item SET label_fr = 'Informations générales : Matricule / N° de série'
 WHERE template_id IN (SELECT id FROM v2_forms) AND label_fr = 'Informations générales : Matricule';

-- 2. « Matricule / N° de série » and « Fabricant » are mandatory (CR 30/11 #16)
UPDATE check_list_item SET options = (coalesce(nullif(options, ''), '{}')::jsonb || '{"required": true}'::jsonb)::text
 WHERE template_id IN (SELECT id FROM v2_forms)
   AND label_fr IN ('Informations générales : Matricule / N° de série', 'Informations générales : Fabricant')
   AND coalesce(nullif(options, ''), '{}')::jsonb -> 'required' IS DISTINCT FROM 'true'::jsonb;

-- 3. « N° de commande » becomes « N° de commande / OT » (CR 30/11 #18)
UPDATE check_list_item SET label_fr = 'Informations générales : N° de commande / OT'
 WHERE template_id IN (SELECT id FROM v2_forms) AND label_fr = 'Informations générales : N° de commande';

-- 4. the geometric checks: one value each, « Valeur max » (Zaref 02/12 #7, #8)
UPDATE check_list_item SET options = (coalesce(nullif(options, ''), '{}')::jsonb || '{"maxReadings": 1}'::jsonb)::text
 WHERE template_id IN (SELECT id FROM v2_forms)
   AND answer_type = 'MEASURE' AND label_fr LIKE 'Contrôles géométriques > %'
   AND coalesce(nullif(options, ''), '{}')::jsonb -> 'maxReadings' IS DISTINCT FROM '1'::jsonb;

-- 5. « Synthèse des pièces » becomes « Pièces à changer », the whole section (Zaref 02/12 #10)
UPDATE check_list_item SET label_fr = 'Pièces à changer : ' || substr(label_fr, length('Synthèse des pièces : ') + 1)
 WHERE template_id IN (SELECT id FROM v2_forms) AND label_fr LIKE 'Synthèse des pièces : %';

-- 6. the assembly report (RASSN-02): the « Pompe assemblée » photo becomes the last step (CR 01/12 #1).
--    Every other question keeps its order
UPDATE check_list_item i SET position = r.new_position
  FROM (SELECT id, row_number() OVER (PARTITION BY template_id
                                      ORDER BY (label_fr LIKE 'Pompe assemblée : %'), position) AS new_position
          FROM check_list_item
         WHERE template_id IN (SELECT id FROM check_list_template WHERE lower(title) LIKE 'rapport d''assemblage%')) r
 WHERE i.id = r.id AND i.position <> r.new_position;

-- 7. the task history's new event, EDITED (« Modifier le rapport »): the column's old restriction doesn't know it.
--    Same fix as forms/server_db_check.sql prints: the restriction goes (Hibernate doesn't recreate it)
DO $$
DECLARE c record;
BEGIN
  FOR c IN SELECT conname FROM pg_constraint
            WHERE conrelid = to_regclass('task_event') AND contype = 'c'
              AND position('(event_type)::text' in pg_get_constraintdef(oid)) > 0
              AND position('''EDITED''::' in pg_get_constraintdef(oid)) = 0
  LOOP
    EXECUTE format('ALTER TABLE task_event DROP CONSTRAINT %I', c.conname);
    RAISE NOTICE 'task_event: constraint % dropped (EDITED)', c.conname;
  END LOOP;
END $$;

COMMIT;
