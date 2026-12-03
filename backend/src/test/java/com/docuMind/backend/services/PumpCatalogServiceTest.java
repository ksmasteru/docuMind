package com.docuMind.backend.services;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.Test;

import com.docuMind.backend.model.PumpCatalogEntry;
import com.docuMind.backend.repository.PumpCatalogRepository;

// The list of manufacturers and pump types (plan_liste_pompes.md): PHOVA's list as a starting point, loaded once,
// and what the manager enters added to it
class PumpCatalogServiceTest {

    // a repository that keeps its rows in a list
    private static PumpCatalogRepository memory(List<PumpCatalogEntry> rows)
    {
        PumpCatalogRepository repository = mock(PumpCatalogRepository.class);
        when(repository.existsByEntryKey(anyString())).thenAnswer(i -> rows.stream().anyMatch(r -> r.getEntryKey().equals(i.getArgument(0))));
        when(repository.findAll()).thenAnswer(i -> new ArrayList<>(rows));
        when(repository.findAllByOrderByManufacturerAscTypeAsc()).thenAnswer(i -> rows.stream()
                .sorted(Comparator.comparing(PumpCatalogEntry::getManufacturer).thenComparing(PumpCatalogEntry::getType)).toList());
        when(repository.save(any(PumpCatalogEntry.class))).thenAnswer(i -> { rows.add(i.getArgument(0)); return i.getArgument(0); });
        when(repository.saveAndFlush(any(PumpCatalogEntry.class))).thenAnswer(i -> { rows.add(i.getArgument(0)); return i.getArgument(0); });
        return repository;
    }

    @Test
    void phovasListIsLoadedOnce() throws Exception
    {
        Map<String, String[]> list = PumpCatalogService.readList();
        assertEquals(371, list.size(), "the 371 pumps of liste_des_pompes.xlsx");
        assertTrue(list.values().stream().anyMatch(r -> r[0].equals("FLOWSERVE") && r[1].equals("LC250-430")));
        assertFalse(list.values().stream().anyMatch(r -> r[0].equals("Flowserve")), "one spelling per manufacturer");

        List<PumpCatalogEntry> rows = new ArrayList<>();
        PumpCatalogService service = new PumpCatalogService(memory(rows));
        assertEquals(371, service.load(list));
        assertEquals(0, service.load(list), "a restart adds nothing twice");
        assertTrue(rows.stream().allMatch(r -> PumpCatalogEntry.FROM_LIST.equals(r.getSource())));

        PumpCatalogService.Catalog catalog = service.catalog();
        assertEquals(26, catalog.manufacturers().size(), "26 manufacturers: " + catalog.manufacturers());
        assertEquals(371, catalog.pumps().size());
    }

    @Test
    void whatTheManagerEntersIsAdded() throws Exception
    {
        List<PumpCatalogEntry> rows = new ArrayList<>();
        PumpCatalogService service = new PumpCatalogService(memory(rows));
        service.load(PumpCatalogService.readList());

        // a type the list has, whatever its spelling: nothing added
        assertFalse(service.learn("flowserve", " lc250-430 ", "manager@phova.com"));
        // a new type of a manufacturer the list has: added under the list's spelling
        assertTrue(service.learn("Flowserve", "LC300-700", "manager@phova.com"));
        PumpCatalogEntry added = rows.get(rows.size() - 1);
        assertEquals("FLOWSERVE", added.getManufacturer());
        assertEquals(PumpCatalogEntry.FROM_MANAGER, added.getSource());
        assertEquals("manager@phova.com", added.getCreatedBy());
        assertFalse(service.learn("FLOWSERVE", "LC300-700", "manager@phova.com"), "once");
        // a new manufacturer, with or without a type
        assertTrue(service.learn("Grundfos", "CR 64-2", "manager@phova.com"));
        assertTrue(service.learn("Ebara", null, "manager@phova.com"));
        assertFalse(service.learn("SULZER", "", "manager@phova.com"), "a manufacturer the list has, alone: nothing");
        assertFalse(service.learn(" ", null, "manager@phova.com"));

        PumpCatalogService.Catalog catalog = service.catalog();
        assertTrue(catalog.manufacturers().containsAll(List.of("Grundfos", "Ebara", "FLOWSERVE")));
        assertTrue(catalog.pumps().contains(new PumpCatalogService.Pump("FLOWSERVE", "LC300-700")));
        assertFalse(catalog.pumps().stream().anyMatch(p -> p.type().isEmpty()), "a manufacturer alone isn't a pump");
    }
}
