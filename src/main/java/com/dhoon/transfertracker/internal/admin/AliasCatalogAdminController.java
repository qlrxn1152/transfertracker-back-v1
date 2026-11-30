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

    @PostMapping("/backfill")
    public AliasCatalogBackfillService.Result backfill(
            @RequestParam AliasCatalogBackfillService.Kind kind,
            @RequestParam(required = false) Long afterId,
            @RequestParam(required = false) Integer batchSize) {
        return service.backfill(kind, afterId, batchSize);
    }
}
