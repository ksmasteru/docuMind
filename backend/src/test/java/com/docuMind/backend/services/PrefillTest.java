package com.docuMind.backend.services;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.LinkedHashMap;
import java.util.Map;

import org.junit.jupiter.api.Test;

import com.docuMind.backend.exception.InvalidResponseException;
import com.docuMind.backend.model.CheckListItem;
import com.docuMind.backend.model.CheckListTemplate;
import com.docuMind.backend.model.enums.AnswerType;

// The « Informations générales » the manager fills in when he sends an expertise report (meeting of 02/12/2026,
// TaskService.normalizePrefill): only that page's text and date questions, only on an expertise report
class PrefillTest {

    private static CheckListItem question(String id, String label, AnswerType type)
    {
        CheckListItem item = new CheckListItem();
        item.setId(id);
        item.setPosition(Integer.parseInt(id.substring(1)));
        item.setLabelFr(label);
        item.setAnswerType(type);
        return item;
    }

    private static CheckListTemplate form(String title)
    {
        CheckListTemplate form = new CheckListTemplate();
        form.setId("F1");
        form.setTitle(title);
        form.addQuestion(question("q1", "Informations générales : Client", AnswerType.TEXT));
        form.addQuestion(question("q2", "Informations générales : Matricule / N° de série", AnswerType.TEXT));
        form.addQuestion(question("q3", "Informations générales : Date de réception", AnswerType.DATE));
        form.addQuestion(question("q4", "Inspection des pièces > Roue : Commentaire", AnswerType.TEXT));
        form.addQuestion(question("q5", "Pompe réceptionnée : Photos", AnswerType.IMAGE));
        return form;
    }

    private static Map<String, String> values(String... pairs)
    {
        Map<String, String> out = new LinkedHashMap<>();
        for (int i = 0; i < pairs.length; i += 2) out.put(pairs[i], pairs[i + 1]);
        return out;
    }

    @Test
    void keepsTheGeneralInformationFilledIn()
    {
        CheckListTemplate expertise = form("Rapport d'expertise V2 (complet)");
        // a blank value is left out before anything else (even for a question the form doesn't have)
        String json = TaskService.normalizePrefill(values("q1", " OCP S.A ", "q2", "11251130", "q3", "2026-12-01", "q9", null), expertise);
        Map<String, String> read = TaskService.readPrefill(json);
        assertEquals("OCP S.A", read.get("q1"), "trimmed");
        assertEquals("11251130", read.get("q2"));
        assertEquals("2026-12-01", read.get("q3"));
        // the blank ones are left out; nothing at all: no prefill
        assertNull(TaskService.normalizePrefill(values("q1", "  "), expertise));
        assertNull(TaskService.normalizePrefill(Map.of(), expertise));
        assertTrue(TaskService.readPrefill(null).isEmpty());
    }

    @Test
    void refusesAnythingElse()
    {
        CheckListTemplate expertise = form("Rapport d'expertise V2 (complet)");
        // a part's comment, a photo, a question of no form
        assertThrows(InvalidResponseException.class, () -> TaskService.normalizePrefill(values("q4", "RAS"), expertise));
        assertThrows(InvalidResponseException.class, () -> TaskService.normalizePrefill(values("q5", "img"), expertise));
        assertThrows(InvalidResponseException.class, () -> TaskService.normalizePrefill(values("q9", "x"), expertise));
        // a date that isn't one, a value too long
        assertThrows(InvalidResponseException.class, () -> TaskService.normalizePrefill(values("q3", "01/12/2026"), expertise));
        assertThrows(InvalidResponseException.class, () -> TaskService.normalizePrefill(values("q1", "x".repeat(256)), expertise));
        // another form than an expertise report (the assembly report, a control sheet)
        assertThrows(InvalidResponseException.class,
                () -> TaskService.normalizePrefill(values("q1", "OCP"), form("Rapport d'assemblage pompe")));
    }
}
