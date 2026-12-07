package com.dhoon.transfertracker.internal.resolver;

import com.dhoon.transfertracker.etc.mapping.EntityNameNormalizer;
import com.dhoon.transfertracker.internal.player.domain.Player;
import com.dhoon.transfertracker.internal.player.repository.PlayerRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class PlayerNameResolver {

    private final PlayerRepository playerRepository;

    public List<Player> findCandidates(String name) {

        if (name == null || name.isBlank()) {
            return List.of();
        }

        String strippedName = name.strip();

        List<Player> exactMatches = playerRepository.findAllByAnyDisplayName(strippedName);
        if (!exactMatches.isEmpty()) {
            return exactMatches;
        }

        String normalizedName = EntityNameNormalizer.normalize(strippedName);
        if (normalizedName.isBlank()) {
            return List.of();
        }

        List<Player> aliasMatches = playerRepository.findAllByAliasKey(normalizedName);
        if (!aliasMatches.isEmpty()) {
            return aliasMatches;
        }

        String abbreviatedName = abbreviate(strippedName);
        if (abbreviatedName == null) {
            return List.of();
        }

        List<Player> abbreviatedMatches = playerRepository.findAllByAnyDisplayName(abbreviatedName);
        if (!abbreviatedMatches.isEmpty()) {
            return abbreviatedMatches;
        }

        String normalizedAbbreviatedName = EntityNameNormalizer.normalize(abbreviatedName);

        return playerRepository.findAllByAliasKey(normalizedAbbreviatedName);
    }

    private String abbreviate(String name) {

        if (!name.matches(
                "[\\p{IsLatin}]+(?:[-'’][\\p{IsLatin}]+)* "
                        + "[\\p{IsLatin}]+(?:[-'’][\\p{IsLatin}]+)*"
        )) {
            return null;
        }

        int space = name.indexOf(' ');

        return name.substring(0, 1)
                + ". "
                + name.substring(space + 1);
    }
}