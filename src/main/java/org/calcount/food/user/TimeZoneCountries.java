package org.calcount.food.user;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.Map;
import java.util.Optional;
import org.springframework.core.io.ClassPathResource;
import org.springframework.stereotype.Component;

/**
 * Default country of a user, derived from the IANA time zone (never from Telegram's language_code:
 * "es" is Spain, Mexico, Argentina and more). Uses zone.tab, which maps every zone to exactly one
 * country; zone1970.tab merges zones of different countries (Europe/Copenhagen into Europe/Berlin),
 * so it cannot answer for those.
 */
@Component
public class TimeZoneCountries {

    private final Map<String, String> countryByZone = new HashMap<>();

    /**
     * Loads {@code zone.tab} from the classpath once.
     *
     * @throws UncheckedIOException if the file cannot be read
     */
    public TimeZoneCountries() {
        try (var reader = new BufferedReader(new InputStreamReader(
                new ClassPathResource("zone.tab").getInputStream(), StandardCharsets.UTF_8))) {
            String line;
            while ((line = reader.readLine()) != null) {
                if (line.isBlank() || line.startsWith("#")) {
                    continue;
                }
                String[] columns = line.split("\t");
                if (columns.length >= 3) {
                    countryByZone.put(columns[2], columns[0]);
                }
            }
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    /** ISO 3166-1 alpha-2 code of the zone's country, empty for an unknown or country-less zone (e.g. UTC). */
    public Optional<String> countryOf(String zoneId) {
        return Optional.ofNullable(countryByZone.get(zoneId));
    }
}
