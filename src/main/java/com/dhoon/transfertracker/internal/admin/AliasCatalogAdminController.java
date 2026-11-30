package com.dhoon.transfertracker.internal.admin;

import com.dhoon.transfertracker.internal.mapping.AliasCatalogBackfillService;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

@RestController
@RequiredArgsConstructor
@RequestMapping("/api/admin/aliases")
public class AliasCatalogAdminController {
    private final AliasCatalogBackfillService service;

    @PostMapping("/backfill")
    public AliasCatalogBackfillService.Result backfill(
            @RequestParam AliasCatalogBackfillService.Kind kind,
            @RequestParam(required = false) Long afterId,
            @RequestParam(required = false) Integer batchSize) {
        return service.backfill(kind, afterId, batchSize);
    }
}
