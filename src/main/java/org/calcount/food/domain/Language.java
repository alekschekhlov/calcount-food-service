package org.calcount.food.domain;

import jakarta.persistence.Converter;

/** Languages of users and food names, each with its PostgreSQL text-search configuration. */
public enum Language {
    RU("russian"), ES("spanish"), EN("english");

    private final String textSearchConfig;

    Language(String textSearchConfig) {
        this.textSearchConfig = textSearchConfig;
    }

    public String textSearchConfig() {
        return textSearchConfig;
    }
}

@Converter(autoApply = true)
class LanguageConverter extends LowerCaseEnumConverter<Language> {
    LanguageConverter() {
        super(Language.class);
    }
}
