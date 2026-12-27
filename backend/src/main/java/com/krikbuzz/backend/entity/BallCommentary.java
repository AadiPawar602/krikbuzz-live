
package com.krikbuzz.backend.entity;

import jakarta.persistence.*;
import java.time.LocalDateTime;

@Entity
@Table(name = "ball_commentaries")
public class BallCommentary {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @OneToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "ball_id", nullable = false, unique = true)
    private Ball ball;

    @Column(nullable = false, length = 500)
    private String commentary;

    @Enumerated(EnumType.STRING)
    @Column(length = 20)
    private Source source;

    @Column(nullable = false, updatable = false)
    private LocalDateTime createdAt;

    public enum Source {
        AI,
        FALLBACK,
        LEGACY
    }

    public BallCommentary() {
    }

    @PrePersist
    public void onCreate() {

        this.createdAt = LocalDateTime.now();

        if (this.source == null) {
            this.source = Source.LEGACY;
        }
    }

    public Long getId() {
        return id;
    }

    public Ball getBall() {
        return ball;
    }

    public void setBall(Ball ball) {
        this.ball = ball;
    }

    public String getCommentary() {
        return commentary;
    }

    public void setCommentary(String commentary) {
        this.commentary = commentary;
    }

    public Source getSource() {
        return source == null ? Source.LEGACY : source;
    }

    public void setSource(Source source) {
        this.source = source;
    }

    public LocalDateTime getCreatedAt() {
        return createdAt;
    }
}
