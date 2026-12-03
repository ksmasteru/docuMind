package com.docuMind.backend.services;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.stream.Stream;

import org.junit.jupiter.api.Test;

import com.docuMind.backend.model.ExpertiseReportV2;
import com.docuMind.backend.model.FormCreationDto;
import com.docuMind.backend.model.enums.AnswerType;
import com.docuMind.backend.model.enums.ChecklistType;
import com.docuMind.backend.model.enums.FormLayout;
import com.docuMind.backend.model.enums.UserRole;
import com.fasterxml.jackson.databind.ObjectMapper;

import jakarta.validation.ConstraintViolation;
import jakarta.validation.Validation;
import jakarta.validation.Validator;

// The form files scripts/init-server.sh posts (forms/quality/, forms/workshop/, forms/hse/): each one must be accepted by
// POST /api/v1/forms/, so they are read here as the server reads them, then checked like it does
// (FormCreationDto's constraints, then StructuredAnswers.checkOptions for every question)
class FormFilesTest {

    private static final Path FORMS = Path.of("..", "forms");
    private final ObjectMapper mapper = new ObjectMapper();
    private final StructuredAnswers answers = new StructuredAnswers(mapper);

    private List<Path> formFiles() throws IOException
    {
        List<Path> files = new ArrayList<>();
        for (String folder : List.of("quality", "workshop", "hse"))
            try (Stream<Path> listed = Files.list(FORMS.resolve(folder))) {
                listed.filter(p -> p.toString().endsWith(".json")).sorted().forEach(files::add);
            }
        return files;
    }

    private FormCreationDto read(Path file) throws IOException
    {
        return mapper.readValue(file.toFile(), FormCreationDto.class);
    }

    @Test
    void everyFormFileIsAcceptedByTheServer() throws IOException
    {
        Validator validator = Validation.buildDefaultValidatorFactory().getValidator();
        List<Path> files = formFiles();
        assertEquals(14, files.size(), "8 quality forms, the assembly report and 5 HSE forms: " + files);
        for (Path file : files)
        {
            FormCreationDto form = read(file);
            Set<ConstraintViolation<FormCreationDto>> violations = validator.validate(form);
            assertTrue(violations.isEmpty(), file.getFileName() + ": " + violations);
            int position = 0;
            for (FormCreationDto.FormItem item : form.items())
                answers.checkOptions(item.answerType(), item.options(), ++position);
        }
    }

    // 21 November 2026: technicians fill the control sheets too (plan_forms_technician_assembly.md)
    @Test
    void theControlSheetsAreFilledByQualityAndTechnicians() throws IOException
    {
        int sheets = 0;
        for (Path file : formFiles())
        {
            FormCreationDto form = read(file);
            if (form.paperReference() == null
                    || !(form.paperReference().startsWith("EN-PFD-MIC") || form.paperReference().equals("EN-CPE-QU-01")))
                continue;
            sheets++;
            assertTrue(form.fillRoles().containsAll(List.of(UserRole.QUALITY, UserRole.USER)), file.getFileName() + ": " + form.fillRoles());
        }
        assertEquals(4, sheets);
    }

    @Test
    void theAssemblyReportIsATechniciansV2Report() throws IOException
    {
        FormCreationDto form = read(FORMS.resolve("workshop/RASSN-02_rapport_assemblage_pompe.json"));
        assertTrue(StructuredAnswers.isV2(form.title()), "opened by the section wizard, printed by the v2 PDF");
        assertEquals("ASSEMBLAGE", ExpertiseReportV2.kindOf(form.title()));
        assertEquals(List.of(UserRole.USER), form.fillRoles());
        assertFalse(form.readRoles().contains(UserRole.USER));
        // the report's equipment and date come from the form
        long metas = form.items().stream().filter(i -> i.options() != null && i.options().has("meta")).count();
        assertEquals(2, metas);
        // every conformity and every check: critical, so « Non conforme » needs a remark and makes the report non conforme
        assertTrue(form.items().stream()
                .filter(i -> i.options() != null && i.options().path("remark").asBoolean(false))
                .allMatch(FormCreationDto.FormItem::critical));
    }

    // 3 December 2026: PHOVA's safety sheets (plan_formulaires_hse.md). The rapports server has only ADMIN, MANAGER
    // and USER: each form is filled by technicians and managers there, and read by the manager
    @Test
    void theHseFormsAreFilledByTechniciansAndManagers() throws IOException
    {
        for (String name : List.of("checklist_pont_roulant", "checklist_gerbeur", "checklist_meuleuse", "permis_de_feu",
                "sor_safety_observation_report"))
        {
            FormCreationDto form = read(FORMS.resolve("hse/" + name + ".json"));
            assertTrue(form.fillRoles().containsAll(List.of(UserRole.USER, UserRole.MANAGER, UserRole.HSE)), name);
            assertTrue(form.readRoles().containsAll(List.of(UserRole.MANAGER, UserRole.HSE)), name);
            if (name.startsWith("checklist_"))
            {
                // the original checklist sheet: every point Bon / Mauvais, the safety points critical
                assertEquals(null, form.layout(), name);
                assertTrue(form.items().stream().allMatch(i -> i.answerType() == AnswerType.BON_MAUVAIS), name);
                assertTrue(form.items().stream().anyMatch(FormCreationDto.FormItem::critical), name);
            }
            else
            {
                // the section wizard: its equipment and date come from the form
                assertEquals(FormLayout.CONTROL_SHEET, form.layout(), name);
                assertEquals(List.of("equipment", "inspectionDate"), form.items().stream()
                        .filter(i -> i.options() != null && i.options().has("meta"))
                        .map(i -> i.options().get("meta").asText()).sorted().toList(), name);
            }
        }
        FormCreationDto crane = read(FORMS.resolve("hse/checklist_pont_roulant.json"));
        assertEquals("Checklist du pont roulant", crane.title(), "the old form's title: a server that has it leaves it alone");
        assertEquals(16, crane.items().size());
        assertTrue(crane.items().stream().allMatch(i -> i.labelAr() != null && !i.labelAr().isBlank()), "the sheet's Arabic");
        assertEquals(ChecklistType.PERMIT, read(FORMS.resolve("hse/permis_de_feu.json")).type());
    }
}
