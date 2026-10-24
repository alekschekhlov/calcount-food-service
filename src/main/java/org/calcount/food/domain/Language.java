package org.calcount.food.domain;

import jakarta.persistence.Converter;

/** Languages of users and food names, each with its PostgreSQL text-search configuration. */
public enum Language {
    RU("russian"), ES("spanish"), EN("english");

    private final String textSearchConfig;

    Language(String textSearchConfig) {
        this.textSearchConfig = textSearchConfig;
    }

    /** Lowercase code as used in JSON and in the database: ru, es, en. */
    public String code() {
        return name().toLowerCase(java.util.Locale.ROOT);
    }

    /** Parses ru, es or en (case-insensitive); anything else is empty. */
    public static java.util.Optional<Language> parse(String code) {
        if (code == null) {
            return java.util.Optional.empty();
        }
        for (Language language : values()) {
            if (language.code().equalsIgnoreCase(code)) {
                return java.util.Optional.of(language);
            }
        }
        return java.util.Optional.empty();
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
