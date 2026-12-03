package com.docuMind.backend.controller;

import java.util.Base64;
import java.util.List;

import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.docuMind.backend.model.SubmissionPreview;
import com.docuMind.backend.model.SubmissionReport;
import com.docuMind.backend.model.SubmissionRequest;
import com.docuMind.backend.model.SubmissionResponse;
import com.docuMind.backend.services.ExpertiseDossierService;
import com.docuMind.backend.services.StructuredAnswers;
import com.docuMind.backend.services.SubmissionPdfService;
import com.docuMind.backend.services.SubmissionService;

import jakarta.validation.Valid;

// technicians send their filled checklists here
@RestController
@RequestMapping("/api/v1/submissions")
public class SubmissionController {
    private final SubmissionService submissionService;
    private final SubmissionPdfService submissionPdfService;
    private final ExpertiseDossierService expertiseDossierService;

    public SubmissionController(SubmissionService submissionService,
                                SubmissionPdfService submissionPdfService,
                                ExpertiseDossierService expertiseDossierService)
    {
        this.submissionService = submissionService;
        this.submissionPdfService = submissionPdfService;
        this.expertiseDossierService = expertiseDossierService;
    }

    // the report's PDF; a v2 expertise report also says where it sits in the workshop loop (its trace)
    private byte[] pdfOf(SubmissionReport report, String id)
    {
        return StructuredAnswers.isV2(report.title())
                ? submissionPdfService.render(report, expertiseDossierService.traceOf(id))
                : submissionPdfService.render(report);
    }

    // POST /api/v1/submissions/preview — the PDF of a report not sent yet, as it stands: nothing is saved,
    // nothing refused for being incomplete (SubmissionService.previewReport). « Aperçu du PDF » on the wizard
    @PostMapping("/preview")
    public ResponseEntity<byte[]> previewPdf(@RequestBody SubmissionRequest request, Authentication authentication)
    {
        SubmissionReport report = submissionService.previewReport(request, authentication.getName());
        byte[] pdf = StructuredAnswers.isV2(report.title())
                ? submissionPdfService.render(report, expertiseDossierService.traceOfPreview(request.taskId()))
                : submissionPdfService.render(report);
        return ResponseEntity.ok()
                .contentType(MediaType.APPLICATION_PDF)
                .header(HttpHeaders.CONTENT_DISPOSITION, ContentDisposition.inline().filename("apercu-rapport.pdf").build().toString())
                .body(pdf);
    }

    // GET /api/v1/submissions/known-values?labels=…&labels=… — the values already written in these fields of the
    // reports, most recently used first (the form's searchable lists: clients, addresses, sites…)
    @GetMapping("/known-values")
    public ResponseEntity<java.util.Map<String, List<String>>> knownValues(@org.springframework.web.bind.annotation.RequestParam List<String> labels)
    {
        return ResponseEntity.ok(submissionService.knownValues(labels));
    }

    // POST /api/v1/submissions  (no trailing slash needed)
    // 201 { id, status } on success; 400 / 404 from the service's exceptions
    @PostMapping
    // Authentication is filled by Spring Security from the bearer token:
    // the user comes from the token, never from the request body
    public ResponseEntity<SubmissionResponse> submit(@Valid @RequestBody SubmissionRequest request,
                                                     Authentication authentication)
    {
        SubmissionResponse response = submissionService.validateSubmission(request, authentication.getName());
        return ResponseEntity.status(HttpStatus.CREATED).body(response);
    }

    // GET /api/v1/submissions/{id}/manage — what the review page needs to manage the report: its PDF name, and
    // whether the manager may rewrite it (« Modifier le rapport »). Same access as the report
    @GetMapping("/{id}/manage")
    public ResponseEntity<com.docuMind.backend.model.ManagedReport> manage(@PathVariable String id, Authentication authentication)
    {
        return ResponseEntity.ok(submissionService.manageInfo(id, authentication.getName()));
    }

    // PUT /api/v1/submissions/{id}/pdf-name { name } — the name the manager gives the downloadable PDF
    // (blank: the default one). 200 { pdfName }; 403 for anyone but a manager who may read it
    @PutMapping("/{id}/pdf-name")
    public ResponseEntity<java.util.Map<String, String>> renamePdf(@PathVariable String id, @RequestBody java.util.Map<String, String> body,
                                                                   Authentication authentication)
    {
        String name = submissionService.renamePdf(id, body == null ? null : body.get("name"), authentication.getName());
        return ResponseEntity.ok(java.util.Map.of("pdfName", name));
    }

    // GET /api/v1/submissions/{id}/edit — the report as stored, for the manager's form (« Modifier le rapport »)
    @GetMapping("/{id}/edit")
    public ResponseEntity<com.docuMind.backend.model.EditableReport> editData(@PathVariable String id, Authentication authentication)
    {
        return ResponseEntity.ok(submissionService.editData(id, authentication.getName()));
    }

    // POST /api/v1/submissions/{id}/edit — the manager's version of the report: a new version, the technician's
    // kept as it was. 201 { id, status } of the new version
    @PostMapping("/{id}/edit")
    public ResponseEntity<SubmissionResponse> edit(@PathVariable String id, @Valid @RequestBody SubmissionRequest request,
                                                   Authentication authentication)
    {
        SubmissionResponse response = submissionService.editSubmission(id, request, authentication.getName());
        return ResponseEntity.status(HttpStatus.CREATED).body(response);
    }

    // GET /api/v1/submissions/shared — the reports the caller's role may read because their form says so
    // (the control sheets, for Quality, Sales and the workshop leads), newest first. Empty for other roles
    @GetMapping("/shared")
    public ResponseEntity<List<com.docuMind.backend.model.SharedReport>> shared(Authentication authentication)
    {
        return ResponseEntity.ok(submissionService.sharedReports(authentication.getName()));
    }

    // GET /api/v1/submissions/{id} — a sent sheet as data, for the app to draw it itself
    // (the review screen). The same SubmissionReport the PDF is built from, so both always
    // agree; same access as /pdf: its author or the manager of its task, else 404.
    @GetMapping("/{id}")
    public ResponseEntity<SubmissionReport> report(@PathVariable String id, Authentication authentication)
    {
        return ResponseEntity.ok(submissionService.getReport(id, authentication.getName()));
    }

    // GET /api/v1/submissions/{id}/pdf — the filled sheet as a PDF download, rebuilt from the
    // saved submission (nothing is stored). 404 for an unknown id, or for anyone but its
    // author and the manager of its task.
    @GetMapping("/{id}/pdf")
    public ResponseEntity<byte[]> pdf(@PathVariable String id, Authentication authentication)
    {
        SubmissionReport report = submissionService.getReport(id, authentication.getName());
        byte[] pdf = pdfOf(report, id);
        // the name the manager gave it, or the default one; accents allowed (RFC 5987 filename*)
        ContentDisposition disposition = ContentDisposition.attachment()
                .filename(submissionService.pdfFileName(id), java.nio.charset.StandardCharsets.UTF_8)
                .build();
        return ResponseEntity.ok()
                .contentType(MediaType.APPLICATION_PDF)
                .header(HttpHeaders.CONTENT_DISPOSITION, disposition.toString())
                .body(pdf);
    }

    // GET /api/v1/submissions/{id}/preview — the same PDF as one base64 PNG per page, for
    // the mobile app, which has no PDF viewer to show the file itself.
    @GetMapping("/{id}/preview")
    public ResponseEntity<SubmissionPreview> preview(@PathVariable String id, Authentication authentication)
    {
        SubmissionReport report = submissionService.getReport(id, authentication.getName());
        byte[] pdf = pdfOf(report, id);
        List<String> pages = submissionPdfService.renderPages(pdf).stream()
                .map(Base64.getEncoder()::encodeToString)
                .toList();
        return ResponseEntity.ok(new SubmissionPreview(pages));
    }

    // "checklist-MP1-12-10-2026.pdf": what a technician would recognise in their downloads.
    // Also the name of the copy downloaded from the verification page (VerificationController)
    static String fileName(SubmissionReport report)
    {
        // a report about no equipment ("—") leaves it out of the name
        String equipment = report.equipment().replaceAll("[^A-Za-z0-9_-]+", "-").replaceAll("^-+|-+$", "");
        String day = report.inspectionDate().replace('/', '-');
        return "checklist-" + (equipment.isEmpty() ? "" : equipment + "-") + day + ".pdf";
    }
}
