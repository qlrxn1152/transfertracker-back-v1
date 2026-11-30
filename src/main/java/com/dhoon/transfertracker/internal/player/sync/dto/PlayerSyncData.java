package com.dhoon.transfertracker.internal.player.sync.dto;

public record PlayerSyncData(
        Long apiFootballId,
        String playerName,
        String fullName
) {
    public PlayerSyncData(Long apiFootballId, String playerName) { this(apiFootballId, playerName, null); }
}