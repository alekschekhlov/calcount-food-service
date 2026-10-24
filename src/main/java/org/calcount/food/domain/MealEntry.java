package org.calcount.food.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;

/** A diary entry. Nutrients are a snapshot: editing a food never rewrites history. */
@Entity
@Table(name = "meal_entries")
public class MealEntry {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false)
    private Long userId;

    private Long foodId;

    @Column(nullable = false)
    private UUID requestId;

    @Column(nullable = false)
    private short itemIndex;

    @Column(nullable = false)
    private String rawText;

    @Column(nullable = false)
    private String displayName;

    @Column(nullable = false, precision = 6, scale = 1)
    private BigDecimal grams;

    @Column(precision = 5, scale = 1)
    private BigDecimal pieces;

    @Column(nullable = false, precision = 6, scale = 1)
    private BigDecimal kcal;

    @Column(nullable = false, precision = 5, scale = 1)
    private BigDecimal protein;

    @Column(nullable = false, precision = 5, scale = 1)
    private BigDecimal fat;

    @Column(nullable = false, precision = 5, scale = 1)
    private BigDecimal carbs;

    @Column(nullable = false)
    private Source source;

    // The database fills eaten_at and created_at (DEFAULT now()).
    @Column(nullable = false, insertable = false, updatable = false)
    private Instant eatenAt;

    @Column(nullable = false)
    private LocalDate localDate;

    private Instant deletedAt;

    @Column(nullable = false, insertable = false, updatable = false)
    private Instant createdAt;

    protected MealEntry() {}

    public MealEntry(Long userId, Long foodId, UUID requestId, int itemIndex, String rawText,
            String displayName, BigDecimal grams, BigDecimal kcal, BigDecimal protein, BigDecimal fat,
            BigDecimal carbs, Source source, LocalDate localDate) {
        this.userId = userId;
        this.foodId = foodId;
        this.requestId = requestId;
        this.itemIndex = (short) itemIndex;
        this.rawText = rawText;
        this.displayName = displayName;
        this.grams = grams;
        this.kcal = kcal;
        this.protein = protein;
        this.fat = fat;
        this.carbs = carbs;
        this.source = source;
        this.localDate = localDate;
    }

    /** New weight: the snapshot is rescaled proportionally; a piece count no longer applies. */
    public void rescaleTo(BigDecimal newGrams) {
        BigDecimal target = newGrams.setScale(1, RoundingMode.HALF_UP);
        this.kcal = scaled(kcal, target);
        this.protein = scaled(protein, target);
        this.fat = scaled(fat, target);
        this.carbs = scaled(carbs, target);
        this.grams = target;
        this.pieces = null;
    }

    public void softDelete() {
        if (deletedAt == null) {
            this.deletedAt = Instant.now();
        }
    }

    private BigDecimal scaled(BigDecimal value, BigDecimal target) {
        return value.multiply(target).divide(grams, 1, RoundingMode.HALF_UP);
    }

    public Long getId() {
        return id;
    }

    public Long getUserId() {
        return userId;
    }

    public Long getFoodId() {
        return foodId;
    }

    public UUID getRequestId() {
        return requestId;
    }

    public int getItemIndex() {
        return itemIndex;
    }

    public String getRawText() {
        return rawText;
    }

    public String getDisplayName() {
        return displayName;
    }

    public BigDecimal getGrams() {
        return grams;
    }

    public BigDecimal getPieces() {
        return pieces;
    }

    public BigDecimal getKcal() {
        return kcal;
    }

    public BigDecimal getProtein() {
        return protein;
    }

    public BigDecimal getFat() {
        return fat;
    }

    public BigDecimal getCarbs() {
        return carbs;
    }

    public Source getSource() {
        return source;
    }

    public Instant getEatenAt() {
        return eatenAt;
    }

    public LocalDate getLocalDate() {
        return localDate;
    }

    public Instant getDeletedAt() {
        return deletedAt;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }
}
