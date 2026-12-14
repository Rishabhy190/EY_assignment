package com.hybridtrack.office;

import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface OfficeNetworkRepository extends JpaRepository<OfficeNetwork, UUID> {
}
