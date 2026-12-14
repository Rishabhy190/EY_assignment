package com.hybridtrack.office;

import java.util.List;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface OfficeRepository extends JpaRepository<Office, UUID> {

    List<Office> findAllByOrderByName();
}
