package com.leadsgen.accounting.auth;

import com.leadsgen.accounting.auth.domain.Role;
import com.leadsgen.accounting.auth.domain.RoleCode;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface RoleRepository extends JpaRepository<Role, UUID> {

  Optional<Role> findByCode(RoleCode code);
}
