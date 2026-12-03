package com.docuMind.backend.services;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.test.util.ReflectionTestUtils;

import com.docuMind.backend.exception.StockException;
import com.docuMind.backend.model.Intervention;
import com.docuMind.backend.model.NotificationRequest;
import com.docuMind.backend.model.Quote;
import com.docuMind.backend.model.QuoteLine;
import com.docuMind.backend.model.SparePart;
import com.docuMind.backend.model.StockMovement;
import com.docuMind.backend.model.StockReservation;
import com.docuMind.backend.model.enums.InterventionOrigin;
import com.docuMind.backend.model.enums.ReservationStatus;
import com.docuMind.backend.model.enums.StockMovementType;
import com.docuMind.backend.model.enums.UserRole;
import com.docuMind.backend.repository.InterventionRepository;
import com.docuMind.backend.repository.QuoteRepository;
import com.docuMind.backend.repository.SparePartRepository;
import com.docuMind.backend.repository.StockMovementRepository;
import com.docuMind.backend.repository.StockReservationRepository;

// The store's rules in the workshop loop (StockService): reserve at step 11, take out at step 13 (refused
// while short), give back on a cancel, warn the storekeepers when a part crosses its minimum.
// Without Spring or a database: the repositories are mocks.
class StockRulesTest {

    private SparePartRepository parts;
    private StockReservationRepository reservations;
    private StockMovementRepository movements;
    private QuoteRepository quotes;
    private ApplicationEventPublisher events;
    private StockService stock;

    private SparePart bearing;  // 4 on hand, minimum 2
    private SparePart seal;     // 1 on hand
    private Intervention intervention;

    @BeforeEach
    void setUp()
    {
        parts = mock(SparePartRepository.class);
        reservations = mock(StockReservationRepository.class);
        movements = mock(StockMovementRepository.class);
        quotes = mock(QuoteRepository.class);
        events = mock(ApplicationEventPublisher.class);
        stock = new StockService(parts, reservations, movements, quotes, mock(InterventionRepository.class), events);

        bearing = part("p-bearing", "6309-2RS", "Roulement 6309", 4, 2);
        seal = part("p-seal", "GM-45", "Garniture mécanique", 1, 0);
        when(parts.findForUpdate("p-bearing")).thenReturn(Optional.of(bearing));
        when(parts.findForUpdate("p-seal")).thenReturn(Optional.of(seal));

        intervention = new Intervention(InterventionOrigin.CLIENT, null, "sales@phova.com", "PHB3-J-07", "Fuite", false);
        ReflectionTestUtils.setField(intervention, "id", "i1");
        intervention.setQuoteId("q1");
    }

    @Test
    void theAcceptedDevisReservesItsStoreLinesOnly()
    {
        // two lines of the bearing add up; the typed line is outside the store
        Quote quote = quote(line("Roulement 6309", 1, "p-bearing"), line("Roulement 6309", 1, "p-bearing"), line("Nettoyage", 1, null));
        when(quotes.findById("q1")).thenReturn(Optional.of(quote));
        when(reservations.findByInterventionIdAndStatus("i1", ReservationStatus.RESERVED)).thenReturn(List.of());
        when(reservations.reservedOf("p-bearing")).thenReturn(0L);

        stock.reserveFor(intervention, "sales@phova.com");

        ArgumentCaptor<StockReservation> saved = ArgumentCaptor.forClass(StockReservation.class);
        verify(reservations, times(1)).save(saved.capture());
        assertEquals("p-bearing", saved.getValue().getPartId());
        assertEquals(2, saved.getValue().getQuantity());
        // 4 available → 2: the minimum is reached, the storekeepers are told once
        ArgumentCaptor<Object> warned = ArgumentCaptor.forClass(Object.class);
        verify(events).publishEvent(warned.capture());
        NotificationRequest request = (NotificationRequest) warned.getValue();
        assertEquals(UserRole.STOREKEEPER, request.role());
        assertTrue(request.title().contains("6309-2RS"));
        assertEquals("sales@phova.com", request.exceptEmail());
    }

    @Test
    void aDevisAcceptedAgainGivesBackWhatThePreviousOneHeld()
    {
        StockReservation old = new StockReservation("p-seal", "i1", 1);
        when(reservations.findByInterventionIdAndStatus("i1", ReservationStatus.RESERVED)).thenReturn(List.of(old));
        when(quotes.findById("q1")).thenReturn(Optional.of(quote()));

        stock.reserveFor(intervention, "sales@phova.com");

        assertEquals(ReservationStatus.RELEASED, old.getStatus());
        verify(reservations, never()).save(any());
    }

    @Test
    void stepThirteenIsRefusedWhileAPartIsShortAndNothingMoves()
    {
        StockReservation bearings = new StockReservation("p-bearing", "i1", 2);
        StockReservation seals = new StockReservation("p-seal", "i1", 3); // 1 on hand
        when(reservations.findByInterventionIdAndStatus("i1", ReservationStatus.RESERVED)).thenReturn(List.of(bearings, seals));

        StockException refused = assertThrows(StockException.class, () -> stock.issueFor(intervention, "store@phova.com"));
        assertTrue(refused.getMessage().contains("GM-45"));
        assertFalse(refused.getMessage().contains("6309-2RS"), "only what is short is listed");
        assertEquals(4, bearing.getQuantityOnHand());
        assertEquals(1, seal.getQuantityOnHand());
        assertEquals(ReservationStatus.RESERVED, bearings.getStatus());
        verify(movements, never()).save(any());
    }

    @Test
    void stepThirteenTakesThePartsOut()
    {
        StockReservation bearings = new StockReservation("p-bearing", "i1", 2);
        when(reservations.findByInterventionIdAndStatus("i1", ReservationStatus.RESERVED)).thenReturn(List.of(bearings));

        stock.issueFor(intervention, "store@phova.com");

        assertEquals(2, bearing.getQuantityOnHand());
        assertEquals(ReservationStatus.ISSUED, bearings.getStatus());
        ArgumentCaptor<StockMovement> moved = ArgumentCaptor.forClass(StockMovement.class);
        verify(movements).save(moved.capture());
        assertEquals(StockMovementType.ISSUE, moved.getValue().getType());
        assertEquals(-2, moved.getValue().getQuantity());
        assertEquals(2, moved.getValue().getQuantityAfter());
        assertEquals("i1", moved.getValue().getInterventionId());
        // taking out what was reserved doesn't change what is available: no warning
        verify(events, never()).publishEvent(any());
    }

    @Test
    void aCancelGivesBackWhatTheInterventionHeld()
    {
        StockReservation held = new StockReservation("p-bearing", "i1", 2);
        when(reservations.findByInterventionIdAndStatus("i1", ReservationStatus.RESERVED)).thenReturn(List.of(held));
        stock.releaseFor(intervention);
        assertEquals(ReservationStatus.RELEASED, held.getStatus());
    }

    @Test
    void theWarningIsOnTheCrossingOnly()
    {
        assertTrue(StockService.crossesMinimum(3, 2, 2), "down to the minimum");
        assertTrue(StockService.crossesMinimum(1, -1, 0), "past zero");
        assertFalse(StockService.crossesMinimum(2, 1, 2), "already under it");
        assertFalse(StockService.crossesMinimum(5, 3, 2), "still above it");
    }

    @Test
    void theDevisLinesThatNameAPartAddUp()
    {
        Map<String, Integer> needed = StockService.neededFromQuote(quote(line("A", 2, "p1"), line("B", 1, null), line("A", 3, "p1"), line("C", 1, "p2")));
        assertEquals(Map.of("p1", 5, "p2", 1), needed);
        assertEquals(List.of("p1", "p2"), new ArrayList<>(needed.keySet()), "in the devis' order");
    }

    // ------------------------------------------------------------------ helpers

    private static SparePart part(String id, String reference, String designation, int onHand, int minimum)
    {
        SparePart part = new SparePart(reference, designation);
        ReflectionTestUtils.setField(part, "id", id);
        part.setQuantityOnHand(onHand);
        part.setMinQuantity(minimum);
        return part;
    }

    private static QuoteLine line(String designation, int quantity, String partId)
    {
        QuoteLine line = new QuoteLine(designation, quantity, new BigDecimal("100.00"));
        line.setPartId(partId);
        return line;
    }

    private static Quote quote(QuoteLine... lines)
    {
        Quote quote = new Quote("i1", 1, "pl@phova.com");
        quote.setLines(List.of(lines));
        return quote;
    }
}
