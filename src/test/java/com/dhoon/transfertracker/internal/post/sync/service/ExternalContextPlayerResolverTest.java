package com.dhoon.transfertracker.internal.post.sync.service;

import com.dhoon.transfertracker.external.football.client.ApiFootballHttpClient;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;
import java.time.LocalDate;
import java.util.*;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.*;

class ExternalContextPlayerResolverTest {
    private final ApiFootballHttpClient football = mock(ApiFootballHttpClient.class);
    private final ExternalContextPlayerResolver resolver = new ExternalContextPlayerResolver(football);
    private final JsonMapper mapper = new JsonMapper();
    private final LocalDate date = LocalDate.of(2026, 6, 1);

    private JsonNode profile(long id) {
        return mapper.readTree("""
            {"id":%d,"name":"A. Player","firstname":"Alex","lastname":"Player"}
            """.formatted(id));
    }

    private JsonNode history(long id, long club) {
        return mapper.readTree("""
            {"errors":[],"response":[{"player":{"id":%d},"transfers":[
              {"date":"2025-07-01","teams":{"in":{"id":%d}}},
              {"date":"2026-07-01","teams":{"in":{"id":999}}}
            ]}]}
            """.formatted(id, club));
    }

    @Test
    void exactNameAndDatedOriginResolve() {
        when(football.searchPlayerProfiles("Player")).thenReturn(List.of(profile(1), profile(2)));
        when(football.callExternalPlayerTransferApi(1L)).thenReturn(history(1, 10));
        when(football.callExternalPlayerTransferApi(2L)).thenReturn(history(2, 20));
        var result = resolver.resolve("Alex Player", 10L, date, new HashMap<>(), new HashMap<>());
        assertThat(result).isPresent();
        assertThat(result.orElseThrow().apiFootballId()).isEqualTo(1L);
    }

    @Test
    void twoMatchingOriginsAreAmbiguous() {
        when(football.searchPlayerProfiles("Player")).thenReturn(List.of(profile(1), profile(2)));
        when(football.callExternalPlayerTransferApi(1L)).thenReturn(history(1, 10));
        when(football.callExternalPlayerTransferApi(2L)).thenReturn(history(2, 10));
        assertThat(resolver.resolve("Alex Player", 10L, date, new HashMap<>(), new HashMap<>())).isEmpty();
    }

    @Test
    void unknownHistoryOfCompetitorPreventsAutomaticSelection() {
        when(football.searchPlayerProfiles("Player")).thenReturn(List.of(profile(1), profile(2)));
        when(football.callExternalPlayerTransferApi(1L)).thenReturn(history(1, 10));
        when(football.callExternalPlayerTransferApi(2L)).thenReturn(mapper.readTree("{\"errors\":[],\"response\":[]}"));
        assertThat(resolver.resolve("Alex Player", 10L, date, new HashMap<>(), new HashMap<>())).isEmpty();
    }

    @Test
    void missingOriginAndNonExactNameNeverRegister() {
        assertThat(resolver.resolve("Alex Player", null, date, new HashMap<>(), new HashMap<>())).isEmpty();
        verifyNoInteractions(football);
        when(football.searchPlayerProfiles("Player")).thenReturn(List.of(profile(1)));
        assertThat(resolver.resolve("Another Player", 10L, date, new HashMap<>(), new HashMap<>())).isEmpty();
        verify(football, never()).callExternalPlayerTransferApi(anyLong());
    }
}
