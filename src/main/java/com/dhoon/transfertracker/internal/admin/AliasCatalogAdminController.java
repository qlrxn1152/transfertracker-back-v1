package com.dhoon.transfertracker.internal.admin;

import com.dhoon.transfertracker.internal.mapping.AliasCatalogBackfillService;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

@RestController
@RequiredArgsConstructor
@RequestMapping("/api/admin/aliases")
public class AliasCatalogAdminController {
    private final AliasCatalogBackfillService service;
    private final com.dhoon.transfertracker.internal.mapping.PlayerProfileAliasService profileService;

    private final com.dhoon.transfertracker.internal.mapping.FailedPlayerProfileService failedProfiles;

    @PostMapping("/failed-player-profiles")
    public com.dhoon.transfertracker.internal.mapping.FailedPlayerProfileService.Result enrichFailedPlayers(
            @RequestParam(defaultValue = "10") int limit,
            @RequestParam(defaultValue = "true") boolean dryRun) {
        return failedProfiles.enrich(limit, dryRun);
    }

    @PostMapping("/player-profiles/{apiFootballId}")
    public com.dhoon.transfertracker.internal.mapping.PlayerProfileAliasService.SingleResult enrichPlayerProfile(
            @PathVariable long apiFootballId) {
        return profileService.enrichByApiId(apiFootballId);
    }

    @PostMapping("/player-profiles")
    public com.dhoon.transfertracker.internal.mapping.PlayerProfileAliasService.Result enrichPlayerProfiles(
            @RequestParam(defaultValue = "1") int page) {
        return profileService.enrich(page);
    }

    @PostMapping("/short-names/backfill")
    public AliasCatalogBackfillService.ShortNameResult backfillShortNames(
            @RequestParam(required = false) Long afterId,
            @RequestParam(required = false) Integer batchSize) {
        return service.backfillShortNames(afterId, batchSize);
    }

    @PostMapping("/backfill")
    public AliasCatalogBackfillService.Result backfill(
            @RequestParam AliasCatalogBackfillService.Kind kind,
            @RequestParam(required = false) Long afterId,
            @RequestParam(required = false) Integer batchSize) {
        return service.backfill(kind, afterId, batchSize);
    }
}
