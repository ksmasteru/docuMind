package com.docuMind.backend.services;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.TreeSet;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.event.EventListener;
import org.springframework.core.io.ClassPathResource;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.docuMind.backend.model.PumpCatalogEntry;
import com.docuMind.backend.repository.PumpCatalogRepository;

// The manufacturers and pump types offered in the expertise report's « Informations générales » (plan_liste_pompes.md,
// decision 19 of the meeting of 30/11/2026). PHOVA's list is the starting point (catalog/pompes.csv, loaded when the
// backend starts); a manufacturer or a type the manager enters when he sends a report is added to it (learn).
@Service
public class PumpCatalogService {

    private static final Logger log = LoggerFactory.getLogger(PumpCatalogService.class);
    static final String LIST = "catalog/pompes.csv";
    private static final int MAX_MANUFACTURER = 120;
    private static final int MAX_TYPE = 160;

    private final PumpCatalogRepository repository;

    public PumpCatalogService(PumpCatalogRepository repository)
    {
        this.repository = repository;
    }

    // what the forms offer: every manufacturer (each once), and every type with its manufacturer
    public record Catalog(List<String> manufacturers, List<Pump> pumps) {}
    public record Pump(String manufacturer, String type) {}

    // the same text, whatever its case and spaces: « Sulzer  / Ensival » and « SULZER / ENSIVAL »
    static String clean(String text)
    {
        return text == null ? "" : text.strip().replaceAll("\\s+", " ");
    }

    static String keyOf(String manufacturer, String type)
    {
        return clean(manufacturer).toLowerCase(Locale.ROOT) + "|" + clean(type).toLowerCase(Locale.ROOT);
    }

    @Transactional(readOnly = true)
    public Catalog catalog()
    {
        List<PumpCatalogEntry> rows = repository.findAllByOrderByManufacturerAscTypeAsc();
        TreeSet<String> manufacturers = new TreeSet<>(String.CASE_INSENSITIVE_ORDER);
        List<Pump> pumps = new ArrayList<>();
        for (PumpCatalogEntry row : rows)
        {
            if (!row.getManufacturer().isEmpty()) manufacturers.add(row.getManufacturer());
            if (!row.getType().isEmpty()) pumps.add(new Pump(row.getManufacturer(), row.getType()));
        }
        return new Catalog(List.copyOf(manufacturers), pumps);
    }

    // A manufacturer and / or a type the manager entered: added when the list doesn't have that pair. A manufacturer
    // the list knows under another spelling keeps the list's (« Flowserve » → « FLOWSERVE »). Returns true when added
    @Transactional
    public boolean learn(String manufacturer, String type, String managerEmail)
    {
        String m = clean(manufacturer), t = clean(type);
        if ((m.isEmpty() && t.isEmpty()) || m.length() > MAX_MANUFACTURER || t.length() > MAX_TYPE)
            return false;
        String given = m;
        String known = repository.findAll().stream().map(PumpCatalogEntry::getManufacturer)
                .filter(x -> !x.isEmpty() && x.equalsIgnoreCase(given)).findFirst().orElse(null);
        // a manufacturer alone that the list already has: nothing to add
        if (t.isEmpty() && known != null)
            return false;
        if (known != null) m = known;
        String key = keyOf(m, t);
        if (repository.existsByEntryKey(key))
            return false;
        repository.saveAndFlush(new PumpCatalogEntry(m, t, key, PumpCatalogEntry.FROM_MANAGER, managerEmail));
        log.info("pump list: {} added « {} » / « {} »", managerEmail, m, t);
        return true;
    }

    // the manager's pump, once his task is saved (nothing is added for a task refused). It runs after the task's
    // transaction has committed, so it needs its own: without it the row joins the finished one and is never written.
    // Spring calls it through the proxy, so REQUIRES_NEW applies here (not on learn, which is called from inside)
    @org.springframework.transaction.event.TransactionalEventListener(fallbackExecution = true)
    @Transactional(propagation = org.springframework.transaction.annotation.Propagation.REQUIRES_NEW)
    public void onPumpEntered(com.docuMind.backend.model.PumpEnteredEvent event)
    {
        try {
            learn(event.manufacturer(), event.type(), event.managerEmail());
        } catch (RuntimeException e) {
            log.warn("pump list: « {} » / « {} » not added ({})", event.manufacturer(), event.type(), e.toString());
        }
    }

    // PHOVA's list, when the backend starts: only the rows it doesn't have yet, so a restart adds nothing twice and
    // never removes what managers added
    @EventListener(ApplicationReadyEvent.class)
    @Transactional
    public void loadList()
    {
        try {
            int added = load(readList());
            if (added > 0) log.info("pump list: {} pump(s) of {} added", added, LIST);
        } catch (IOException | RuntimeException e) {
            // the forms still work, with what the list already has
            log.warn("pump list: {} not loaded ({})", LIST, e.toString());
        }
    }

    int load(Map<String, String[]> rows)
    {
        int added = 0;
        for (var row : rows.entrySet())
            if (!repository.existsByEntryKey(row.getKey()))
            {
                repository.save(new PumpCatalogEntry(row.getValue()[0], row.getValue()[1], row.getKey(), PumpCatalogEntry.FROM_LIST, null));
                added++;
            }
        return added;
    }

    // the file's rows, « fabricant;type », by key; « # » lines and the header left out
    static Map<String, String[]> readList() throws IOException
    {
        Map<String, String[]> rows = new LinkedHashMap<>();
        try (BufferedReader in = new BufferedReader(new InputStreamReader(new ClassPathResource(LIST).getInputStream(), StandardCharsets.UTF_8)))
        {
            String line;
            while ((line = in.readLine()) != null)
            {
                if (line.isBlank() || line.startsWith("#") || line.equalsIgnoreCase("fabricant;type")) continue;
                int at = line.indexOf(';');
                if (at == -1) continue;
                String manufacturer = clean(line.substring(0, at)), type = clean(line.substring(at + 1));
                if (type.isEmpty()) continue;
                rows.putIfAbsent(keyOf(manufacturer, type), new String[] { manufacturer, type });
            }
        }
        return rows;
    }
}
