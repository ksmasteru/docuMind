package com.docuMind.backend.controller;

import java.util.List;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import com.docuMind.backend.model.PumpHistoryView;
import com.docuMind.backend.model.RegistryForms.PumpForm;
import com.docuMind.backend.model.RegistryViews.PumpView;
import com.docuMind.backend.services.AlertService;
import com.docuMind.backend.services.RegistryService;

import jakarta.validation.Valid;

// The pumps' own pages. Their readings come from the twin; what is stored about them is here:
// the registered pumps (RegistryService: model, serial number, client…) and their history.
@RestController
@RequestMapping("/api/v1/pumps")
public class PumpController {

    private final AlertService alertService;
    private final RegistryService registryService;

    public PumpController(AlertService alertService, RegistryService registryService)
    {
        this.alertService = alertService;
        this.registryService = registryService;
    }

    // GET /api/v1/pumps[?clientId=…]: the registered pumps, by code
    @GetMapping
    public List<PumpView> list(@RequestParam(required = false) String clientId)
    {
        return registryService.listPumps(clientId);
    }

    // GET /api/v1/pumps/{code}: one registered pump; 404 when nobody registered that code
    @GetMapping("/{pumpId}")
    public PumpView get(@PathVariable String pumpId)
    {
        return registryService.pumpView(pumpId);
    }

    // POST /api/v1/pumps: registers a pump under its code. 409 when the code is taken
    @PostMapping
    public ResponseEntity<PumpView> create(@Valid @RequestBody PumpForm form, Authentication caller)
    {
        return ResponseEntity.status(HttpStatus.CREATED).body(registryService.createPump(form, caller));
    }

    // PUT /api/v1/pumps/{code}: every field but the code
    @PutMapping("/{pumpId}")
    public PumpView update(@PathVariable String pumpId, @Valid @RequestBody PumpForm form)
    {
        return registryService.updatePump(pumpId, form);
    }

    // GET /api/v1/pumps/{pumpId}/history: the alerts it showed and the maintenance made on it (manager)
    @GetMapping("/{pumpId}/history")
    public PumpHistoryView history(@PathVariable String pumpId)
    {
        return alertService.pumpHistory(pumpId);
    }
}
