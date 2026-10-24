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

    /** Used while the user has no time zone or language of their own (the columns are null). */
    public static final String DEFAULT_TIMEZONE = "UTC";
    public static final Language DEFAULT_LANGUAGE = Language.EN;

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    private String timezone;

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
        return timezone != null ? timezone : DEFAULT_TIMEZONE;
    }

    public void setTimezone(String timezone) {
        this.timezone = timezone;
    }

    public Language getLanguage() {
        return language != null ? language : DEFAULT_LANGUAGE;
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
