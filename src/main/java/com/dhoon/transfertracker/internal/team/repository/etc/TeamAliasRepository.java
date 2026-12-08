package com.dhoon.transfertracker.internal.team.repository.etc;

import com.dhoon.transfertracker.internal.team.domain.etc.TeamAlias;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;

public interface TeamAliasRepository extends JpaRepository<TeamAlias, Long> {
    List<TeamAlias> findAllByNormalizedName(String normalizedName);
}
