package com.hybridtrack.org;

import com.hybridtrack.common.persistence.BaseEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;
import java.util.UUID;

/** A team with one line manager. Members may sit in different offices (see {@link User#getHomeOfficeId()}). */
@Entity
@Table(name = "team")
public class Team extends BaseEntity {

    @Column(nullable = false, unique = true)
    private String name;

    @Column(name = "manager_id")
    private UUID managerId;

    protected Team() {
    }

    public Team(String name, UUID managerId) {
        this.name = name;
        this.managerId = managerId;
    }

    public String getName() {
        return name;
    }

    public UUID getManagerId() {
        return managerId;
    }
}
