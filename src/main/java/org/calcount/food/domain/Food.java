package org.calcount.food.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.math.BigDecimal;
import java.time.Instant;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.annotations.UpdateTimestamp;
import org.hibernate.type.SqlTypes;

/**
 * A product or a personal recipe ({@code foods}); nutrients per 100 g. {@code owner_user_id} null
 * means shared, otherwise the food is personal and visible to its owner only. Display names live in
 * {@link FoodName}, not here. The database enforces ranges and that macros sum to at most 100.5 g
 * per 100 g. Outside foods are inserted by native SQL in {@code FoodRepository}. The columns with
 * {@code _100g} or {@code _g} carry explicit {@code @Column} names because the snake_case naming
 * strategy would map {@code kcal100g} to {@code kcal100g}, not {@code kcal_100g}.
 */
@Entity
@Table(name = "foods")
public class Food {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    /** Product or recipe; a recipe always has an owner. */
    @Column(nullable = false)
    private FoodKind kind;

    /** Internal name (English where known); what users see is chosen from {@link FoodName}. */
    @Column(nullable = false)
    private String canonicalName;

    /** Brand, null for generic foods. */
    private String brand;

    /** Normalized barcode of 8 to 14 digits; null for generic foods and recipes. */
    private String barcode;

    /** Energy in kcal per 100 g, 0 to 900, one decimal. */
    @Column(name = "kcal_100g", nullable = false, precision = 5, scale = 1)
    private BigDecimal kcal100g;

    /** Protein in g per 100 g, 0 to 100. */
    @Column(name = "protein_100g", nullable = false, precision = 4, scale = 1)
    private BigDecimal protein100g;

    /** Fat in g per 100 g, 0 to 100. */
    @Column(name = "fat_100g", nullable = false, precision = 4, scale = 1)
    private BigDecimal fat100g;

    /** Carbohydrates in g per 100 g, 0 to 100. */
    @Column(name = "carbs_100g", nullable = false, precision = 4, scale = 1)
    private BigDecimal carbs100g;

    /** Typical portion or one piece in g; null when unknown. */
    @Column(name = "serving_g", precision = 6, scale = 1)
    private BigDecimal servingG;

    /** Where the values come from. */
    @Column(nullable = false)
    private Source source;

    /** Id in the source (Open Food Facts code, USDA fdcId); with {@code source} unique among shared foods. */
    private String sourceRef;

    /** Trust level; new rows start as {@link Verification#VERIFIED}. */
    @Column(nullable = false)
    private Verification verification = Verification.VERIFIED;

    /** When the record was last compared with Open Food Facts for an upgrade; null if never. */
    private Instant offCheckedAt;

    /** ISO country codes where the product is sold, used to rank search results; empty when unknown. */
    @JdbcTypeCode(SqlTypes.ARRAY)
    @Column(nullable = false, columnDefinition = "text[]")
    private String[] countries = new String[0];

    /** Owner; null means a shared food. */
    private Long ownerUserId;

    /** Weight of the finished dish in g; recipes only, null for products. */
    @Column(name = "cooked_weight_g", precision = 7, scale = 1)
    private BigDecimal cookedWeightG;

    /** Number of pieces the recipe makes; recipes only. */
    private Integer pieces;

    /** Set by Hibernate on insert. */
    @CreationTimestamp
    @Column(nullable = false, updatable = false)
    private Instant createdAt;

    /** Refreshed by Hibernate on every update. */
    @UpdateTimestamp
    @Column(nullable = false)
    private Instant updatedAt;

    protected Food() {}

    /** A food with the required fields; the rest is set through the setters. */
    public Food(FoodKind kind, String canonicalName, BigDecimal kcal100g, BigDecimal protein100g,
            BigDecimal fat100g, BigDecimal carbs100g, Source source) {
        this.kind = kind;
        this.canonicalName = canonicalName;
        this.kcal100g = kcal100g;
        this.protein100g = protein100g;
        this.fat100g = fat100g;
        this.carbs100g = carbs100g;
        this.source = source;
    }

    public Long getId() {
        return id;
    }

    public FoodKind getKind() {
        return kind;
    }

    public String getCanonicalName() {
        return canonicalName;
    }

    public String getBrand() {
        return brand;
    }

    public void setBrand(String brand) {
        this.brand = brand;
    }

    public String getBarcode() {
        return barcode;
    }

    public void setBarcode(String barcode) {
        this.barcode = barcode;
    }

    public BigDecimal getKcal100g() {
        return kcal100g;
    }

    public BigDecimal getProtein100g() {
        return protein100g;
    }

    public BigDecimal getFat100g() {
        return fat100g;
    }

    public BigDecimal getCarbs100g() {
        return carbs100g;
    }

    public BigDecimal getServingG() {
        return servingG;
    }

    public void setServingG(BigDecimal servingG) {
        this.servingG = servingG;
    }

    public Source getSource() {
        return source;
    }

    public String getSourceRef() {
        return sourceRef;
    }

    public void setSourceRef(String sourceRef) {
        this.sourceRef = sourceRef;
    }

    public Verification getVerification() {
        return verification;
    }

    public void setVerification(Verification verification) {
        this.verification = verification;
    }

    public Instant getOffCheckedAt() {
        return offCheckedAt;
    }

    public void setOffCheckedAt(Instant offCheckedAt) {
        this.offCheckedAt = offCheckedAt;
    }

    public String[] getCountries() {
        return countries;
    }

    public void setCountries(String[] countries) {
        this.countries = countries;
    }

    public Long getOwnerUserId() {
        return ownerUserId;
    }

    public void setOwnerUserId(Long ownerUserId) {
        this.ownerUserId = ownerUserId;
    }

    public BigDecimal getCookedWeightG() {
        return cookedWeightG;
    }

    public Integer getPieces() {
        return pieces;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }

    public Instant getUpdatedAt() {
        return updatedAt;
    }
}
