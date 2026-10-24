package org.calcount.food.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import org.hibernate.annotations.CreationTimestamp;

@Entity
@Table(name = "users")
public class AppUser {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false)
    private String timezone;

    @Column(nullable = false)
    private Language language;

    private String country;

    private Integer dailyGoalKcal;

    @Column(nullable = false)
    private boolean shareOff;

    @CreationTimestamp
    @Column(nullable = false, updatable = false)
    private Instant createdAt;

    protected AppUser() {}

    public AppUser(String timezone, Language language, String country) {
        this.timezone = timezone;
        this.language = language;
        this.country = country;
    }

    public Long getId() {
        return id;
    }

    public String getTimezone() {
        return timezone;
    }

    public void setTimezone(String timezone) {
        this.timezone = timezone;
    }

    public Language getLanguage() {
        return language;
    }

    public void setLanguage(Language language) {
        this.language = language;
    }

    public String getCountry() {
        return country;
    }

    public void setCountry(String country) {
        this.country = country;
    }

    public Integer getDailyGoalKcal() {
        return dailyGoalKcal;
    }

    public void setDailyGoalKcal(Integer dailyGoalKcal) {
        this.dailyGoalKcal = dailyGoalKcal;
    }

    public boolean isShareOff() {
        return shareOff;
    }

    public void setShareOff(boolean shareOff) {
        this.shareOff = shareOff;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }
}
