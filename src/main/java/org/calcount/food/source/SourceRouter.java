package org.calcount.food.source;

import io.micrometer.core.instrument.MeterRegistry;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.function.Function;
import java.util.stream.Collectors;
import org.calcount.food.catalog.FoodCandidate;
import org.calcount.food.catalog.FoodCatalog;
import org.calcount.food.catalog.FoodData;
import org.calcount.food.catalog.FoodSearchService;
import org.calcount.food.domain.Language;
import org.calcount.food.web.NotFoundException;
import org.calcount.food.web.ServiceUnavailableException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

/**
 * Walks the source chain of the user's country until a source returns a result that passes the
 * nutrient checks, and caches what it found in {@code foods}. Outside calls happen outside any
 * database transaction.
 */
@Service
public class SourceRouter {

    private static final Logger log = LoggerFactory.getLogger(SourceRouter.class);
    private static final String LOCAL = "local";
    private static final int REFERENCE_LIMIT = 5;

    private final FoodSourcesProperties chains;
    private final Map<String, FoodSource> sources;
    private final FoodCatalog catalog;
    private final FoodSearchService search;
    private final MeterRegistry metrics;

    SourceRouter(FoodSourcesProperties chains, List<FoodSource> sources, FoodCatalog catalog,
            FoodSearchService search, MeterRegistry metrics) {
        this.chains = chains;
        this.sources = sources.stream().collect(Collectors.toMap(FoodSource::id, Function.identity()));
        this.catalog = catalog;
        this.search = search;
        this.metrics = metrics;
    }

    /**
     * @throws NotFoundException nothing found anywhere
     * @throws ServiceUnavailableException nothing found and at least one source could not answer
     */
    public FoodCandidate byBarcode(String barcode, long userId, UserLocale locale) {
        Language lang = language(locale);
        boolean degraded = false;
        for (String id : chains.chainFor(locale.country()).barcode()) {
            if (LOCAL.equals(id)) {
                Optional<FoodCandidate> own = catalog.byBarcode(barcode, userId, lang);
                record(LOCAL, own.isPresent() ? "hit" : "miss");
                if (own.isPresent()) {
                    return own.get();
                }
                continue;
            }
            FoodSource source = source(id);
            if (source == null) {
                continue;
            }
            try {
                Optional<FoodData> found = source.byBarcode(barcode, locale);
                record(id, found.isPresent() ? "hit" : "miss");
                if (found.isPresent()) {
                    return catalog.importFood(found.get(), lang, "barcode");
                }
            } catch (SourceUnavailableException e) {
                log.warn("{}", e.getMessage());
                record(id, "unavailable");
                degraded = true;
            }
        }
        throw degraded
                ? new ServiceUnavailableException("A food source is unavailable; retry later")
                : new NotFoundException("No product found for barcode " + barcode);
    }

    /** Generic foods by English name; a hit is saved under the user's own name for it as well. */
    public List<FoodCandidate> reference(String query, String localName, UserLocale locale) {
        Language lang = language(locale);
        boolean degraded = false;
        for (String id : chains.chainFor(locale.country()).reference()) {
            if (LOCAL.equals(id)) {
                List<FoodCandidate> own = search.searchShared(query, REFERENCE_LIMIT);
                record(LOCAL, own.isEmpty() ? "miss" : "hit");
                if (!own.isEmpty()) {
                    return own;
                }
                continue;
            }
            FoodSource source = source(id);
            if (source == null) {
                continue;
            }
            try {
                List<FoodData> found = source.search(query, locale);
                record(id, found.isEmpty() ? "miss" : "hit");
                if (!found.isEmpty()) {
                    List<FoodData> named = new ArrayList<>();
                    for (FoodData food : found) {
                        named.add(localName == null || localName.isBlank() ? food : food.withName(lang, localName.trim()));
                    }
                    return catalog.importAll(named, lang, "reference");
                }
            } catch (SourceUnavailableException e) {
                log.warn("{}", e.getMessage());
                record(id, "unavailable");
                degraded = true;
            }
        }
        if (degraded) {
            throw new ServiceUnavailableException("A food source is unavailable; retry later");
        }
        return List.of();
    }

    private FoodSource source(String id) {
        FoodSource source = sources.get(id);
        if (source == null) {
            log.warn("Source '{}' is in a food-sources chain but is not implemented: skipped", id);
        }
        return source;
    }

    private void record(String source, String outcome) {
        metrics.counter("food.source.lookups", "source", source, "outcome", outcome).increment();
    }

    private static Language language(UserLocale locale) {
        return Language.parse(locale.language()).orElse(Language.EN);
    }
}
