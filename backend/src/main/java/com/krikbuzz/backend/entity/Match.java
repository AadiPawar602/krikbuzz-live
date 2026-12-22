
package com.krikbuzz.backend.entity;

import jakarta.persistence.*;
import java.time.LocalDateTime;

@Entity
@Table(name = "matches")
public class Match {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "match_code", nullable = false, unique = true, length = 50)
    private String matchCode;

    @Column(nullable = false, length = 150)
    private String name;

    @Column(nullable = false, length = 100)
    private String team1;

    @Column(nullable = false, length = 100)
    private String team2;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private MatchStatus status = MatchStatus.UPCOMING;

    @Column(nullable = false)
    private Integer currentInnings = 1;

    @Column(nullable = false)
    private Integer currentCycle = 1;

    @Column(nullable = false, updatable = false)
    private LocalDateTime createdAt = LocalDateTime.now();

    public Match() {
    }

    public Match(String matchCode, String name, String team1, String team2) {
        this.matchCode = matchCode;
        this.name = name;
        this.team1 = team1;
        this.team2 = team2;
    }

    public Long getId() {
        return id;
    }

    public String getMatchCode() {
        return matchCode;
    }

    public String getName() {
        return name;
    }

    public String getTeam1() {
        return team1;
    }

    public String getTeam2() {
        return team2;
    }

    public MatchStatus getStatus() {
        return status;
    }

    public Integer getCurrentInnings() {
        return currentInnings;
    }

    public Integer getCurrentCycle() {
        return currentCycle;
    }

    public LocalDateTime getCreatedAt() {
        return createdAt;
    }

    public void setMatchCode(String matchCode) {
        this.matchCode = matchCode;
    }

    public void setName(String name) {
        this.name = name;
    }

    public void setTeam1(String team1) {
        this.team1 = team1;
    }

    public void setTeam2(String team2) {
        this.team2 = team2;
    }

    public void setStatus(MatchStatus status) {
        this.status = status;
    }

    public void setCurrentInnings(Integer currentInnings) {
        this.currentInnings = currentInnings;
    }

    public void setCurrentCycle(Integer currentCycle) {
        this.currentCycle = currentCycle;
    }
}
