package com.docuMind.backend.model;

// A manager sent an expertise report with its « Fabricant » and / or « Type » filled in (TaskService.createNewTask):
// the pump list adds the pair it doesn't have yet (PumpCatalogService.onPumpEntered), once the task is saved
public record PumpEnteredEvent(String manufacturer, String type, String managerEmail) {}
