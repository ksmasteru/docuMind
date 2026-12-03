package com.docuMind.backend.repository;

import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import com.docuMind.backend.model.StockReservation;
import com.docuMind.backend.model.enums.ReservationStatus;

@Repository
public interface StockReservationRepository extends JpaRepository<StockReservation, String>
{
    List<StockReservation> findByInterventionIdOrderByCreatedAtAsc(String interventionId);

    List<StockReservation> findByInterventionIdAndStatus(String interventionId, ReservationStatus status);

    // what every intervention holds of one part
    @Query("select coalesce(sum(r.quantity), 0) from StockReservation r where r.partId = :partId and r.status = com.docuMind.backend.model.enums.ReservationStatus.RESERVED")
    long reservedOf(@Param("partId") String partId);

    // the same for every part at once: rows of [partId, quantity]
    @Query("select r.partId, sum(r.quantity) from StockReservation r where r.status = com.docuMind.backend.model.enums.ReservationStatus.RESERVED group by r.partId")
    List<Object[]> reservedByPart();
}
