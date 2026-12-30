package com.valeerp.sales;

public record SalesTeamResponse(Long id, String code, String name, Long leaderUserId, Long territoryId, String description,
        java.time.Instant createdAt, String createdBy, java.time.Instant updatedAt, String updatedBy) {

    public static SalesTeamResponse from(SalesTeam team) {
        return new SalesTeamResponse(
                team.getId(), team.getCode(), team.getName(),
                team.getLeaderUserId(), team.getTerritoryId(), team.getDescription(),
                team.getCreatedAt(), team.getCreatedBy(), team.getUpdatedAt(), team.getUpdatedBy());
    }
}
