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

import com.docuMind.backend.model.StockForms.Count;
import com.docuMind.backend.model.StockForms.PartForm;
import com.docuMind.backend.model.StockForms.Receipt;
import com.docuMind.backend.model.StockViews.InterventionParts;
import com.docuMind.backend.model.StockViews.MovementView;
import com.docuMind.backend.model.StockViews.PartView;
import com.docuMind.backend.services.StockService;

import jakarta.validation.Valid;

// the spare parts' store (StockService): the storekeeper keeps it, every PHOVA role but technicians reads it
@RestController
@RequestMapping("/api/v1/stock")
public class StockController {
    private final StockService stockService;

    public StockController(StockService stockService)
    {
        this.stockService = stockService;
    }

    // GET /api/v1/stock/parts[?inactive=true]
    @GetMapping("/parts")
    public List<PartView> parts(@RequestParam(defaultValue = "false") boolean inactive)
    {
        return stockService.listParts(inactive);
    }

    // POST /api/v1/stock/parts: 409 when the reference is taken
    @PostMapping("/parts")
    public ResponseEntity<PartView> create(@Valid @RequestBody PartForm form, Authentication caller)
    {
        return ResponseEntity.status(HttpStatus.CREATED).body(stockService.createPart(form, caller));
    }

    // PUT /api/v1/stock/parts/{id}: everything but the quantity
    @PutMapping("/parts/{id}")
    public PartView update(@PathVariable String id, @Valid @RequestBody PartForm form, Authentication caller)
    {
        return stockService.updatePart(id, form, caller);
    }

    // POST /api/v1/stock/parts/{id}/receipt { quantity, comment }
    @PostMapping("/parts/{id}/receipt")
    public PartView receive(@PathVariable String id, @Valid @RequestBody Receipt receipt, Authentication caller)
    {
        return stockService.receive(id, receipt, caller);
    }

    // POST /api/v1/stock/parts/{id}/count { counted, comment }: an inventory count
    @PostMapping("/parts/{id}/count")
    public PartView count(@PathVariable String id, @Valid @RequestBody Count count, Authentication caller)
    {
        return stockService.count(id, count, caller);
    }

    // GET /api/v1/stock/parts/{id}/movements: newest first
    @GetMapping("/parts/{id}/movements")
    public List<MovementView> movements(@PathVariable String id)
    {
        return stockService.movements(id);
    }

    // GET /api/v1/stock/interventions/{id}: the parts an intervention needs, for steps 12–13
    @GetMapping("/interventions/{id}")
    public InterventionParts intervention(@PathVariable String id)
    {
        return stockService.partsOf(id);
    }
}
