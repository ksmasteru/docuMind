package com.docuMind.backend.services;

import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.function.Function;
import java.util.stream.Collectors;

import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Service;

import com.docuMind.backend.exception.DuplicateRecordException;
import com.docuMind.backend.exception.RecordNotFoundException;
import com.docuMind.backend.model.Client;
import com.docuMind.backend.model.Pump;
import com.docuMind.backend.model.RegistryForms.ClientForm;
import com.docuMind.backend.model.RegistryForms.PumpForm;
import com.docuMind.backend.model.RegistryViews.ClientDetails;
import com.docuMind.backend.model.RegistryViews.ClientView;
import com.docuMind.backend.model.RegistryViews.InterventionLine;
import com.docuMind.backend.model.RegistryViews.PumpView;
import com.docuMind.backend.repository.ClientRepository;
import com.docuMind.backend.repository.InterventionRepository;
import com.docuMind.backend.repository.PumpRepository;

import jakarta.transaction.Transactional;

// The clients and the pumps (plan_notifications_registry_stock_signatures.md, §3).
//   clients  kept by Sales, the manager and admins; read by every PHOVA role but technicians
//   pumps    kept by the manager, Sales, the Pumps Maintenance Lead and admins; read by everyone signed in
// Nothing is deleted: a client is archived, a pump stays with its code (the alerts and tasks name it).
@Service
public class RegistryService {
    // an equipment code: capitals, digits and - _ ., as the alerts and tasks write them ("PHB3-J-07").
    // No "/": the code is a part of the pump's URL (/api/v1/pumps/{code})
    private static final String PUMP_CODE = "[A-Z0-9][A-Z0-9._-]*";

    private final ClientRepository clientRepository;
    private final PumpRepository pumpRepository;
    private final InterventionRepository interventionRepository;

    public RegistryService(ClientRepository clientRepository, PumpRepository pumpRepository,
                           InterventionRepository interventionRepository)
    {
        this.clientRepository = clientRepository;
        this.pumpRepository = pumpRepository;
        this.interventionRepository = interventionRepository;
    }

    // ------------------------------------------------------------------ clients

    // by name; archived ones only when asked for
    @PreAuthorize("!hasRole('USER')")
    public List<ClientView> listClients(boolean archived)
    {
        return clientRepository.findAllByOrderByNameAsc().stream()
            .filter(c -> archived || c.isActive())
            .map(ClientView::of).toList();
    }

    @PreAuthorize("!hasRole('USER')")
    public ClientDetails clientDetails(String id)
    {
        Client client = findClient(id);
        List<PumpView> pumps = pumpRepository.findByClientIdOrderByIdAsc(id).stream()
            .map(p -> PumpView.of(p, client)).toList();
        List<InterventionLine> interventions = interventionRepository.findByClientIdOrderByCreatedAtDesc(id).stream()
            .map(InterventionLine::of).toList();
        return new ClientDetails(ClientView.of(client), pumps, interventions);
    }

    @PreAuthorize("hasAnyRole('SALES', 'MANAGER', 'ADMIN')")
    @Transactional
    public ClientView createClient(ClientForm form, Authentication caller)
    {
        String number = form.number().strip();
        checkNumberFree(number, null);
        Client client = new Client(number, form.name().strip(), caller.getName());
        fill(client, form);
        return ClientView.of(clientRepository.saveAndFlush(client));
    }

    @PreAuthorize("hasAnyRole('SALES', 'MANAGER', 'ADMIN')")
    @Transactional
    public ClientView updateClient(String id, ClientForm form)
    {
        Client client = findClient(id);
        String number = form.number().strip();
        checkNumberFree(number, id);
        client.setNumber(number);
        client.setName(form.name().strip());
        fill(client, form);
        return ClientView.of(clientRepository.saveAndFlush(client));
    }

    private void fill(Client client, ClientForm form)
    {
        client.setContactName(clean(form.contactName()));
        client.setPhone(clean(form.phone()));
        client.setEmail(clean(form.email()));
        client.setAddress(clean(form.address()));
        client.setNotes(clean(form.notes()));
        if (form.active() != null)
            client.setActive(form.active());
    }

    private void checkNumberFree(String number, String ownId)
    {
        clientRepository.findByNumberIgnoreCase(number)
            .filter(other -> !other.getId().equals(ownId))
            .ifPresent(other -> { throw new DuplicateRecordException("Le numéro client " + number + " est déjà celui de « " + other.getName() + " »."); });
    }

    // ------------------------------------------------------------------ pumps

    // every registered pump, or one client's
    public List<PumpView> listPumps(String clientId)
    {
        List<Pump> pumps = clientId == null || clientId.isBlank()
            ? pumpRepository.findAllByOrderByIdAsc()
            : pumpRepository.findByClientIdOrderByIdAsc(clientId.strip());
        Map<String, Client> clients = clientRepository.findByIdIn(pumps.stream().map(Pump::getClientId)
                .filter(Objects::nonNull).distinct().toList()).stream()
            .collect(Collectors.toMap(Client::getId, Function.identity()));
        return pumps.stream().map(p -> PumpView.of(p, p.getClientId() == null ? null : clients.get(p.getClientId()))).toList();
    }

    // 404 for a code nobody registered (the page then offers to register it)
    public PumpView pumpView(String code)
    {
        Pump pump = pumpOf(code).orElseThrow(() -> new RecordNotFoundException("Aucune pompe enregistrée sous le code " + normalizeCode(code) + "."));
        return PumpView.of(pump, pump.getClientId() == null ? null : clientRepository.findById(pump.getClientId()).orElse(null));
    }

    @PreAuthorize("hasAnyRole('MANAGER', 'ADMIN', 'SALES', 'WORKSHOP_LEAD')")
    @Transactional
    public PumpView createPump(PumpForm form, Authentication caller)
    {
        String code = normalizeCode(form.id());
        if (code == null || !code.matches(PUMP_CODE))
            throw new IllegalArgumentException("Le code équipement est obligatoire : lettres, chiffres et - _ . (ex. PHB3-J-07).");
        if (pumpRepository.existsById(code))
            throw new DuplicateRecordException("La pompe " + code + " est déjà enregistrée.");
        Pump pump = new Pump(code, caller.getName());
        fill(pump, form);
        Pump saved = pumpRepository.saveAndFlush(pump);
        return PumpView.of(saved, clientOf(saved));
    }

    @PreAuthorize("hasAnyRole('MANAGER', 'ADMIN', 'SALES', 'WORKSHOP_LEAD')")
    @Transactional
    public PumpView updatePump(String code, PumpForm form)
    {
        Pump pump = pumpOf(code).orElseThrow(() -> new RecordNotFoundException("Aucune pompe enregistrée sous le code " + normalizeCode(code) + "."));
        fill(pump, form);
        Pump saved = pumpRepository.saveAndFlush(pump);
        return PumpView.of(saved, clientOf(saved));
    }

    private void fill(Pump pump, PumpForm form)
    {
        String clientId = clean(form.clientId());
        if (clientId != null)
            findClient(clientId);
        pump.setModel(form.model());
        pump.setSerialNumber(clean(form.serialNumber()));
        pump.setSite(clean(form.site()));
        pump.setClientId(clientId);
        pump.setInstalledOn(form.installedOn());
        pump.setRunningHours(form.runningHours());
        pump.setNotes(clean(form.notes()));
    }

    private Client clientOf(Pump pump)
    {
        return pump.getClientId() == null ? null : clientRepository.findById(pump.getClientId()).orElse(null);
    }

    // ------------------------------------------------------------------ for the workshop (InterventionService)

    public Optional<Client> client(String id)
    {
        return id == null || id.isBlank() ? Optional.empty() : clientRepository.findById(id.strip());
    }

    // the registered pump behind an equipment code, whatever its case and spaces
    public Optional<Pump> pumpOf(String code)
    {
        String id = normalizeCode(code);
        return id == null ? Optional.empty() : pumpRepository.findById(id);
    }

    // the client a registered pump belongs to
    public Optional<Client> clientOfPump(String code)
    {
        return pumpOf(code).map(Pump::getClientId).flatMap(this::client);
    }

    private Client findClient(String id)
    {
        return clientRepository.findById(id.strip())
            .orElseThrow(() -> new RecordNotFoundException("Aucun client avec l'id " + id + "."));
    }

    // "phb3-j-07 " → "PHB3-J-07"; null for nothing
    static String normalizeCode(String code)
    {
        return code == null || code.isBlank() ? null : code.strip().toUpperCase();
    }

    private static String clean(String text)
    {
        return text == null || text.isBlank() ? null : text.strip();
    }
}
