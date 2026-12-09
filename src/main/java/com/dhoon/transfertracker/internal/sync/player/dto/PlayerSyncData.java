package com.dhoon.transfertracker.internal.sync.player.dto;

public record PlayerSyncData(
        Long apiFootballId,
        String playerName,
        String fullName
) {
    public PlayerSyncData(Long apiFootballId, String playerName) { this(apiFootballId, playerName, null); }
}