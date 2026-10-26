package org.calcount.food.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import org.hibernate.annotations.CreationTimestamp;

/**
 * A person using the bot ({@code users}). Client accounts such as Telegram ids are in
 * {@link UserIdentity}. Column names come from Spring's snake_case naming strategy
 * (dailyGoalKcal is daily_goal_kcal).
 */
@Entity
@Table(name = "users")
public class AppUser {

    /** Used while the user has no time zone or language of their own (the columns are null). */
    public static final String DEFAULT_TIMEZONE = "UTC";
    /** Used while the user has no language of their own. */
    public static final Language DEFAULT_LANGUAGE = Language.EN;

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    /** IANA zone id ("Europe/Madrid"); null until the client reports one, read as UTC. */
    private String timezone;

    /** Interface language; null until set, read as English. */
    private Language language;

    /** ISO 3166-1 alpha-2 code ("ES"), null when unknown. Drives search ranking and the source chain. */
    private String country;

    /** Daily goal in kcal, above 0; null means no goal. */
    private Integer dailyGoalKcal;

    /** Opt-in (/share_off) to share the user's Open Food Facts contributions. */
    @Column(nullable = false)
    private boolean shareOff;

    /** Set by Hibernate on insert. */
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

    /** The stored zone, or {@value #DEFAULT_TIMEZONE} when none. */
    public String getTimezone() {
        return timezone != null ? timezone : DEFAULT_TIMEZONE;
    }

    public void setTimezone(String timezone) {
        this.timezone = timezone;
    }

    /** The stored language, or {@link #DEFAULT_LANGUAGE} when none. */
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
