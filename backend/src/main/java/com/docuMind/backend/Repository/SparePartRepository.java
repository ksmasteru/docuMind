package com.docuMind.backend.repository;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import com.docuMind.backend.model.SparePart;

import jakarta.persistence.LockModeType;

// parts are never deleted: an old one is set inactive
@Repository
public interface SparePartRepository extends JpaRepository<SparePart, String>
{
    List<SparePart> findAllByOrderByReferenceAsc();

    Optional<SparePart> findByReferenceIgnoreCase(String reference);

    List<SparePart> findByIdIn(Collection<String> ids);

    // the part, its row locked until the transaction ends: two people changing its quantity at the same
    // time wait for each other instead of losing one of the changes
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select p from SparePart p where p.id = :id")
    Optional<SparePart> findForUpdate(@Param("id") String id);
}
