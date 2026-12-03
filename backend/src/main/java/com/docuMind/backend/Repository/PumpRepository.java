package com.docuMind.backend.repository;

import java.util.Collection;
import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import com.docuMind.backend.model.Pump;

@Repository
public interface PumpRepository extends JpaRepository<Pump, String>
{
    List<Pump> findAllByOrderByIdAsc();

    // a client's pumps (idx_pump_client)
    List<Pump> findByClientIdOrderByIdAsc(String clientId);

    List<Pump> findByIdIn(Collection<String> ids);
}
