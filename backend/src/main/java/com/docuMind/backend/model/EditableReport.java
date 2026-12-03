package com.docuMind.backend.model;

import java.util.List;
import java.util.Map;

// A sent report as stored, for the manager's form (« Modifier le rapport », GET /api/v1/submissions/{id}/edit):
// each answer's stored value (JSON for the v2 types, as StructuredAnswers keeps them), the added parts as stored
// (JSON), the renamed parts. The form turns them back into what it edits (reportV2.js, stateFromStored)
public record EditableReport(
    String submissionId,
    String templateId,
    String taskId,
    String equipment,
    String inspectionDate,      // "2026-11-30", or null
    String remarks,
    List<Answer> answers,
    String extraParts,          // JSON array, or null
    Map<String, String> partNames
)
{
    public record Answer(String itemId, String value, String comment) {}
}
