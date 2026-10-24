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

/** A product or a personal recipe; nutrients per 100 g. owner_user_id null means shared. */
@Entity
@Table(name = "foods")
public class Food {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false)
    private FoodKind kind;

    @Column(nullable = false)
    private String canonicalName;

    private String brand;

    private String barcode;

    @Column(name = "kcal_100g", nullable = false, precision = 5, scale = 1)
    private BigDecimal kcal100g;

    @Column(name = "protein_100g", nullable = false, precision = 4, scale = 1)
    private BigDecimal protein100g;

    @Column(name = "fat_100g", nullable = false, precision = 4, scale = 1)
    private BigDecimal fat100g;

    @Column(name = "carbs_100g", nullable = false, precision = 4, scale = 1)
    private BigDecimal carbs100g;

    @Column(name = "serving_g", precision = 6, scale = 1)
    private BigDecimal servingG;

    @Column(nullable = false)
    private Source source;

    private String sourceRef;

    @Column(nullable = false)
    private Verification verification = Verification.VERIFIED;

    private Instant offCheckedAt;

    @JdbcTypeCode(SqlTypes.ARRAY)
    @Column(nullable = false, columnDefinition = "text[]")
    private String[] countries = new String[0];

    private Long ownerUserId;

    @Column(name = "cooked_weight_g", precision = 7, scale = 1)
    private BigDecimal cookedWeightG;

    private Integer pieces;

    @CreationTimestamp
    @Column(nullable = false, updatable = false)
    private Instant createdAt;

    @UpdateTimestamp
    @Column(nullable = false)
    private Instant updatedAt;

    protected Food() {}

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
