package com.hybridtrack.office;

import com.hybridtrack.common.persistence.BaseEntity;
import com.hybridtrack.office.domain.NetworkType;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Table;
import java.util.UUID;

/** A public egress IP range (CIDR) of an office LAN or of the corporate VPN. */
@Entity
@Table(name = "office_network")
public class OfficeNetwork extends BaseEntity {

    @Column(name = "office_id")
    private UUID officeId;

    @Column(nullable = false)
    private String cidr;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private NetworkType type;

    @Column(nullable = false)
    private String label;

    protected OfficeNetwork() {
    }

    public UUID getOfficeId() {
        return officeId;
    }

    public String getCidr() {
        return cidr;
    }

    public NetworkType getType() {
        return type;
    }

    public String getLabel() {
        return label;
    }
}
