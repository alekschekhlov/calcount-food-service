package org.calcount.food.domain;

import jakarta.persistence.Embeddable;
import jakarta.persistence.EmbeddedId;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;

/**
 * One localized name of a food. The generated tsv column is never mapped: the database fills it
 * and only native search queries read it.
 */
@Entity
@Table(name = "food_names")
public class FoodName {

    @Embeddable
    public record Id(Long foodId, Language lang, String name) {}

    @EmbeddedId
    private Id id;

    protected FoodName() {}

    public FoodName(Long foodId, Language lang, String name) {
        this.id = new Id(foodId, lang, name);
    }

    public Id getId() {
        return id;
    }
}
