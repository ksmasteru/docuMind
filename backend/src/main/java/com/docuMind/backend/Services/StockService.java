package com.docuMind.backend.services;

import java.time.Instant;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

import org.springframework.context.ApplicationEventPublisher;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Service;

import com.docuMind.backend.exception.DuplicateRecordException;
import com.docuMind.backend.exception.RecordNotFoundException;
import com.docuMind.backend.exception.StockException;
import com.docuMind.backend.model.Intervention;
import com.docuMind.backend.model.InterventionDetails;
import com.docuMind.backend.model.NotificationRequest;
import com.docuMind.backend.model.Quote;
import com.docuMind.backend.model.QuoteLine;
import com.docuMind.backend.model.SparePart;
import com.docuMind.backend.model.StockForms.Count;
import com.docuMind.backend.model.StockForms.PartForm;
import com.docuMind.backend.model.StockForms.Receipt;
import com.docuMind.backend.model.StockMovement;
import com.docuMind.backend.model.StockReservation;
import com.docuMind.backend.model.StockViews.FreeLine;
import com.docuMind.backend.model.StockViews.InterventionParts;
import com.docuMind.backend.model.StockViews.MovementView;
import com.docuMind.backend.model.StockViews.PartLine;
import com.docuMind.backend.model.StockViews.PartView;
import com.docuMind.backend.model.enums.NotificationKind;
import com.docuMind.backend.model.enums.ReservationStatus;
import com.docuMind.backend.model.enums.StockMovementType;
import com.docuMind.backend.model.enums.UserRole;
import com.docuMind.backend.repository.InterventionRepository;
import com.docuMind.backend.repository.QuoteRepository;
import com.docuMind.backend.repository.SparePartRepository;
import com.docuMind.backend.repository.StockMovementRepository;
import com.docuMind.backend.repository.StockReservationRepository;

import jakarta.transaction.Transactional;

// The spare parts' store (plan_notifications_registry_stock_signatures.md, §4).
//   the catalogue   the storekeeper (and admins) create parts, receive them and count them; every PHOVA
//                   role but technicians reads it (the Chef de projet picks parts in the devis from it)
//   the workshop    InterventionService calls it, in the transaction of the step's button:
//                     step 11 validated (the client accepts the devis)  reserveFor: the devis' parts are held
//                     step 13 validated (« Sortie des pièces »)          issueFor: they leave the store; refused
//                                                                       while one has less on hand than needed
//                     the intervention cancelled                      releaseFor: what it held is given back
// What is on hand only changes with a StockMovement written in the same transaction.
// available = on hand − reserved. When it falls to a part's minimum (or under), the storekeepers are told,
// once, on the crossing (NotificationRequest, sent after the commit).
@Service
public class StockService {
    private final SparePartRepository partRepository;
    private final StockReservationRepository reservationRepository;
    private final StockMovementRepository movementRepository;
    private final QuoteRepository quoteRepository;
    private final InterventionRepository interventionRepository;
    private final ApplicationEventPublisher events;

    public StockService(SparePartRepository partRepository, StockReservationRepository reservationRepository,
                        StockMovementRepository movementRepository, QuoteRepository quoteRepository,
                        InterventionRepository interventionRepository, ApplicationEventPublisher events)
    {
        this.partRepository = partRepository;
        this.reservationRepository = reservationRepository;
        this.movementRepository = movementRepository;
        this.quoteRepository = quoteRepository;
        this.interventionRepository = interventionRepository;
        this.events = events;
    }

    // ------------------------------------------------------------------ the catalogue

    // by reference; the inactive ones only when asked
    @PreAuthorize("!hasRole('USER')")
    public List<PartView> listParts(boolean inactive)
    {
        Map<String, Integer> reserved = reservedByPart();
        return partRepository.findAllByOrderByReferenceAsc().stream()
            .filter(p -> inactive || p.isActive())
            .map(p -> PartView.of(p, reserved.getOrDefault(p.getId(), 0)))
            .toList();
    }

    @PreAuthorize("hasAnyRole('STOREKEEPER', 'ADMIN')")
    @Transactional
    public PartView createPart(PartForm form, Authentication caller)
    {
        String reference = form.reference().strip();
        checkReferenceFree(reference, null);
        SparePart part = new SparePart(reference, form.designation().strip());
        fill(part, form);
        part = partRepository.saveAndFlush(part);
        int initial = form.initialQuantity() == null ? 0 : form.initialQuantity();
        if (initial > 0)
        {
            part.setQuantityOnHand(initial);
            movementRepository.save(new StockMovement(part.getId(), StockMovementType.RECEIPT, initial, initial,
                    null, caller.getName(), "Stock initial", Instant.now()));
        }
        return PartView.of(part, 0);
    }

    // everything but the quantity, which only moves with a receipt or a count
    @PreAuthorize("hasAnyRole('STOREKEEPER', 'ADMIN')")
    @Transactional
    public PartView updatePart(String id, PartForm form, Authentication caller)
    {
        SparePart part = findForUpdate(id);
        String reference = form.reference().strip();
        checkReferenceFree(reference, id);
        int reserved = reservedOf(id);
        int before = part.getQuantityOnHand() - reserved;
        int minBefore = part.getMinQuantity();
        part.setReference(reference);
        part.setDesignation(form.designation().strip());
        fill(part, form);
        // a minimum raised above what is available is a crossing too
        if (before > minBefore && before <= part.getMinQuantity())
            warnLow(part, before, reserved, caller.getName());
        return PartView.of(part, reserved);
    }

    @PreAuthorize("hasAnyRole('STOREKEEPER', 'ADMIN')")
    @Transactional
    public PartView receive(String id, Receipt receipt, Authentication caller)
    {
        SparePart part = findForUpdate(id);
        int after = part.getQuantityOnHand() + receipt.quantity();
        part.setQuantityOnHand(after);
        movementRepository.save(new StockMovement(id, StockMovementType.RECEIPT, receipt.quantity(), after, null,
                caller.getName(), clean(receipt.comment()), Instant.now()));
        return PartView.of(part, reservedOf(id));
    }

    // the count of an inventory: what is on the shelf replaces the quantity, the difference is the movement
    @PreAuthorize("hasAnyRole('STOREKEEPER', 'ADMIN')")
    @Transactional
    public PartView count(String id, Count count, Authentication caller)
    {
        SparePart part = findForUpdate(id);
        int reserved = reservedOf(id);
        int before = part.getQuantityOnHand();
        int change = count.counted() - before;
        if (change == 0)
            return PartView.of(part, reserved);
        part.setQuantityOnHand(count.counted());
        movementRepository.save(new StockMovement(id, StockMovementType.ADJUSTMENT, change, count.counted(), null,
                caller.getName(), clean(count.comment()), Instant.now()));
        if (crossesMinimum(before - reserved, count.counted() - reserved, part.getMinQuantity()))
            warnLow(part, count.counted() - reserved, reserved, caller.getName());
        return PartView.of(part, reserved);
    }

    // a part's history, newest first, with the intervention of each taking out
    @PreAuthorize("!hasRole('USER')")
    public List<MovementView> movements(String id)
    {
        findPart(id);
        List<StockMovement> rows = movementRepository.findTop200ByPartIdOrderByOccurredAtDesc(id);
        Map<String, Intervention> interventions = interventionRepository.findAllById(rows.stream()
                .map(StockMovement::getInterventionId).filter(i -> i != null).distinct().toList()).stream()
            .collect(Collectors.toMap(Intervention::getId, Function.identity()));
        return rows.stream().map(m -> new MovementView(m.getId(), m.getType(), m.getQuantity(), m.getQuantityAfter(),
                m.getInterventionId(),
                m.getInterventionId() == null || !interventions.containsKey(m.getInterventionId()) ? null
                    : InterventionDetails.number(interventions.get(m.getInterventionId())),
                m.getActorEmail(), m.getComment(), m.getOccurredAt())).toList();
    }

    // ------------------------------------------------------------------ the workshop

    // Step 11 validated: the client accepts the devis. Its lines that name a part are held for the
    // intervention (the same part on two lines adds up). A devis accepted again (a revised one) first
    // gives back what the previous one held. A devis without such lines reserves nothing.
    @Transactional
    public void reserveFor(Intervention intervention, String actorEmail)
    {
        release(intervention.getId());
        Map<String, Integer> needed = neededFromQuote(intervention);
        for (Map.Entry<String, Integer> entry : needed.entrySet())
        {
            SparePart part = findForUpdate(entry.getKey());
            int reservedBefore = reservedOf(part.getId());
            int availableBefore = part.getQuantityOnHand() - reservedBefore;
            reservationRepository.save(new StockReservation(part.getId(), intervention.getId(), entry.getValue()));
            int availableAfter = availableBefore - entry.getValue();
            if (crossesMinimum(availableBefore, availableAfter, part.getMinQuantity()))
                warnLow(part, availableAfter, reservedBefore + entry.getValue(), actorEmail);
        }
    }

    // Step 13 validated (« Sortie des pièces »): every part the intervention holds leaves the store.
    // Refused, with what is short, while one has less on hand than it needs: nothing moves then.
    // Taking out what was reserved doesn't change what is available, so it never warns.
    @Transactional
    public void issueFor(Intervention intervention, String actorEmail)
    {
        List<StockReservation> held = reservationRepository.findByInterventionIdAndStatus(intervention.getId(), ReservationStatus.RESERVED);
        // what it needs of each part, all its reservations of it together
        Map<String, Integer> needed = new LinkedHashMap<>();
        held.forEach(r -> needed.merge(r.getPartId(), r.getQuantity(), Integer::sum));
        Map<String, SparePart> parts = new HashMap<>();
        List<String> shortages = new ArrayList<>();
        for (Map.Entry<String, Integer> entry : needed.entrySet())
        {
            SparePart part = findForUpdate(entry.getKey());
            parts.put(part.getId(), part);
            int quantity = entry.getValue();
            if (part.getQuantityOnHand() < quantity)
                shortages.add(part.getReference() + " (" + part.getDesignation() + ") : " + quantity
                        + " nécessaire" + (quantity > 1 ? "s" : "") + ", " + part.getQuantityOnHand() + " en stock");
        }
        if (!shortages.isEmpty())
            throw new StockException("Sortie impossible, stock insuffisant : " + String.join(" ; ", shortages)
                    + ". Réceptionnez les pièces au Magasin, puis validez.");

        Instant now = Instant.now();
        for (StockReservation r : held)
        {
            SparePart part = parts.get(r.getPartId());
            int after = part.getQuantityOnHand() - r.getQuantity();
            part.setQuantityOnHand(after);
            movementRepository.save(new StockMovement(part.getId(), StockMovementType.ISSUE, -r.getQuantity(), after,
                    intervention.getId(), actorEmail, "Sortie pour " + InterventionDetails.number(intervention), now));
            r.close(ReservationStatus.ISSUED, now);
        }
    }

    // the intervention is cancelled: what it still holds goes back to the available stock
    @Transactional
    public void releaseFor(Intervention intervention)
    {
        release(intervention.getId());
    }

    // Steps 12–13: each part the intervention needs, against what the store has. Before any reservation
    // (step 11 not reached, or an intervention older than the stock) its devis' parts show as PLANNED.
    @PreAuthorize("!hasRole('USER')")
    @Transactional // the devis' lines are read lazily
    public InterventionParts partsOf(String interventionId)
    {
        Intervention intervention = interventionRepository.findById(interventionId)
            .orElseThrow(() -> new RecordNotFoundException("Aucune intervention avec l'id " + interventionId + "."));
        Quote quote = intervention.getQuoteId() == null ? null : quoteRepository.findById(intervention.getQuoteId()).orElse(null);

        // what it holds, or what its devis plans: partId → [quantity, status]
        Map<String, Object[]> lines = new LinkedHashMap<>();
        List<StockReservation> reservations = reservationRepository.findByInterventionIdOrderByCreatedAtAsc(interventionId).stream()
            .filter(r -> r.getStatus() != ReservationStatus.RELEASED).toList();
        if (!reservations.isEmpty())
            reservations.forEach(r -> lines.merge(r.getPartId(), new Object[] { r.getQuantity(), r.getStatus().name() },
                    (a, b) -> new Object[] { (int) a[0] + (int) b[0], a[1] }));
        else
            neededFromQuote(quote).forEach((partId, quantity) -> lines.put(partId, new Object[] { quantity, "PLANNED" }));

        Map<String, SparePart> parts = partRepository.findByIdIn(lines.keySet()).stream()
            .collect(Collectors.toMap(SparePart::getId, Function.identity()));
        Map<String, Integer> reservedAll = reservedByPart();
        boolean shortage = false;
        List<PartLine> out = new ArrayList<>();
        for (Map.Entry<String, Object[]> line : lines.entrySet())
        {
            SparePart part = parts.get(line.getKey());
            if (part == null)
                continue;
            int quantity = (int) line.getValue()[0];
            String status = (String) line.getValue()[1];
            boolean toTakeOut = status.equals("RESERVED") || status.equals("PLANNED");
            int mine = status.equals("RESERVED") ? quantity : 0;
            boolean isShort = toTakeOut && part.getQuantityOnHand() < quantity;
            shortage |= isShort;
            out.add(new PartLine(part.getId(), part.getReference(), part.getDesignation(), part.getUnit(), quantity, status,
                    part.getQuantityOnHand(), reservedAll.getOrDefault(part.getId(), 0) - mine, isShort, part.getLocation()));
        }
        List<FreeLine> free = quote == null ? List.of() : quote.getLines().stream()
            .filter(l -> l.getPartId() == null)
            .map(l -> new FreeLine(l.getDesignation(), l.getQuantity())).toList();
        return new InterventionParts(out, free, shortage);
    }

    // ------------------------------------------------------------------ helpers

    // the crossing of the minimum: from above it to at it or under
    static boolean crossesMinimum(int availableBefore, int availableAfter, int minimum)
    {
        return availableBefore > minimum && availableAfter <= minimum;
    }

    private void warnLow(SparePart part, int available, int reserved, String actorEmail)
    {
        String body = available + " disponible" + (Math.abs(available) > 1 ? "s" : "")
                + (reserved > 0 ? " (" + part.getQuantityOnHand() + " en stock, " + reserved + " réservé" + (reserved > 1 ? "s" : "") + ")" : "")
                + " · seuil " + part.getMinQuantity();
        events.publishEvent(NotificationRequest.toRole(UserRole.STOREKEEPER, NotificationKind.STOCK,
                "Stock bas : " + part.getReference() + " · " + part.getDesignation(), body, "/magasin?piece=" + part.getId(), actorEmail));
    }

    private void release(String interventionId)
    {
        Instant now = Instant.now();
        reservationRepository.findByInterventionIdAndStatus(interventionId, ReservationStatus.RESERVED)
            .forEach(r -> r.close(ReservationStatus.RELEASED, now));
    }

    private Map<String, Integer> neededFromQuote(Intervention intervention)
    {
        if (intervention.getQuoteId() == null)
            return Map.of();
        return neededFromQuote(quoteRepository.findById(intervention.getQuoteId()).orElse(null));
    }

    // the devis' lines that name a part: partId → quantity, in the devis' order
    static Map<String, Integer> neededFromQuote(Quote quote)
    {
        Map<String, Integer> needed = new LinkedHashMap<>();
        if (quote == null)
            return needed;
        for (QuoteLine line : quote.getLines())
            if (line.getPartId() != null)
                needed.merge(line.getPartId(), line.getQuantity(), Integer::sum);
        return needed;
    }

    private Map<String, Integer> reservedByPart()
    {
        Map<String, Integer> out = new HashMap<>();
        for (Object[] row : reservationRepository.reservedByPart())
            out.put((String) row[0], ((Number) row[1]).intValue());
        return out;
    }

    private int reservedOf(String partId)
    {
        return (int) reservationRepository.reservedOf(partId);
    }

    private void fill(SparePart part, PartForm form)
    {
        String unit = clean(form.unit());
        part.setUnit(unit == null ? "pièce" : unit);
        part.setMinQuantity(form.minQuantity() == null ? 0 : form.minQuantity());
        part.setLocation(clean(form.location()));
        part.setUnitPrice(form.unitPrice());
        if (form.active() != null)
            part.setActive(form.active());
    }

    private void checkReferenceFree(String reference, String ownId)
    {
        partRepository.findByReferenceIgnoreCase(reference)
            .filter(other -> !other.getId().equals(ownId))
            .ifPresent(other -> { throw new DuplicateRecordException("La référence " + reference + " est déjà celle de « " + other.getDesignation() + " »."); });
    }

    private SparePart findPart(String id)
    {
        return partRepository.findById(id).orElseThrow(() -> new RecordNotFoundException("Aucune pièce avec l'id " + id + "."));
    }

    private SparePart findForUpdate(String id)
    {
        return partRepository.findForUpdate(id).orElseThrow(() -> new RecordNotFoundException("Aucune pièce avec l'id " + id + "."));
    }

    private static String clean(String text)
    {
        return text == null || text.isBlank() ? null : text.strip();
    }
}
