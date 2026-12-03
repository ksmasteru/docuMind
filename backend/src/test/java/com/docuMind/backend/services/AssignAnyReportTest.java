package com.docuMind.backend.services;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import java.util.List;
import java.util.Optional;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.context.ApplicationEventPublisher;

import com.docuMind.backend.exception.FormNotFoundException;
import com.docuMind.backend.model.CheckListTemplate;
import com.docuMind.backend.model.FormOptionsResponse;
import com.docuMind.backend.model.TaskModel;
import com.docuMind.backend.model.User;
import com.docuMind.backend.model.enums.TaskStatus;
import com.docuMind.backend.model.enums.UserRole;
import com.docuMind.backend.repository.CheckListTemplateRepository;
import com.docuMind.backend.repository.FormDraftRepository;
import com.docuMind.backend.repository.SubmissionRepository;
import com.docuMind.backend.repository.TaskEventRepository;
import com.docuMind.backend.repository.TaskRepository;
import com.docuMind.backend.repository.UserRepository;
import com.fasterxml.jackson.databind.ObjectMapper;

// The manager may assign any report, even one his own role can't fill (the assembly report RASSN-02,
// filled by technicians and Quality), and the technician given it may open it and send it.
class AssignAnyReportTest {

    private static final String MANAGER = "manager@phova.com";
    private static final String TECHNICIAN = "tech@phova.com";
    private static final String QUALITY = "quality@phova.com";

    private CheckListTemplateRepository templates;
    private TaskRepository tasks;
    private UserRepository users;
    private CheckListTemplateService forms;
    private TaskService taskService;

    private CheckListTemplate assembly;
    private CheckListTemplate expertise;
    private CheckListTemplate controlSheet;

    private static CheckListTemplate form(String id, String title, List<UserRole> fillRoles)
    {
        CheckListTemplate form = new CheckListTemplate();
        form.setId(id);
        form.setTitle(title);
        form.setActive(true);
        form.setFillRoles(fillRoles);
        return form;
    }

    private void user(String email, UserRole role)
    {
        when(users.findByEmail(email)).thenReturn(Optional.of(new User(email, email, "x", role)));
    }

    @BeforeEach
    void setUp()
    {
        templates = mock(CheckListTemplateRepository.class);
        tasks = mock(TaskRepository.class);
        users = mock(UserRepository.class);
        forms = new CheckListTemplateService(templates, mock(SubmissionRepository.class),
                new StructuredAnswers(new ObjectMapper()), users, tasks);
        taskService = new TaskService(tasks, mock(TaskEventRepository.class), mock(UserService.class), templates,
                mock(ApplicationEventPublisher.class), mock(FormDraftRepository.class),
                mock(SubmissionRepository.class), users, mock(SignatureService.class));

        // the assembly report: technicians and Quality; an expertise report: every role; a control sheet: Quality
        assembly = form("asm", "Rapport d'assemblage pompe", List.of(UserRole.USER, UserRole.QUALITY));
        expertise = form("exp", "Rapport d'expertise V2 (montage)", null);
        controlSheet = form("ctl", "Fiche de contrôle", List.of(UserRole.QUALITY));
        when(templates.findByActiveTrue()).thenReturn(List.of(assembly, expertise, controlSheet));
        when(templates.findById("asm")).thenReturn(Optional.of(assembly));
        when(templates.findById("ctl")).thenReturn(Optional.of(controlSheet));

        user(MANAGER, UserRole.MANAGER);
        user(TECHNICIAN, UserRole.USER);
        user(QUALITY, UserRole.QUALITY);
    }

    private static List<String> titles(FormOptionsResponse response)
    {
        return response.FormItem().stream().map(FormOptionsResponse.FormOptionItem::title).toList();
    }

    @Test
    void aNewOrderListsEveryActiveFormForTheManager()
    {
        assertEquals(List.of("Rapport d'assemblage pompe", "Rapport d'expertise V2 (montage)", "Fiche de contrôle"),
                titles(forms.getFormOptions(MANAGER, true)));
    }

    @Test
    void withoutTheFlagTheManagerSeesTheFormsHeMayFill()
    {
        assertEquals(List.of("Rapport d'expertise V2 (montage)"), titles(forms.getFormOptions(MANAGER, false)));
    }

    @Test
    void theFlagChangesNothingForTheOtherRoles()
    {
        assertEquals(List.of("Rapport d'assemblage pompe", "Rapport d'expertise V2 (montage)"),
                titles(forms.getFormOptions(TECHNICIAN, true)));
        assertEquals(List.of("Rapport d'assemblage pompe", "Rapport d'expertise V2 (montage)", "Fiche de contrôle"),
                titles(forms.getFormOptions(QUALITY, true)));
    }

    @Test
    void aTechnicianOpensTheFormHisOpenTaskAsksFor()
    {
        when(tasks.existsByTechnicianEmailAndTemplateIdAndStatusIn(eq(TECHNICIAN), eq("ctl"), any()))
                .thenReturn(true);
        assertEquals("Fiche de contrôle", forms.getInspectionForm("ctl", TECHNICIAN).title());
    }

    @Test
    void withoutSuchATaskTheFormStaysOutOfHisReach()
    {
        when(tasks.existsByTechnicianEmailAndTemplateIdAndStatusIn(anyString(), anyString(), any()))
                .thenReturn(false);
        assertThrows(FormNotFoundException.class, () -> forms.getInspectionForm("ctl", TECHNICIAN));
        // a form his role may fill opens without a task
        assertEquals("Rapport d'assemblage pompe", forms.getInspectionForm("asm", TECHNICIAN).title());
    }

    private void task(String id, String technician, String templateId, TaskStatus status)
    {
        TaskModel task = new TaskModel();
        task.setId(id);
        task.setTechnicianEmail(technician);
        task.setTemplateId(templateId);
        task.setStatus(status);
        when(tasks.findById(id)).thenReturn(Optional.of(task));
    }

    @Test
    void heSendsTheReportOfHisOpenTask()
    {
        for (TaskStatus open : List.of(TaskStatus.ASSIGNED, TaskStatus.STARTED, TaskStatus.BLOCKED, TaskStatus.RETURNED))
        {
            task("t1", TECHNICIAN, "ctl", open);
            assertTrue(taskService.isAssignedForm("t1", TECHNICIAN, "ctl"), open.name());
            assertTrue(taskService.isAssignedForm(" t1 ", TECHNICIAN, "ctl"), "the task id is trimmed");
        }
    }

    @Test
    void notAnotherFormNorAnotherOnesTaskNorAClosedOne()
    {
        task("t1", TECHNICIAN, "ctl", TaskStatus.STARTED);
        assertFalse(taskService.isAssignedForm("t1", TECHNICIAN, "asm"), "the task asks for another form");
        assertFalse(taskService.isAssignedForm("t1", "other@phova.com", "ctl"), "someone else's task");
        assertFalse(taskService.isAssignedForm(null, TECHNICIAN, "ctl"), "no task");
        assertFalse(taskService.isAssignedForm("  ", TECHNICIAN, "ctl"), "no task");
        assertFalse(taskService.isAssignedForm("unknown", TECHNICIAN, "ctl"), "unknown task");
        for (TaskStatus closed : List.of(TaskStatus.SUBMITTED, TaskStatus.APPROVED, TaskStatus.CANCELED,
                TaskStatus.DECLINED, TaskStatus.REJECTED))
        {
            task("t2", TECHNICIAN, "ctl", closed);
            assertFalse(taskService.isAssignedForm("t2", TECHNICIAN, "ctl"), closed.name());
        }
    }
}
