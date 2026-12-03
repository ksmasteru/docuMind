package com.docuMind.backend.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import com.docuMind.backend.model.UserSignature;

// signatures are only ever added (UserSignature is @Immutable): never delete one, a report may show it
@Repository
public interface UserSignatureRepository extends JpaRepository<UserSignature, String> {}
