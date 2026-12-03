package com.docuMind.backend.services;

import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Map;
import java.util.LinkedHashMap;
import java.util.HashMap;
import java.util.Arrays;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Objects;
import java.util.Set;
import java.util.stream.Collectors;

import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;


import com.docuMind.backend.exception.CommentRequiredException;
import com.docuMind.backend.exception.FormNotActiveException;
import com.docuMind.backend.exception.FormNotFoundException;
import com.docuMind.backend.exception.ImageAlreadyAttachedException;
import com.docuMind.backend.exception.ImageNotFoundException;
import com.docuMind.backend.exception.IncompleteAnswersException;
import com.docuMind.backend.exception.InvalidAnswerSizeException;
import com.docuMind.backend.exception.InvalidResponseException;
import com.docuMind.backend.exception.SubmissionNotFoundException;
import com.docuMind.backend.model.CheckListAnswer;
import com.docuMind.backend.model.CheckListItem;
import com.docuMind.backend.model.CheckListSubmission;
import com.docuMind.backend.model.CheckListTemplate;
import com.docuMind.backend.model.ExpertiseReport;
import com.docuMind.backend.model.ExpertiseReportV2;
import com.docuMind.backend.model.ImageEntity;
import com.docuMind.backend.model.SubmissionReport;
import com.docuMind.backend.model.SubmissionRequest;
import com.docuMind.backend.model.SubmissionRequest.AnswerItem;
import com.docuMind.backend.model.SubmissionResponse;
import com.docuMind.backend.model.TaskEvent;
import com.docuMind.backend.model.FormDraft;
import com.docuMind.backend.model.enums.TaskStatus;
import com.docuMind.backend.model.User;
import com.docuMind.backend.model.enums.AnswerType;
import com.docuMind.backend.model.enums.FormLayout;
import com.docuMind.backend.model.enums.UserRole;
import com.docuMind.backend.model.enums.SubmissionStatus;
import com.docuMind.backend.model.enums.WorkshopStep;
import com.docuMind.backend.repository.CheckListTemplateRepository;
import com.docuMind.backend.repository.SubmissionRepository;
import com.docuMind.backend.repository.FormDraftRepository;
import com.docuMind.backend.repository.TeamRepository;
import com.docuMind.backend.repository.UserRepository;

import jakarta.transaction.Transactional;

@Service
@Transactional
public class SubmissionService {

    // rejection happens when not all questions are answered
    // NON_CONFORME : A CRTICAL SECTION IS MAUVAIS
    // saves and reads submissions (answers are saved by cascade)
    private final SubmissionRepository submissionRepository;

    // needed to load the template being answered and its questions (checks ① to ④)
    private final CheckListTemplateRepository checkListTemplateRepository;

    // the inspector's name on the PDF (a submission only keeps their email)
    private final UserRepository userRepository;

    private final ImageService imageService;

    // moves the task a report answers to SUBMITTED
    private final TaskService taskService;

    // PDF dates are written like on the paper sheets, in the sites' time: the server may
    // run in UTC (Docker), which would put "submitted at" an hour off in Morocco.
    private static final DateTimeFormatter DAY = DateTimeFormatter.ofPattern("dd/MM/yyyy");
    private static final DateTimeFormatter DAY_TIME = DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm");
    private static final ZoneId SITE_ZONE = ZoneId.of("Africa/Casablanca");

    // the v2 expertise reports' answers: choices, readings, photos with titles, added parts
    private final StructuredAnswers structuredAnswers;

    // the form's draft goes once the report is sent (form-draft-persistence.md)
    private final FormDraftRepository formDraftRepository;

    // the code and content fingerprint behind each report's QR code
    private final ReportVerification reportVerification;

    // the manager of the author's team reads his reports (the technician's profile, TeamService)
    private final TeamRepository teamRepository;

    // the report platform: a technician's report sent without a task goes to his manager (plan_rapports_platform.md)
    private final OwnReportService ownReportService;

    // who may fill a form: its roles, or the technician a task names it for (a manager assigns any report)
    private final CheckListTemplateService checkListTemplateService;

    public SubmissionService(SubmissionRepository submissionRepository,
                             CheckListTemplateRepository checkListTemplateRepository,
                             UserRepository userRepository,
                            ImageService imageService,
                            TaskService taskService,
                            StructuredAnswers structuredAnswers,
                            FormDraftRepository formDraftRepository,
                            ReportVerification reportVerification,
                            TeamRepository teamRepository,
                            OwnReportService ownReportService,
                            CheckListTemplateService checkListTemplateService)
    {
        this.checkListTemplateService = checkListTemplateService;
        this.ownReportService = ownReportService;
        this.reportVerification = reportVerification;
        this.teamRepository = teamRepository;
        this.structuredAnswers = structuredAnswers;
        this.formDraftRepository = formDraftRepository;
        this.submissionRepository = submissionRepository;
        this.checkListTemplateRepository = checkListTemplateRepository;
        this.userRepository = userRepository;
        this.imageService = imageService;
        this.taskService = taskService;
    }

    // The PDF's content for a saved submission. Rebuilt on every call: nothing about the PDF
    // is stored. Readable by its author, and by the manager of the task it answers (to review it).
    public SubmissionReport getReport(String submissionId, String userId)
    {
        CheckListSubmission submission = submissionRepository.findById(submissionId)
                .filter(s -> canRead(s, userId))
                .orElseThrow(() -> new SubmissionNotFoundException("no submission with id " + submissionId));
        return toReport(submission, submission.getId());
    }

    // The reports the caller's role may read because their form says so (CheckListTemplate.readRoles):
    // the control sheets for Quality, Sales and the workshop leads. Every version of those forms, newest
    // report first, the latest 300.
    public List<com.docuMind.backend.model.SharedReport> sharedReports(String userId)
    {
        UserRole role = roleOf(userId);
        List<CheckListTemplate> templates = checkListTemplateRepository.findAll();
        List<String> forms = templates.stream()
                .filter(t -> t.canReadAll(role))
                .map(CheckListTemplate::getId)
                .toList();
        // and the caller's own quality forms, whoever else may read them (a complaint entered by Sales)
        List<String> mine = templates.stream()
                .filter(t -> t.getLayout() == FormLayout.CONTROL_SHEET && !forms.contains(t.getId()))
                .map(CheckListTemplate::getId)
                .toList();
        var page = org.springframework.data.domain.PageRequest.of(0, 300);
        List<CheckListSubmission> found = new ArrayList<>();
        if (!forms.isEmpty())
            found.addAll(submissionRepository.findByTemplate_IdInOrderBySubmittedAtDesc(forms, page));
        if (!mine.isEmpty())
            found.addAll(submissionRepository.findByUserIdAndTemplate_IdInOrderBySubmittedAtDesc(userId, mine, page));
        found.sort(Comparator.comparing(CheckListSubmission::getSubmittedAt, Comparator.nullsLast(Comparator.reverseOrder())));
        Map<String, String> names = new HashMap<>();
        return found.stream().limit(300)
                .map(s -> new com.docuMind.backend.model.SharedReport(
                        s.getId(),
                        s.getTemplate().getTitle(),
                        s.getTemplate().getPaperReference(),
                        s.getEquipment(),
                        s.getInspectionDate() == null ? "" : s.getInspectionDate().format(DAY),
                        names.computeIfAbsent(s.getUserId(), email -> userRepository.findByEmail(email)
                                .map(User::getName).filter(n -> n != null && !n.isBlank()).orElse(email)),
                        s.getSubmittedAt() == null ? "" : s.getSubmittedAt().atZone(SITE_ZONE).format(DAY_TIME),
                        s.getStatus().name(),
                        s.getTemplate().getQuestions().stream().anyMatch(CheckListItem::isCritical)))
                .toList();
    }

    // A report found by the code printed under its QR code, for whoever holds the paper (the public
    // verification page): no reader check, the code is the access. Empty for an unknown code.
    public java.util.Optional<SubmissionReport> getReportByVerificationCode(String code)
    {
        String normalized = ReportVerification.normalize(code);
        if (normalized == null)
            return java.util.Optional.empty();
        return submissionRepository.findByVerificationCode(normalized).map(s -> toReport(s, s.getId()));
    }

    // The report platform (Edition.rapports, OwnReportService): a technician's report sent without a task opens
    // the task he started himself, for his manager; its id. The draft he filled it in, without a task, goes like
    // the one of any report sent without a task (a ticket's goes below, by its id). null: not such a report
    private String ownReport(String userId, CheckListTemplate template, String draftId, String equipment)
    {
        if (!ownReportService.applies(userId))
            return null;
        if ((draftId == null || draftId.isBlank()) && !FormDraftService.isTicket(template, null))
            formDraftRepository.findFirstByUserIdAndTemplateIdAndTaskIdOrderByUpdatedAtDesc(userId, template.getId(), null)
                .ifPresent(formDraftRepository::delete);
        return ownReportService.open(userId, template, equipment);
    }

    // a submission, saved or not (previewReport), as the PDF reads it; id: the reference printed on it
    private SubmissionReport toReport(CheckListSubmission submission, String id)
    {
        return build(submission, id).withReview(reviewOf(submission));
    }

    // What became of a task's report: validated (by whom, when, what is done about a non-conformity),
    // sent back (what to redo) or still waiting, and the task's history. null for a standalone report.
    private SubmissionReport.Review reviewOf(CheckListSubmission submission)
    {
        if (submission.getTaskId() == null || submission.getSubmittedAt() == null)
            return null;
        List<TaskEvent> history = taskService.historyOf(submission.getTaskId());
        if (history.isEmpty())
            return null;
        Set<String> emails = new HashSet<>();
        history.forEach(e -> { emails.add(e.getActorEmail()); if (e.getNewTechnicianEmail() != null) emails.add(e.getNewTechnicianEmail()); });
        Map<String, String> names = new HashMap<>();
        userRepository.findByEmailIn(emails).forEach(u -> names.putIfAbsent(u.getEmail(), u.getName()));
        java.util.function.Function<String, String> nameOf = email -> {
            String name = names.get(email);
            return name == null || name.isBlank() ? email : name;
        };

        List<SubmissionReport.Step> trail = history.stream().map(e -> new SubmissionReport.Step(
                e.getOccurredAt().atZone(SITE_ZONE).format(DAY_TIME), nameOf.apply(e.getActorEmail()),
                stepLabel(e, nameOf), e.getComment())).toList();
        // a version the manager wrote after validating it is validated by that edit: no « Suite donnée » with it
        return TaskService.decisionOn(history, submission.getSubmittedAt())
            .map(d -> new SubmissionReport.Review(d.getToStatus().name(), nameOf.apply(d.getActorEmail()),
                d.getOccurredAt().atZone(SITE_ZONE).format(DAY_TIME),
                d.getEventType() == com.docuMind.backend.model.enums.EventType.EDITED ? null : d.getComment(), trail))
            .orElseGet(() -> new SubmissionReport.Review("PENDING", null, null, null, trail));
    }

    // one step of a task, in the words of the report's page
    private static String stepLabel(TaskEvent e, java.util.function.Function<String, String> nameOf)
    {
        if (e.getNewTechnicianEmail() != null)
            return "Tâche confiée à " + nameOf.apply(e.getNewTechnicianEmail());
        // « Modifier le rapport »: the manager wrote a new version (its comment says which)
        if (e.getEventType() == com.docuMind.backend.model.enums.EventType.EDITED)
            return e.getToStatus() == TaskStatus.APPROVED ? "Rapport modifié et validé par le manager" : "Rapport modifié par le manager";
        if (e.getFromStatus() == null)
            return "Tâche envoyée";
        return switch (e.getToStatus()) {
            case STARTED -> e.getFromStatus() == TaskStatus.RETURNED ? "Reprise pour correction"
                : e.getFromStatus() == TaskStatus.BLOCKED ? "Reprise" : "Tâche acceptée";
            case BLOCKED -> "Mise en attente";
            case DECLINED -> "Refusée par le technicien";
            case SUBMITTED -> "Rapport envoyé";
            case APPROVED -> "Rapport validé";
            case RETURNED -> "Rapport renvoyé pour correction";
            case REJECTED -> "Rapport rejeté";
            case CANCELED -> "Tâche annulée";
            default -> e.getToStatus().name();
        };
    }

    private SubmissionReport build(CheckListSubmission submission, String id)
    {
        CheckListTemplate template = submission.getTemplate();

        // the template expects the rows in sheet order; a renamed part's rows carry its new name
        Map<String, String> partNames = structuredAnswers.readPartNames(submission.getPartNames());
        List<SubmissionReport.ReportRow> rows = submission.getAnswers().stream()
                .sorted(Comparator.comparingInt((CheckListAnswer a) -> a.getItem().getPosition()))
                .map(a -> toReportRow(a, partNames))
                .toList();

        String inspector = userRepository.findByEmail(submission.getUserId())
                .map(User::getName)
                .filter(name -> name != null && !name.isBlank())
                .orElse(submission.getUserId());

        return new SubmissionReport(
                template.getTitle(),
                switch (template.getCheckListType()) {
                    case INSPECTION -> "Inspection";
                    case PERMIT -> "Permis de travail";
                },
                template.getVersion(),
                template.getInstructions(),
                id,
                // « — » for a report about no equipment, like a preview without one
                submission.getEquipment() == null || submission.getEquipment().isBlank() ? "—" : submission.getEquipment(),
                submission.getInspectionDate() == null ? "" : submission.getInspectionDate().format(DAY),
                inspector,
                submission.getSubmittedAt() == null ? "" : submission.getSubmittedAt().atZone(SITE_ZONE).format(DAY_TIME),
                submission.getStatus().name(),
                submission.getRemarks(),
                rows,
                structuredAnswers.readExtraParts(submission.getExtraParts()).stream()
                    .map(part -> {
                        Gallery gallery = gallery(part.photos());
                        return new SubmissionReport.ExtraPart(part.name(), part.findings(), part.comment(),
                                part.recommendation(), gallery.photos(), gallery.captions());
                    })
                    .toList(),
                // a preview isn't saved, so it has no code: its PDF carries no QR code
                submission.getVerificationCode() == null ? null
                    : new SubmissionReport.Verification(ReportVerification.format(submission.getVerificationCode()),
                            reportVerification.urlFor(submission.getVerificationCode())),
                template.getLayout() == FormLayout.CONTROL_SHEET
                    ? new SubmissionReport.Paper(template.getPaperReference(), template.getPaperEdition(), template.getPaperDate(),
                            template.getQuestions().stream().anyMatch(CheckListItem::isCritical))
                    : null);
    }

    // the photos that could be read, as data URIs, and their captions in the same order
    private record Gallery(List<String> photos, List<SubmissionReport.Caption> captions, boolean missing) {}

    private Gallery gallery(List<StructuredAnswers.PhotoRef> refs)
    {
        List<String> photos = new ArrayList<>();
        List<SubmissionReport.Caption> captions = new ArrayList<>();
        for (StructuredAnswers.PhotoRef ref : refs)
        {
            String uri = imageService.getPhotoDataUri(ref.imageId());
            if (uri == null)
                continue;
            photos.add(uri);
            captions.add(new SubmissionReport.Caption(ref.title(), ref.comment()));
        }
        return new Gallery(photos, captions, photos.size() < refs.size());
    }

    // An IMAGE answer's value is its image ids ("id1,id2", or null for no photo): the PDF shows
    // the photos, never the ids. The renderer can't call the authenticated /images endpoint, so
    // each photo goes in as a data URI. A photo that can't be read becomes a note instead of
    // failing the whole PDF.
    // An IMAGE answer is stored as "id1,id2" (old forms) or [{ imageId, title, comment }] (v2); the v2
    // types (choices, readings, parts summary) as JSON, read back as a line of text for the PDF and
    // their structure for the review page (StructuredAnswers.describe).
    private SubmissionReport.ReportRow toReportRow(CheckListAnswer a, Map<String, String> partNames)
    {
        CheckListItem item = a.getItem();
        String value = a.getValue();
        List<String> photos = List.of();
        List<SubmissionReport.Caption> captions = List.of();
        com.fasterxml.jackson.databind.JsonNode data = null;
        AnswerType type = item.getAnswerType();
        if (type == AnswerType.IMAGE)
        {
            Gallery gallery = gallery(structuredAnswers.photoRefs(value));
            photos = gallery.photos();
            captions = gallery.captions();
            value = gallery.missing() ? "Photo non disponible" : null;
        }
        else if (isStructured(type))
        {
            StructuredAnswers.Readable readable = structuredAnswers.describe(item, value);
            value = readable.text();
            data = readable.data();
        }
        String group = item.getOptions() == null ? null : structuredAnswers.readOptions(item.getOptions()).path("group").asText(null);
        return new SubmissionReport.ReportRow(item.getPosition(), StructuredAnswers.renamed(item.getLabelFr(), partNames), item.getLabelAr(),
                item.isCritical(), value, a.getComment(), photos.isEmpty() ? null : photos.get(0), photos,
                type.name(), data, captions, group);
    }

    // the answer types checked and stored by StructuredAnswers (JSON, or the photos' ids)
    private static boolean isStructured(AnswerType type)
    {
        return type != AnswerType.BON_MAUVAIS && type != AnswerType.TEXT;
    }

    // the author, the manager who sent the task this report answers, or, when that task is a
    // workshop intervention's (step 8 / 16), any workshop role: the file goes from one to the next,
    // like the intervention itself (the Chef de projet prices the parts from it).
    // Anyone else gets the same 404 as an unknown id, so ids can't be probed.
    // The task is only looked up when the caller isn't the author.
    private boolean canRead(CheckListSubmission submission, String userId)
    {
        if (submission.getUserId().equals(userId))
            return true;
        // the roles the form lets read every report sent with it (a control sheet: Quality, Sales…)
        if (submission.getTemplate().canReadAll(roleOf(userId)))
            return true;
        // the manager of the author's team: all his technician's reports, whoever assigned the task
        if (teamRepository.isInTeam(userId, submission.getUserId()))
            return true;
        String taskId = submission.getTaskId();
        if (taskId == null)
            return false;
        if (taskService.isTaskManager(taskId, userId))
            return true;
        // any manager: a report waiting for its review can be validated by another one when its
        // sender is away (TaskService.approveTask)
        UserRole role = roleOf(userId);
        if (role == UserRole.MANAGER || role == UserRole.ADMIN)
            return true;
        return taskService.isWorkshopTask(taskId)
            && userRepository.findByEmail(userId)
                .map(user -> user.getRole() != null && !WorkshopStep.forRole(user.getRole()).isEmpty())
                .orElse(false);
    }

    // the role of the user with this email, null if unknown
    private UserRole roleOf(String userId)
    {
        return userRepository.findByEmail(userId).map(User::getRole).orElse(null);
    }

    // only the roles the form names may send it, or see its preview (a control sheet: Quality), and the
    // technician whose task names it: a manager assigns any report (CheckListTemplateService.mayFill)
    private void checkCanFill(CheckListTemplate template, String userId, String taskId)
    {
        if (!checkListTemplateService.mayFill(template, userId, taskId))
            throw new AccessDeniedException("your role can't fill the form " + template.getTitle());
    }

    // The full expertise report is the paper report: much of it can stay empty (a part with no
    // photo, a measure not taken), and so can the v2 reports (a part not inspected, report_ui.md).
    // Every other form needs every answer.
    private static boolean allowsBlank(CheckListTemplate template)
    {
        return ExpertiseReport.isFor(template.getTitle()) || StructuredAnswers.usesV2Answers(template);
    }

    private SubmissionStatus checkSumbSubmissionStatus(SubmissionRequest request, CheckListTemplate template)
    {
        List<CheckListItem> questions = template.getQuestions();
        SubmissionStatus status = SubmissionStatus.CONFORME;
        // gettings answers out of request
        List<AnswerItem> answers = request.answers();

        if (questions.size() != answers.size())
            throw new InvalidAnswerSizeException("expected " + questions.size()
                    + " answers, received " + answers.size());
        // extracting questionsid from request
        List<String> answersId = answers.stream()
                                    .map(q -> q.itemId())
                                    .collect(Collectors.toList());
        
        for (CheckListItem question : questions)
        {
            if (answersId.contains(question.getId()))
            {
                // dependon collect preseving the order.
                int index = answersId.indexOf(question.getId());
                AnswerItem answer = answers.get(index);
                // the v2 types are checked here (choices among the options, readings are numbers…);
                // "{ selected: [] }" counts as blank like an empty text
                StructuredAnswers.Normalized structured = isStructured(question.getAnswerType())
                        ? structuredAnswers.normalize(question, answer.value(), StructuredAnswers.usesV2Answers(template))
                        : null;
                boolean blank = structured != null ? structured.blank()
                        : answer.value() == null || answer.value().isBlank();
                // an empty answer: only where the form allows it, and never for Bon / Mauvais
                if (blank)
                {
                    if (question.getAnswerType() == AnswerType.BON_MAUVAIS || !allowsBlank(template))
                        throw new IncompleteAnswersException("question " + question.getPosition() + " is not answered");
                    // a field the form says is mandatory (« Matricule / N° de série », « Fabricant »)
                    if (structuredAnswers.readOptions(question.getOptions()).path("required").asBoolean(false))
                        throw new IncompleteAnswersException("« " + fieldOf(question.getLabelFr()) + " » est obligatoire (question "
                                + question.getPosition() + ")");
                    continue;
                }
                // a critical choice that says the work isn't right (« Non conforme », « À reprendre »):
                // like a critical Mauvais, it needs a comment and makes the report non conforme.
                // A table's rows carry their own comment column: no comment asked on top
                if (structured != null && structured.nonConforming() && question.isCritical())
                {
                    if (question.getAnswerType() != AnswerType.TABLE && (answer.comment() == null || answer.comment().isBlank()))
                        throw new CommentRequiredException("comment required for question " + question.getPosition());
                    status = SubmissionStatus.NON_CONFORME;
                }
                // now we check if the answer is valid.
                if (question.isCritical() && question.getAnswerType() == AnswerType.BON_MAUVAIS && answer.value().trim().toLowerCase().equals("mauvais"))
                {
                    if (answer.comment() == null || answer.comment().isBlank())
                        throw new CommentRequiredException("comment required for question " + question.getPosition());
                    status = SubmissionStatus.NON_CONFORME;
                }
                // checking the correct type of answer
                AnswerType type = question.getAnswerType();
                if (type.equals(AnswerType.BON_MAUVAIS))
                {
                    if (!answer.value().trim().toLowerCase().equals("bon")
                            && !answer.value().trim().toLowerCase().equals("mauvais"))
                    {
                        throw new InvalidResponseException("invalid answer for question " + question.getPosition()
                                + ": expected BON or MAUVAIS");
                    }
                }
            }
            else
            {
                throw new IncompleteAnswersException("question " + question.getPosition() + " is not answered");
            }
        }
        return status;
    }

    // "Informations générales : Fabricant" → "Fabricant"
    private static String fieldOf(String label)
    {
        int at = label == null ? -1 : label.indexOf(" : ");
        return at == -1 ? label : label.substring(at + 3);
    }

    // A task's report: the « Informations générales » the manager filled in when he sent the task replace
    // whatever was sent for them (the technician's form shows them read-only)
    private SubmissionRequest withPrefill(SubmissionRequest request)
    {
        if (request.taskId() == null || request.taskId().isBlank() || request.answers() == null)
            return request;
        Map<String, String> prefill = taskService.prefillOf(request.taskId().trim());
        if (prefill.isEmpty())
            return request;
        return request.withAnswers(request.answers().stream()
                .map(a -> a != null && prefill.containsKey(a.itemId())
                        ? new AnswerItem(a.itemId(), prefill.get(a.itemId()), a.comment()) : a)
                .toList());
    }

    public SubmissionResponse validateSubmission(SubmissionRequest sent, String userId)
    {
        SubmissionRequest request = withPrefill(sent);
        // get the template these questions are derived from.
        String templateId = request.templateId();

        
        CheckListTemplate template = checkListTemplateRepository.findById(templateId).orElseThrow(
            () -> new FormNotFoundException("no form with id " + templateId)
        );
        if (!template.isActive())
            throw new FormNotActiveException("form " + templateId + " is not active anymore");
        checkCanFill(template, userId, request.taskId());
        
        SubmissionStatus status = this.checkSumbSubmissionStatus(request, template);
        // v2: added parts allowed (the v2 reports only); v2Answers: photos kept with their titles
        boolean v2 = StructuredAnswers.isV2(template.getTitle());
        boolean v2Answers = StructuredAnswers.usesV2Answers(template);

        /*
        List<CheckListItem> questions = template.getQuestions();
        
        List<AnswerItem> answers = request.answers();

        if (questions.size() != answers.size())
            throw new InvalidAnswerSizeException("expected " + questions.size()
                    + " answers, received " + answers.size());
        // extracting questionsid from request
        List<String> answersId = answers.stream()
                                    .map(q -> q.itemId())
                                    .collect(Collectors.toList());
        
        
        for (CheckListItem question : questions)
        {
            if (answersId.contains(question.getId()))
            {
                // dependon collect preseving the order.
                int index = answersId.indexOf(question.getId());
                AnswerItem answer = answers.get(index);
                // now we check if the answer is valid.
                if (question.isCritical() && question.getAnswerType() == AnswerType.BON_MAUVAIS && answer.value().trim().toLowerCase().equals("mauvais"))
                {
                    if (answer.comment() == null || answer.comment().isBlank())
                        throw new CommentRequiredException("comment required for question " + question.getPosition());
                    status = SubmissionStatus.NON_CONFORME;
                }
                // checking the correct type of answer
                AnswerType type = question.getAnswerType();
                if (type.equals(AnswerType.BON_MAUVAIS))
                {
                    if (!answer.value().trim().toLowerCase().equals("bon")
                            && !answer.value().trim().toLowerCase().equals("mauvais"))
                    {
                        throw new InvalidResponseException("invalid answer for question " + question.getPosition()
                                + ": expected BON or MAUVAIS");
                    }
                }
            }
            else
            {
                throw new IncompleteAnswersException("question " + question.getPosition() + " is not answered");
            }
        }
        */
        CheckListSubmission checkListSubmission = new CheckListSubmission();
        
        checkListSubmission.setTemplate(template);
        
        // a report needn't be about one equipment (plan_rapports_platform.md): blank, the column stays NOT NULL
        checkListSubmission.setEquipment(request.equipment() == null ? "" : request.equipment());

        checkListSubmission.setInspectionDate(request.inspectionDate());
        
        checkListSubmission.setUserId(userId);
        
        checkListSubmission.setStatus(status);
        
        checkListSubmission.setRemarks(request.remarks());
        
        // catches the same image sent for two questions (reportId is still null for both)
        Set<String> usedImageIds = new HashSet<>();
        // a report sent back and sent again keeps its photos: the ones of his earlier reports of this task
        String ofTask = (request.taskId() == null || request.taskId().isBlank()) ? null : request.taskId().trim();
        Set<String> earlierReports = ofTask == null ? Set.of()
            : submissionRepository.findByTaskIdInOrderBySubmittedAtAsc(List.of(ofTask)).stream()
                .filter(s -> s.getUserId().equals(userId))
                .map(CheckListSubmission::getId).collect(Collectors.toSet());

        // images used by this submission: attached once the submission has its id
        List<ImageEntity> images = fillAnswers(checkListSubmission, request, template, v2, v2Answers,
                (imageId, where) -> ownImage(imageId, where, userId, usedImageIds, earlierReports));

        String requestedTaskId = (request.taskId() == null || request.taskId().isBlank()) ? null : request.taskId().trim();
        // on the report platform, a technician's report sent without a task goes to his manager: it gets a
        // task he started himself, then goes on as a task's report (submitTask below)
        String taskId = requestedTaskId != null ? requestedTaskId
            : ownReport(userId, template, request.draftId(), checkListSubmission.getEquipment());
        checkListSubmission.setTaskId(taskId);

        checkListSubmission.setVerificationCode(reportVerification.newCode());

        // flushed so the insert runs now and submittedAt is set: the fingerprint covers it.
        // The hash is then written at commit, like the images' reportId below
        submissionRepository.saveAndFlush(checkListSubmission);
        checkListSubmission.setContentHash(reportVerification.fingerprint(checkListSubmission));

        // the report is sent: its draft goes (in this transaction, so a refused report keeps it). A ticket
        // is named by the request (one person may have several of the same form open); else the one draft
        if (request.draftId() != null && !request.draftId().isBlank())
            formDraftRepository.findById(request.draftId().strip())
                    .filter(d -> d.getUserId().equals(userId))
                    .ifPresent(formDraftRepository::delete);
        else if (!FormDraftService.isTicket(template, taskId))
        {
            var draft = formDraftRepository.findFirstByUserIdAndTemplateIdAndTaskIdOrderByUpdatedAtDesc(userId, templateId, taskId);
            String state = request.draftPayload();
            if (taskId != null && state != null && !state.isBlank() && state.length() <= FormDraftService.MAX_PAYLOAD)
            {
                // a task's report may come back to be corrected: the form's state is kept, so it reopens
                // as it was sent. It goes when the task is closed (TaskService.approve, cancelTask)
                FormDraft kept = draft.orElseGet(() -> {
                    FormDraft fresh = new FormDraft();
                    fresh.setUserId(userId);
                    fresh.setTemplateId(templateId);
                    fresh.setTaskId(taskId);
                    return fresh;
                });
                kept.setPayload(state);
                formDraftRepository.save(kept);
            }
            else
                draft.ifPresent(formDraftRepository::delete);
        }

        // a report for a task: check the task and move it to SUBMITTED. After the save because
        // the task keeps the submission's id; a refused task still undoes the save, since both
        // run in this transaction
        if (taskId != null)
            taskService.submitTask(taskId, userId, templateId, checkListSubmission.getId());

        // the id exists only after save. The images are managed entities,
        // so the transaction writes reportId without an explicit save
        // (a photo kept from an earlier round stays with the report it was first sent in)
        for (ImageEntity image : images)
            if (image.getReportId() == null)
                image.setReportId(checkListSubmission.getId());

        return new SubmissionResponse(checkListSubmission.getId(), status);
    }

    // ------------------------------------------------------------------------ before sending

    // The PDF of a report not sent yet, as it stands (« Aperçu du PDF » on the wizard's last page): built from
    // the request like validateSubmission, but nothing is saved and nothing is refused for being incomplete.
    // An answer the server would refuse (a reading that isn't a number…) is left out of the preview.
    @org.springframework.transaction.annotation.Transactional(readOnly = true)
    public SubmissionReport previewReport(SubmissionRequest request, String userId)
    {
        CheckListTemplate template = checkListTemplateRepository.findById(request.templateId()).orElseThrow(
            () -> new FormNotFoundException("no form with id " + request.templateId()));
        // the manager looks at the version he is writing (« Modifier le rapport ») whatever the form's fill roles
        UserRole role = roleOf(userId);
        if (role != UserRole.MANAGER && role != UserRole.ADMIN)
            checkCanFill(template, userId, request.taskId());
        boolean v2 = StructuredAnswers.isV2(template.getTitle());
        boolean v2Answers = StructuredAnswers.usesV2Answers(template);
        CheckListSubmission preview = new CheckListSubmission();
        preview.setTemplate(template);
        preview.setEquipment(request.equipment() == null || request.equipment().isBlank() ? "—" : request.equipment().trim());
        preview.setInspectionDate(request.inspectionDate());
        preview.setUserId(userId);
        preview.setRemarks(request.remarks());
        SubmissionStatus status = SubmissionStatus.CONFORME;
        List<CheckListAnswer> answers = new ArrayList<>();
        Map<String, AnswerItem> byItem = new HashMap<>();
        if (request.answers() != null)
            for (AnswerItem a : request.answers())
                if (a != null && a.itemId() != null) byItem.put(a.itemId(), a);
        for (CheckListItem item : template.getQuestions())
        {
            AnswerItem sent = byItem.get(item.getId());
            CheckListAnswer answer = new CheckListAnswer();
            answer.setItem(item);
            answer.setSubmission(preview);
            String value = sent == null ? null : sent.value();
            if (value != null && !value.isBlank() && isStructured(item.getAnswerType()))
            {
                try {
                    StructuredAnswers.Normalized normalized = structuredAnswers.normalize(item, value, v2Answers);
                    value = normalized.value();
                    if (normalized.nonConforming() && item.isCritical()) status = SubmissionStatus.NON_CONFORME;
                } catch (RuntimeException refused) {
                    value = null;
                }
            }
            answer.setValue(value == null || value.isBlank() ? null : value);
            answer.setComment(sent == null ? null : sent.comment());
            answers.add(answer);
        }
        preview.setAnswers(answers);
        preview.setStatus(status);
        if (v2 && request.extraParts() != null && !request.extraParts().isEmpty())
        {
            try {
                preview.setExtraParts(structuredAnswers.normalizeExtraParts(request.extraParts()));
            } catch (RuntimeException refused) {
                // a part without a name yet: the preview goes without the added parts
            }
        }
        if (v2 && request.partNames() != null && !request.partNames().isEmpty())
        {
            try {
                preview.setPartNames(structuredAnswers.normalizePartNames(request.partNames(), template.getQuestions()));
            } catch (RuntimeException refused) {
                // a name the server would refuse: the parts keep the form's names
            }
        }
        return toReport(preview, "APERCU-NON-ENVOYE");
    }

    // The values already written in some fields of the reports (« Informations générales : Client »…), the most
    // recently used first, for the form's searchable lists: label → up to 40 values
    @org.springframework.transaction.annotation.Transactional(readOnly = true)
    public Map<String, List<String>> knownValues(List<String> labels)
    {
        Map<String, List<String>> out = new LinkedHashMap<>();
        for (String label : labels == null ? List.<String>of() : labels.stream().limit(20).toList())
            out.put(label, submissionRepository.knownValues(label, org.springframework.data.domain.PageRequest.of(0, 40)));
        return out;
    }

    // The answers, the added parts and the renamed parts of a report being saved, checked and in their stored
    // form, set on the submission. image(imageId, where): checks a photo may be used, and returns it. Returns the
    // photos used, to attach once the submission has its id
    private List<ImageEntity> fillAnswers(CheckListSubmission submission, SubmissionRequest request, CheckListTemplate template,
                                          boolean v2, boolean v2Answers,
                                          java.util.function.BiFunction<String, String, ImageEntity> image)
    {
        List<CheckListItem> questions = template.getQuestions();
        List<CheckListAnswer> saved = new ArrayList<>();
        List<ImageEntity> images = new ArrayList<>();
        for (AnswerItem answer : request.answers())
        {
            CheckListAnswer checkAnswer = new CheckListAnswer();
            checkAnswer.setSubmission(submission);
            // the question this answer belongs to, taken from the template's own questions
            CheckListItem item = questions.stream()
                    .filter(q -> q.getId().equals(answer.itemId()))
                    .findFirst()
                    .orElseThrow(() -> new IncompleteAnswersException(
                            "answer for unknown question " + answer.itemId()));
            checkAnswer.setItem(item);
            if (item.getAnswerType().equals(AnswerType.BON_MAUVAIS))
                checkAnswer.setValue(answer.value().trim().toLowerCase());
            else if (isStructured(item.getAnswerType()))
            {
                // already checked by checkSumbSubmissionStatus; normalized again for the stored form.
                // Photos: "id1,id2" on the old forms (up to 4), [{ imageId, title, comment }] on v2
                StructuredAnswers.Normalized normalized = structuredAnswers.normalize(item, answer.value(), v2Answers);
                for (StructuredAnswers.PhotoRef photo : normalized.photos())
                    images.add(image.apply(photo.imageId(), "question " + item.getPosition()));
                checkAnswer.setValue(normalized.value());
            }
            else
                checkAnswer.setValue(answer.value() == null || answer.value().isBlank() ? null : answer.value());
            checkAnswer.setComment(answer.comment());
            saved.add(checkAnswer);
        }
        submission.setAnswers(saved);

        // the parts the technician added: only on the v2 reports, their photos checked like the answers'
        if (request.extraParts() != null && !request.extraParts().isEmpty())
        {
            if (!v2)
                throw new InvalidResponseException("form " + template.getTitle() + " doesn't take added parts");
            submission.setExtraParts(structuredAnswers.normalizeExtraParts(request.extraParts()));
            for (SubmissionRequest.ExtraPart part : request.extraParts())
                if (part.photos() != null)
                    for (SubmissionRequest.PhotoItem photo : part.photos())
                        images.add(image.apply(photo.imageId().strip(), "added part « " + part.name().strip() + " »"));
        }
        // the parts renamed (« Corps de pompe » → « Corps de volute »): only on the v2 reports
        if (request.partNames() != null && !request.partNames().isEmpty())
        {
            if (!v2)
                throw new InvalidResponseException("form " + template.getTitle() + " doesn't take renamed parts");
            submission.setPartNames(structuredAnswers.normalizePartNames(request.partNames(), questions));
        }
        return images;
    }

    // ------------------------------------------------------------------------ the manager's version

    // a manager (or admin) who may read this report
    private boolean canManage(CheckListSubmission submission, String userId)
    {
        UserRole role = roleOf(userId);
        return (role == UserRole.MANAGER || role == UserRole.ADMIN) && canRead(submission, userId);
    }

    private CheckListSubmission managed(String submissionId, String userId)
    {
        CheckListSubmission submission = submissionRepository.findById(submissionId)
                .filter(s -> canRead(s, userId))
                .orElseThrow(() -> new SubmissionNotFoundException("no submission with id " + submissionId));
        if (!canManage(submission, userId))
            throw new AccessDeniedException("only a manager may change this report");
        return submission;
    }

    // What the review page needs to manage a report: its PDF name (and the default one), whether the manager
    // may rewrite it (« Modifier le rapport »: an expertise report whose task waits for review or is validated,
    // in its latest version), the form and the task
    @org.springframework.transaction.annotation.Transactional(readOnly = true)
    public com.docuMind.backend.model.ManagedReport manageInfo(String submissionId, String userId)
    {
        CheckListSubmission submission = submissionRepository.findById(submissionId)
                .filter(s -> canRead(s, userId))
                .orElseThrow(() -> new SubmissionNotFoundException("no submission with id " + submissionId));
        boolean manager = canManage(submission, userId);
        boolean editable = false;
        String why = null;
        if (manager && StructuredAnswers.isV2(submission.getTemplate().getTitle()))
        {
            if (submission.getTaskId() == null)
                editable = true;
            else
                try {
                    taskService.editableTask(submission.getTaskId(), submission.getId());
                    editable = true;
                } catch (RuntimeException refused) {
                    why = refused.getMessage();
                }
        }
        return new com.docuMind.backend.model.ManagedReport(submission.getId(), submission.getTemplate().getId(),
                submission.getTaskId(), submission.getPdfName(), defaultPdfName(submission), manager, editable, why,
                submission.getEditedBy() == null ? null : nameOf(submission.getEditedBy()));
    }

    // the PDF's default name, without « .pdf »: « Rapport d'expertise pompe - 23AP08 - 22-02-2024 »
    public static String defaultPdfName(CheckListSubmission submission)
    {
        String kind = StructuredAnswers.isV2(submission.getTemplate().getTitle())
                ? ExpertiseReportV2.kindOf(submission.getTemplate().getTitle()).equals("ASSEMBLAGE") ? "Rapport d'assemblage pompe" : "Rapport d'expertise pompe"
                : "checklist";
        String day = submission.getInspectionDate() == null ? "" : " - " + submission.getInspectionDate().format(DateTimeFormatter.ofPattern("dd-MM-yyyy"));
        return kind + " - " + submission.getEquipment() + day;
    }

    // The name the manager gives the downloadable PDF (« .pdf » added by the download); blank: back to the default
    @org.springframework.transaction.annotation.Transactional
    public String renamePdf(String submissionId, String name, String userId)
    {
        CheckListSubmission submission = managed(submissionId, userId);
        String clean = name == null ? "" : name.strip().replaceAll("(?i)\\.pdf$", "").strip();
        // no path, no control characters: a plain file name
        clean = clean.replaceAll("[\\\\/:*?\"<>|\\p{Cntrl}]+", " ").replaceAll("\\s+", " ").strip();
        if (clean.length() > 150)
            throw new InvalidResponseException("Le nom du PDF fait 150 caractères au plus.");
        submission.setPdfName(clean.isEmpty() ? null : clean);
        submissionRepository.save(submission);
        return clean.isEmpty() ? defaultPdfName(submission) : clean;
    }

    // the name the PDF downloads under, with « .pdf »
    @org.springframework.transaction.annotation.Transactional(readOnly = true)
    public String pdfFileName(String submissionId)
    {
        return submissionRepository.findById(submissionId)
                .map(s -> (s.getPdfName() != null ? s.getPdfName() : defaultPdfName(s)) + ".pdf")
                .orElse("rapport.pdf");
    }

    // The report as stored, for the manager's form (« Modifier le rapport »): every answer as saved, the added
    // and renamed parts, the remarks, so the form opens with the technician's values
    @org.springframework.transaction.annotation.Transactional(readOnly = true)
    public com.docuMind.backend.model.EditableReport editData(String submissionId, String userId)
    {
        CheckListSubmission submission = managed(submissionId, userId);
        return new com.docuMind.backend.model.EditableReport(submission.getId(), submission.getTemplate().getId(),
                submission.getTaskId(), submission.getEquipment(),
                submission.getInspectionDate() == null ? null : submission.getInspectionDate().toString(),
                submission.getRemarks(),
                submission.getAnswers().stream().map(a -> new com.docuMind.backend.model.EditableReport.Answer(
                        a.getItem().getId(), a.getValue(), a.getComment())).toList(),
                submission.getExtraParts(), structuredAnswers.readPartNames(submission.getPartNames()));
    }

    // « Modifier le rapport »: the manager rewrites the report he reviews. A new version is saved, made from this
    // one: same author (the technician, and his signature), the manager as its editor, a new verification code.
    // The technician's version stays as it was. Photos: those of the task's earlier versions, or the manager's own
    @org.springframework.transaction.annotation.Transactional
    public SubmissionResponse editSubmission(String submissionId, SubmissionRequest request, String managerEmail)
    {
        CheckListSubmission original = managed(submissionId, managerEmail);
        CheckListTemplate template = original.getTemplate();
        if (!StructuredAnswers.isV2(template.getTitle()))
            throw new InvalidResponseException("only an expertise or assembly report can be rewritten by the manager");
        if (request.templateId() != null && !request.templateId().equals(template.getId()))
            throw new InvalidResponseException("the answers belong to another form");
        String taskId = original.getTaskId();
        if (taskId != null)
            taskService.editableTask(taskId, original.getId());

        SubmissionStatus status = checkSumbSubmissionStatus(request, template);
        CheckListSubmission version = new CheckListSubmission();
        version.setTemplate(template);
        version.setEquipment(request.equipment() == null || request.equipment().isBlank() ? original.getEquipment() : request.equipment().trim());
        version.setInspectionDate(request.inspectionDate() != null ? request.inspectionDate() : original.getInspectionDate());
        version.setUserId(original.getUserId());
        version.setStatus(status);
        version.setRemarks(request.remarks());
        version.setTaskId(taskId);
        version.setEditedBy(managerEmail);
        version.setPreviousSubmissionId(original.getId());
        version.setPdfName(original.getPdfName());

        // the photos of every version of this task (or of this report), and those the manager took himself
        Set<String> versions = taskId == null ? Set.of(original.getId())
            : submissionRepository.findByTaskIdInOrderBySubmittedAtAsc(List.of(taskId)).stream()
                .map(CheckListSubmission::getId).collect(Collectors.toSet());
        Set<String> used = new HashSet<>();
        List<ImageEntity> images = fillAnswers(version, request, template, true, true, (imageId, where) -> {
            ImageEntity photo;
            try {
                photo = imageService.getImageMetaData(imageId);
            } catch (ImageNotFoundException e) {
                throw new InvalidResponseException("invalid answer for " + where + ": no image with id " + imageId);
            }
            boolean ofReport = photo.getReportId() != null && versions.contains(photo.getReportId());
            boolean his = photo.getUploadedBy().equals(managerEmail) && photo.getReportId() == null;
            if (!ofReport && !his)
                throw new AccessDeniedException("image " + imageId + " isn't one of this report's photos");
            if (!used.add(imageId))
                throw new ImageAlreadyAttachedException("image " + imageId + " is used twice in this report");
            return photo;
        });

        version.setVerificationCode(reportVerification.newCode());
        submissionRepository.saveAndFlush(version);
        version.setContentHash(reportVerification.fingerprint(version));

        if (taskId != null)
        {
            int number = submissionRepository.findByTaskIdInOrderBySubmittedAtAsc(List.of(taskId)).size();
            taskService.recordEdit(taskId, managerEmail, version.getId(), number);
        }
        for (ImageEntity image : images)
            if (image.getReportId() == null)
                image.setReportId(version.getId());
        return new SubmissionResponse(version.getId(), status);
    }

    // a user's name, his email when he has none
    private String nameOf(String email)
    {
        return userRepository.findByEmail(email).map(User::getName).filter(n -> n != null && !n.isBlank()).orElse(email);
    }

    // an uploaded photo used by this report: it exists, the caller uploaded it, and no report (nor
    // another answer of this one) uses it yet. where: for the error message
    // earlierReports: his earlier reports of the same task, whose photos may be sent again
    private ImageEntity ownImage(String imageId, String where, String userId, Set<String> usedImageIds,
                                 Set<String> earlierReports)
    {
        // a wrong id is a bad request body, not a missing resource
        ImageEntity imageEntity;
        try {
            imageEntity = imageService.getImageMetaData(imageId);
        } catch (ImageNotFoundException e) {
            throw new InvalidResponseException("invalid answer for " + where + ": no image with id " + imageId);
        }
        // only the technician who uploaded the photo can use it
        if (!imageEntity.getUploadedBy().equals(userId))
            throw new AccessDeniedException("image " + imageId + " does not belong to you");
        boolean elsewhere = imageEntity.getReportId() != null && !earlierReports.contains(imageEntity.getReportId());
        if (elsewhere || !usedImageIds.add(imageId))
            throw new ImageAlreadyAttachedException("image " + imageId + " is already attached to a report");
        return imageEntity;
    }
}
