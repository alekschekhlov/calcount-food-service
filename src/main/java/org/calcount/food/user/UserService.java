package org.calcount.food.user;

import java.time.ZoneId;
import java.util.Set;
import org.calcount.food.domain.AppUser;
import org.calcount.food.domain.Language;
import org.calcount.food.domain.UserIdentity;
import org.calcount.food.web.InvalidRequestException;
import org.calcount.food.web.NotFoundException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class UserService {

    static final String DEFAULT_TIMEZONE = "Europe/Moscow";
    static final Language DEFAULT_LANGUAGE = Language.RU;

    private static final Set<String> PROVIDERS = Set.of("telegram");
    private static final int MAX_EXTERNAL_ID = 128;
    private static final Set<String> ZONES = ZoneId.getAvailableZoneIds();

    private final UserRepository users;
    private final UserIdentityRepository identities;
    private final TimeZoneCountries countries;

    UserService(UserRepository users, UserIdentityRepository identities, TimeZoneCountries countries) {
        this.users = users;
        this.identities = identities;
        this.countries = countries;
    }

    /**
     * Get or create the user behind a client account. The defaults only apply on creation; after
     * that the stored values win (changed by /lang, /tz, /country).
     */
    @Transactional
    public UserResponse resolveIdentity(String provider, String externalId, IdentityRequest defaults) {
        if (!PROVIDERS.contains(provider)) {
            throw new InvalidRequestException("Unknown identity provider '" + provider + "'");
        }
        if (externalId.isBlank() || externalId.length() > MAX_EXTERNAL_ID) {
            throw new InvalidRequestException("The external id must be 1 to " + MAX_EXTERNAL_ID + " characters");
        }
        identities.lock(provider + ":" + externalId);
        var known = identities.findById(new UserIdentity.Id(provider, externalId));
        if (known.isPresent()) {
            known.get().touch();
            return UserResponse.of(users.findById(known.get().getUserId()).orElseThrow());
        }
        String timezone = defaults == null || defaults.timezone() == null
                ? DEFAULT_TIMEZONE : checkedZone(defaults.timezone());
        Language language = defaults == null || defaults.language() == null
                ? DEFAULT_LANGUAGE : checkedLanguage(defaults.language());
        AppUser user = users.save(new AppUser(timezone, language, countries.countryOf(timezone).orElse(null)));
        identities.save(new UserIdentity(provider, externalId, user.getId()));
        return UserResponse.of(user);
    }

    @Transactional
    public UserResponse update(long id, UserUpdateRequest request) {
        AppUser user = users.findById(id).orElseThrow(() -> new NotFoundException("User " + id + " not found"));
        String timezone = checkedZone(request.timezone());
        user.setTimezone(timezone);
        user.setLanguage(checkedLanguage(request.language()));
        user.setCountry(request.country() != null ? request.country() : countries.countryOf(timezone).orElse(null));
        user.setDailyGoalKcal(request.dailyGoalKcal());
        user.setShareOff(request.shareOff());
        return UserResponse.of(user);
    }

    public UserResponse get(long id) {
        return UserResponse.of(users.findById(id).orElseThrow(() -> new NotFoundException("User " + id + " not found")));
    }

    public Language languageOf(long id) {
        return users.findById(id).orElseThrow(() -> new NotFoundException("User " + id + " not found")).getLanguage();
    }

    public boolean exists(long id) {
        return users.existsById(id);
    }

    private static String checkedZone(String zone) {
        if (!ZONES.contains(zone)) {
            throw new InvalidRequestException("Unknown time zone '" + zone + "'");
        }
        return zone;
    }

    private static Language checkedLanguage(String code) {
        return Language.parse(code)
                .orElseThrow(() -> new InvalidRequestException("Language must be ru, es or en, not '" + code + "'"));
    }
}
