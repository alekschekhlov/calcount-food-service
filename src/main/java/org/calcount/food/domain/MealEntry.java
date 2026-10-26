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

/**
 * A diary entry ({@code meal_entries}). Nutrients are a snapshot: editing a food never rewrites
 * history. (request_id, item_index) is unique, which makes logging idempotent. Entries are
 * soft-deleted through {@code deleted_at}. Portion values (kcal, protein, fat, carbs) are for the
 * eaten grams, not per 100 g.
 */
@Entity
@Table(name = "meal_entries")
public class MealEntry {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    /** Owner; deleting the user deletes the entries. */
    @Column(nullable = false)
    private Long userId;

    /** The food, null for an llm_estimate item or after the food was deleted. */
    private Long foodId;

    /** Id of the user message that produced the entry. */
    @Column(nullable = false)
    private UUID requestId;

    /** Position of the item within its message, 0-based. */
    @Column(nullable = false)
    private short itemIndex;

    /** What the user typed ("banana 150 grams"). */
    @Column(nullable = false)
    private String rawText;

    /** Name shown in the diary ("Banana"). */
    @Column(nullable = false)
    private String displayName;

    /** Eaten weight in g, above 0 and up to 5000. */
    @Column(nullable = false, precision = 6, scale = 1)
    private BigDecimal grams;

    /** Piece count when logged by pieces, else null. */
    @Column(precision = 5, scale = 1)
    private BigDecimal pieces;

    /** Energy of the portion in kcal. */
    @Column(nullable = false, precision = 6, scale = 1)
    private BigDecimal kcal;

    /** Protein of the portion in g. */
    @Column(nullable = false, precision = 5, scale = 1)
    private BigDecimal protein;

    /** Fat of the portion in g. */
    @Column(nullable = false, precision = 5, scale = 1)
    private BigDecimal fat;

    /** Carbohydrates of the portion in g. */
    @Column(nullable = false, precision = 5, scale = 1)
    private BigDecimal carbs;

    /** Where the nutrient values came from. */
    @Column(nullable = false)
    private Source source;

    // The database fills eaten_at and created_at (DEFAULT now()).
    @Column(nullable = false, insertable = false, updatable = false)
    private Instant eatenAt;

    /** The day in the user's time zone when the entry was logged; what day totals group by. */
    @Column(nullable = false)
    private LocalDate localDate;

    /** Time of the soft delete; null for a live entry. */
    private Instant deletedAt;

    @Column(nullable = false, insertable = false, updatable = false)
    private Instant createdAt;

    protected MealEntry() {}

    /** Creates an entry; eaten_at and created_at are filled by the database. */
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

    /**
     * New weight: the snapshot is rescaled proportionally (rounded half up to 0.1); a piece count
     * no longer applies.
     *
     * @param newGrams new weight in g, above 0
     */
    public void rescaleTo(BigDecimal newGrams) {
        BigDecimal target = newGrams.setScale(1, RoundingMode.HALF_UP);
        this.kcal = scaled(kcal, target);
        this.protein = scaled(protein, target);
        this.fat = scaled(fat, target);
        this.carbs = scaled(carbs, target);
        this.grams = target;
        this.pieces = null;
    }

    /** Marks the entry deleted; a repeat keeps the first deletion time. */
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
