package com.docuMind.backend.model;

// What the review page needs to manage a sent report (GET /api/v1/submissions/{id}/manage):
//   pdfName / defaultPdfName  the name the PDF downloads under (without « .pdf »), the manager's or the default one
//   manager                   the reader may rename the PDF and rewrite the report
//   editable / notEditable    « Modifier le rapport » is offered; else why not (a newer version, the task is back
//                             with the technician…)
//   editedBy                  the manager who wrote this version, null for the technician's
public record ManagedReport(
    String submissionId,
    String templateId,
    String taskId,
    String pdfName,
    String defaultPdfName,
    boolean manager,
    boolean editable,
    String notEditable,
    String editedBy
) {}
