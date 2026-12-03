package com.docuMind.backend.repository;

import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import com.docuMind.backend.model.StockMovement;

// movements are only ever added (StockMovement is @Immutable): use save(), never delete
@Repository
public interface StockMovementRepository extends JpaRepository<StockMovement, String>
{
    // a part's history, newest first
    List<StockMovement> findTop200ByPartIdOrderByOccurredAtDesc(String partId);
}
