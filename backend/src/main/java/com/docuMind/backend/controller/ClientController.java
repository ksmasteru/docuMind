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

import com.docuMind.backend.model.RegistryForms.ClientForm;
import com.docuMind.backend.model.RegistryViews.ClientDetails;
import com.docuMind.backend.model.RegistryViews.ClientView;
import com.docuMind.backend.services.RegistryService;

import jakarta.validation.Valid;

// PHOVA's clients (RegistryService): kept by Sales, the manager and admins, read by every PHOVA role
// but technicians (403)
@RestController
@RequestMapping("/api/v1/clients")
public class ClientController {
    private final RegistryService registryService;

    public ClientController(RegistryService registryService)
    {
        this.registryService = registryService;
    }

    // GET /api/v1/clients[?archived=true]: by name, the archived ones only when asked
    @GetMapping
    public List<ClientView> list(@RequestParam(defaultValue = "false") boolean archived)
    {
        return registryService.listClients(archived);
    }

    // GET /api/v1/clients/{id}: the client, its pumps and its interventions
    @GetMapping("/{id}")
    public ClientDetails get(@PathVariable String id)
    {
        return registryService.clientDetails(id);
    }

    // POST /api/v1/clients: 409 when the number is taken
    @PostMapping
    public ResponseEntity<ClientView> create(@Valid @RequestBody ClientForm form, Authentication caller)
    {
        return ResponseEntity.status(HttpStatus.CREATED).body(registryService.createClient(form, caller));
    }

    // PUT /api/v1/clients/{id}: every field replaced (active: archive / bring back)
    @PutMapping("/{id}")
    public ClientView update(@PathVariable String id, @Valid @RequestBody ClientForm form)
    {
        return registryService.updateClient(id, form);
    }
}
