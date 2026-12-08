package com.dhoon.transfertracker.internal.team.domain;

import com.dhoon.transfertracker.internal.team.exception.InvalidLeagueCodeValueException;
import com.dhoon.transfertracker.internal.team.exception.InvalidTeamApiIdException;
import com.dhoon.transfertracker.internal.team.exception.InvalidTeamNameException;
import jakarta.persistence.*;
import lombok.*;

@Entity
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
@Table(
        uniqueConstraints = {
                @UniqueConstraint(name = "uk_team_api_football_id", columnNames = "api_football_id")
        }
)
public class Team {

    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "team_id")
    private Long id;

    @Column(name = "team_name", nullable = false)
    private String teamName;

    @Column(name = "api_football_id", nullable = false)
    private Long apiFootballId;

    @Enumerated(EnumType.STRING)
    @Column(name = "league_api_code")
    private LeagueCode leagueCode;

    @Column(name = "team_name_ko")
    private String teamNameKo;


    public static Team createTeam(String teamName, Long apiFootballId) {
        return new Team(teamName, apiFootballId);
    }

    public void assignKoTeamName(String teamNameKo) {
        this.teamNameKo = validateAndNormalizeTeamName(teamNameKo);
    }

    public void assignTeamLeague(LeagueCode leagueCode) {

        validateLeagueCode(leagueCode);

        this.leagueCode = leagueCode;
    }


    public String getDisplayName() {
        return teamNameKo != null && !teamNameKo.isBlank()
                ? teamNameKo : teamName;
    }



    // ================================================ //

    private Team(String teamName, Long apiFootballId) {
        if (apiFootballId == null || apiFootballId <= 0) {
            throw new InvalidTeamApiIdException();
        }

        String normalizedTeamName = validateAndNormalizeTeamName(teamName);

        this.teamName = normalizedTeamName;
        this.apiFootballId = apiFootballId;
    }

    private static String validateAndNormalizeTeamName(String teamName) {

        if (teamName == null) {
            throw new InvalidTeamNameException();
        }

        String normalizedTeamName = teamName.strip();

        if (normalizedTeamName.isEmpty() || normalizedTeamName.equalsIgnoreCase("null")) {
            throw new InvalidTeamNameException();
        }

        return normalizedTeamName;
    }


    private static void validateLeagueCode(LeagueCode leagueCode) {
        if (leagueCode == null || !leagueCode.isDomesticLeague()) {
            throw new InvalidLeagueCodeValueException();
        }
    }

}
