package com.docuMind.backend.services;

import java.util.ArrayList;
import java.util.List;

import java.sql.SQLException;

import org.springframework.core.NestedExceptionUtils;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;

import com.docuMind.backend.exception.FormAlreadyExistException;
import com.docuMind.backend.exception.FormInUseException;
import com.docuMind.backend.exception.FormNotFoundException;
import com.docuMind.backend.exception.InvalidFormException;
import com.docuMind.backend.model.CheckListItem;
import com.docuMind.backend.model.CheckListTemplate;
import com.docuMind.backend.model.FormCreationDto;
import com.docuMind.backend.model.FormCreationDto.FormItem;
import com.docuMind.backend.model.User;
import com.docuMind.backend.model.enums.UserRole;
import com.docuMind.backend.repository.CheckListTemplateRepository;
import com.docuMind.backend.repository.SubmissionRepository;
import com.docuMind.backend.repository.TaskRepository;
import com.docuMind.backend.repository.UserRepository;
import com.docuMind.backend.model.FormOptionsResponse;
import com.docuMind.backend.model.InspectionFormResponse;

import jakarta.transaction.Transactional;

@Service
public class CheckListTemplateService{

    private final CheckListTemplateRepository checkListTemplateRepository;
    private final SubmissionRepository submissionRepository;
    // the questions' options (choices, units…) of the v2 expertise reports
    private final StructuredAnswers structuredAnswers;
    // the caller's role: a form names the roles that may fill it (CheckListTemplate.fillRoles)
    private final UserRepository userRepository;
    // a task names the form its technician fills, whatever roles the form names: a manager assigns any report
    private final TaskRepository taskRepository;

    // who sends tasks with a report to fill: the manager, the Pumps Maintenance Lead (step 7 / 15), an admin
    private static final java.util.Set<UserRole> TASK_SENDERS = java.util.EnumSet.of(UserRole.MANAGER, UserRole.ADMIN, UserRole.WORKSHOP_LEAD);

    public CheckListTemplateService(CheckListTemplateRepository checkListTemplateRepository,
                                    SubmissionRepository submissionRepository, StructuredAnswers structuredAnswers,
                                    UserRepository userRepository, TaskRepository taskRepository)
    {
        this.taskRepository = taskRepository;
        this.checkListTemplateRepository = checkListTemplateRepository;
        this.submissionRepository = submissionRepository;
        this.structuredAnswers = structuredAnswers;
        this.userRepository = userRepository;
    }

    // the role of the user with this email, null if unknown (then only the forms open to every role)
    private UserRole roleOf(String userId)
    {
        return userRepository.findByEmail(userId).map(User::getRole).orElse(null);
    }

    // Who may fill a form (plan_rapports_platform.md, « a manager assigns any report »): the roles the form names
    // (fillRoles), and the technician a task names it for, whatever those roles are.
    //   mayOpen  the form's page: his role may, or one of his tasks names it (the page only knows the form)
    //   mayFill  sending or previewing a report: his role may, or the task it answers (taskId) is his and names
    //            this form. A report without a task: his role only
    //            A manager opens any form: he fills an expertise report's « Informations générales » when he sends
    //            it, and rewrites a report he reviews (« Modifier le rapport »)
    public boolean mayOpen(CheckListTemplate template, String userId)
    {
        return template.canFill(roleOf(userId)) || roleOf(userId) == com.docuMind.backend.model.enums.UserRole.MANAGER
            || taskRepository.existsByTechnicianEmailAndTemplateId(userId, template.getId());
    }

    public boolean mayFill(CheckListTemplate template, String userId, String taskId)
    {
        if (template.canFill(roleOf(userId)))
            return true;
        if (taskId == null || taskId.isBlank())
            return false;
        return taskRepository.findById(taskId.strip())
            .filter(task -> userId.equals(task.getTechnicianEmail()) && template.getId().equals(task.getTemplateId()))
            .isPresent();
    }

    // deletes a form (and its questions, via cascade) by id.
    // 404 if no form has this id; 409 if submissions already answer it, since
    // CheckListSubmission.template_id is a non-null FK and the delete would fail anyway.
    @Transactional
    public void deleteForm(String id)
    {
        CheckListTemplate template = checkListTemplateRepository.findById(id)
                .orElseThrow(() -> new FormNotFoundException("no form with id " + id));

        if (submissionRepository.existsByTemplate_Id(id))
            throw new FormInUseException("form " + id + " has submissions and can't be deleted");

        checkListTemplateRepository.delete(template);
    }

    // gets the an active form with the path variable label.
    // !!!TO IMPLEMENT : The page first shows the list of active forms, and the user picks one, which gives you its id. 
    // A form the caller's role may not fill is "not found", like an unknown id: the quality control
    // sheets stay out of the technicians' reach.
    public InspectionFormResponse getInspectionForm(String id, String userId)
    {
        // if no form has this id, FormNotFoundException → 404 (see GlobalExceptionHandler)
        CheckListTemplate fetchedTemplate = checkListTemplateRepository.findById(id)
                .filter(t -> mayOpen(t, userId))
                .orElseThrow(() -> new FormNotFoundException("no form with id " + id));

        // a record is built once, with all its values: build the question list first
        List<InspectionFormResponse.QuestionItem> items = new ArrayList<>();
        for (CheckListItem question : fetchedTemplate.getQuestions())
        {
            items.add(new InspectionFormResponse.QuestionItem(question.getId(), question.getPosition(),
                        question.getLabelAr(), question.getLabelFr(), question.isCritical(),
                        question.getAnswerType(), question.getOptions() == null ? null : structuredAnswers.readOptions(question.getOptions())));
        }
        return new InspectionFormResponse(fetchedTemplate.getId(), fetchedTemplate.getTitle(),
                    fetchedTemplate.getCheckListType(), fetchedTemplate.getVersion(),
                    fetchedTemplate.getInstructions(), items,
                    fetchedTemplate.getLayout(), fetchedTemplate.getPaperReference());
    }

    // input -- > output
    // take some kind of data dto --> save it to database as a template -- return a response.
    // repsonse should be like created, rejected : lets start with boolean.
    // create a new form
    // lets' do an initla check outside this function that checks the data intergrity
    // here only valid forms enter
    public String createNewForm(FormCreationDto newForm)
    {
        // new kind of form(checkList)
        // first check if a form with same name and version exist
        // how do we fix this issue ?
        // only one form with the same name should be live
        // we simply check if a form  with the same name exist and active.
        boolean templateExist = checkListTemplateRepository.existsByTitleAndActiveTrue(newForm.title());
        if (templateExist)
            throw new FormAlreadyExistException("an active form is already called \"" + newForm.title() + "\"");
        
        CheckListTemplate template = new CheckListTemplate();
        
        // what should check data integrity ?
        
        template.setTitle(newForm.title());
        template.setCheckListType(newForm.type());
        template.setInstructions(newForm.instructions());
        template.setLayout(newForm.layout());
        template.setPaperReference(blankToNull(newForm.paperReference()));
        template.setPaperEdition(blankToNull(newForm.paperEdition()));
        template.setPaperDate(blankToNull(newForm.paperDate()));
        template.setFillRoles(newForm.fillRoles());
        template.setReadRoles(newForm.readRoles());

        // getting the items out of newForm
        List <FormItem> formItems = newForm.items();
        
        // transform them into CheckListItem
        List <CheckListItem> checkListItems = new ArrayList<>();
        int position = 0;
        for (FormItem item : formItems)
        {
            position++;
            CheckListItem newItem = new CheckListItem();
            // what the answer type needs (choices, unit…), checked now so a report can't meet a broken question
            newItem.setOptions(structuredAnswers.checkOptions(item.answerType(), item.options(), position));
            newItem.setLabelAr(item.labelAr());
            newItem.setLabelFr(item.labelFr());
            newItem.setCritical(item.critical());
            newItem.setAnswerType(item.answerType());
            newItem.setTemplate(template);
            checkListItems.add(newItem);
        }

        //brit n add questrion fl l forms , 5assni nsawb CheckListItem
        template.setQuestions(checkListItems);
        int nextVersion = checkListTemplateRepository
                            .findTopByTitleOrderByVersionDesc(newForm.title())
                            .map(t -> t.getVersion() + 1)
                            .orElse(1);
        template.setVersion(nextVersion);

        try {
            return checkListTemplateRepository.saveAndFlush(template).getId();
        }       
        catch (DataIntegrityViolationException e) {
            // only a duplicate (title, version) is "already exists": two forms created at the same time.
            // Anything else the database refuses keeps its real cause, as a 400
            if (isUniqueViolation(e))
                throw new FormAlreadyExistException("form already exists: " + template.getTitle()
                    + " v" + template.getVersion());
            throw new InvalidFormException("the form could not be saved: "
                + NestedExceptionUtils.getMostSpecificCause(e).getMessage());
        }

    }

    // the active forms the caller's role may fill (the Formulaires page)
    public FormOptionsResponse getFormOptions(String userId)
    {
        UserRole role = roleOf(userId);
        return options(checkListTemplateRepository.findByActiveTrue().stream()
                .filter(t -> t.canFill(role))
                .toList());
    }

    // every active form, for whoever sends a task with a report to fill (« Assigner une tâche », the Pumps
    // Maintenance Lead's step 7 / 15): a manager assigns any report, the task lets the technician fill it.
    // 403 for the other roles
    public FormOptionsResponse getTaskFormOptions(String userId)
    {
        if (!TASK_SENDERS.contains(roleOf(userId)))
            throw new AccessDeniedException("only the roles that send tasks list the forms to assign");
        return options(checkListTemplateRepository.findByActiveTrue());
    }

    private static FormOptionsResponse options(List<CheckListTemplate> forms)
    {
        List<FormOptionsResponse.FormOptionItem> items = new ArrayList<>();
        for (CheckListTemplate form : forms)
        {
            items.add(new FormOptionsResponse.FormOptionItem(form.getCheckListType(), 
                    form.getTitle(), form.getId(), form.getLayout()));
        }
        FormOptionsResponse response = new FormOptionsResponse(items, items.size());
        return response;
    }

    // PostgreSQL's unique_violation (SQLState 23505), wherever it sits in the cause chain
    private static boolean isUniqueViolation(Throwable e)
    {
        for (Throwable t = e; t != null; t = t.getCause())
            if (t instanceof SQLException sql && "23505".equals(sql.getSQLState()))
                return true;
        return false;
    }

    private static String blankToNull(String text)
    {
        return text == null || text.isBlank() ? null : text.strip();
    }
}
