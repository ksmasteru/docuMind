package com.docuMind.backend.controller;

import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.docuMind.backend.services.PumpCatalogService;

// the list of manufacturers and pump types the expertise report offers (plan_liste_pompes.md)
@RestController
@RequestMapping("/api/v1/pump-catalog")
public class PumpCatalogController {

    private final PumpCatalogService pumpCatalogService;

    public PumpCatalogController(PumpCatalogService pumpCatalogService)
    {
        this.pumpCatalogService = pumpCatalogService;
    }

    // GET /api/v1/pump-catalog — { manufacturers: [..], pumps: [{ manufacturer, type }] }, for any signed-in user.
    // It grows as managers send reports with a manufacturer or a type the list didn't have
    @GetMapping
    public ResponseEntity<PumpCatalogService.Catalog> catalog()
    {
        return ResponseEntity.ok(pumpCatalogService.catalog());
    }
}
