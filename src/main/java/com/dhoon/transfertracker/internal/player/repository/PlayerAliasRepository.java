package com.dhoon.transfertracker.internal.player.repository;

import com.dhoon.transfertracker.internal.player.domain.PlayerAlias;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;

public interface PlayerAliasRepository extends JpaRepository<PlayerAlias, Long> {
    List<PlayerAlias> findAllByNormalizedName(String normalizedName);
}
