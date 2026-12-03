package com.docuMind.backend.repository;

import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import com.docuMind.backend.model.PumpCatalogEntry;

// the list of manufacturers and pump types (PumpCatalogService)
@Repository
public interface PumpCatalogRepository extends JpaRepository<PumpCatalogEntry, String> {

    boolean existsByEntryKey(String entryKey);

    List<PumpCatalogEntry> findAllByOrderByManufacturerAscTypeAsc();
}
