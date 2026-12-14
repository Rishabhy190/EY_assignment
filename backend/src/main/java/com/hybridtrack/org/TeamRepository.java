package com.hybridtrack.org;

import java.util.List;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface TeamRepository extends JpaRepository<Team, UUID> {

    List<Team> findByManagerIdOrderByName(UUID managerId);

    boolean existsByIdAndManagerId(UUID teamId, UUID managerId);

    List<Team> findAllByOrderByName();
}
