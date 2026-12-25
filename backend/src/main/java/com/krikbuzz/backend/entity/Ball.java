
package com.krikbuzz.backend.entity;

import jakarta.persistence.*;
import java.time.LocalDateTime;

@Entity
@Table(name = "balls", uniqueConstraints = {
        @UniqueConstraint(name = "uk_match_sequence", columnNames = { "match_id", "seq" })
})
public class Ball {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "match_id", nullable = false)
    private Match match;

    @Column(nullable = false)
    private Integer cycleNumber = 1;

    @Column(nullable = false)
    private Long seq;

    @Column(nullable = false)
    private Integer innings;

    @Column(nullable = false)
    private Integer overNumber;

    @Column(nullable = false)
    private Integer ballNumber;

    @Column(length = 100)
    private String batterName;

    @Column(nullable = false)
    private Integer batterRuns;

    @Column(nullable = false)
    private Integer extraRuns;

    @Column(nullable = false)
    private Integer totalRuns;

    @Column(nullable = false)
    private Boolean wicket = false;

    @Column(nullable = false)
    private Boolean legalDelivery = true;

    @Column(length = 50)
    private String wicketType;

    @Column(nullable = false, updatable = false)
    private LocalDateTime createdAt = LocalDateTime.now();

    public Ball() {
    }

    public Long getId() {
        return id;
    }

    public Integer getCycleNumber() {
        return cycleNumber;
    }

    public Match getMatch() {
        return match;
    }

    public Long getSeq() {
        return seq;
    }

    public Integer getInnings() {
        return innings;
    }

    public Integer getOverNumber() {
        return overNumber;
    }

    public Integer getBallNumber() {
        return ballNumber;
    }

    public String getBatterName() {
        return batterName;
    }

    public Integer getBatterRuns() {
        return batterRuns;
    }

    public Integer getExtraRuns() {
        return extraRuns;
    }

    public Integer getTotalRuns() {
        return totalRuns;
    }

    public Boolean getWicket() {
        return wicket;
    }

    public Boolean getLegalDelivery() {
        return legalDelivery;
    }

    public String getWicketType() {
        return wicketType;
    }

    public LocalDateTime getCreatedAt() {
        return createdAt;
    }

    public void setCycleNumber(Integer cycleNumber) {
        this.cycleNumber = cycleNumber;
    }

    public void setMatch(Match match) {
        this.match = match;
    }

    public void setSeq(Long seq) {
        this.seq = seq;
    }

    public void setInnings(Integer innings) {
        this.innings = innings;
    }

    public void setOverNumber(Integer overNumber) {
        this.overNumber = overNumber;
    }

    public void setBallNumber(Integer ballNumber) {
        this.ballNumber = ballNumber;
    }

    public void setBatterName(String batterName) {
        this.batterName = batterName;
    }

    public void setBatterRuns(Integer batterRuns) {
        this.batterRuns = batterRuns;
    }

    public void setExtraRuns(Integer extraRuns) {
        this.extraRuns = extraRuns;
    }

    public void setTotalRuns(Integer totalRuns) {
        this.totalRuns = totalRuns;
    }

    public void setWicket(Boolean wicket) {
        this.wicket = wicket;
    }

    public void setLegalDelivery(Boolean legalDelivery) {
        this.legalDelivery = legalDelivery;
    }

    public void setWicketType(String wicketType) {
        this.wicketType = wicketType;
    }
}
