package org.calcount.food.user;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

class TimeZoneCountriesTest {

    private final TimeZoneCountries countries = new TimeZoneCountries();

    @Test
    void mapsZonesToTheirCountry() {
        assertThat(countries.countryOf("Europe/Madrid")).contains("ES");
        assertThat(countries.countryOf("Atlantic/Canary")).contains("ES");
        assertThat(countries.countryOf("Europe/Moscow")).contains("RU");
        assertThat(countries.countryOf("America/New_York")).contains("US");
    }

    @Test
    void zonesSharedBetweenCountriesStillHaveOneAnswer() {
        assertThat(countries.countryOf("Europe/Copenhagen")).contains("DK");
        assertThat(countries.countryOf("Europe/Berlin")).contains("DE");
    }

    @Test
    void unknownZonesHaveNoCountry() {
        assertThat(countries.countryOf("Etc/UTC")).isEmpty();
        assertThat(countries.countryOf("Mars/Base")).isEmpty();
    }
}
