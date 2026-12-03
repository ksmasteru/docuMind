package com.docuMind.backend.repository;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import com.docuMind.backend.model.Client;

// clients are never deleted: an old one is archived (active = false)
@Repository
public interface ClientRepository extends JpaRepository<Client, String>
{
    List<Client> findAllByOrderByNameAsc();

    Optional<Client> findByNumberIgnoreCase(String number);

    List<Client> findByIdIn(Collection<String> ids);
}
