package org.calcount.food.catalog;

import java.math.BigDecimal;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import org.calcount.food.domain.Food;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

/**
 * Plain CRUD comes from JpaRepository; the PostgreSQL-specific search (full-text, trigram, aliases)
 * is native SQL returning interface projections.
 */
interface FoodRepository extends JpaRepository<Food, Long> {

    /** Display name: the user's language, else English, else the canonical name. */
    String NAME = """
            COALESCE((SELECT n.name FROM food_names n WHERE n.food_id = f.id AND n.lang = :lang
                      ORDER BY n.name LIMIT 1),
                     (SELECT n.name FROM food_names n WHERE n.food_id = f.id AND n.lang = 'en'
                      ORDER BY n.name LIMIT 1),
                     f.canonical_name)""";

    String COLUMNS = "f.id AS \"id\", " + NAME + " AS \"name\", f.brand AS \"brand\", "
            + "f.kcal_100g AS \"kcal\", f.protein_100g AS \"protein\", f.fat_100g AS \"fat\", "
            + "f.carbs_100g AS \"carbs\", f.serving_g AS \"servingG\", f.kind AS \"kind\", f.pieces AS \"pieces\", "
            + "f.verification AS \"verification\", f.source AS \"source\"";

    /** Shared foods and the user's own; a personal copy of a barcode hides the shared record. */
    String VISIBLE = """
            (f.owner_user_id = :userId OR f.owner_user_id IS NULL)
            AND NOT (f.owner_user_id IS NULL AND f.barcode IS NOT NULL
                     AND EXISTS (SELECT 1 FROM foods p WHERE p.owner_user_id = :userId AND p.barcode = f.barcode))""";

    @Query(nativeQuery = true, value = "SELECT text FROM (SELECT norm_name(:text) AS text) t")
    String normalize(@Param("text") String text);

    /** Step 1: the user's own alias before a shared one. */
    @Query(nativeQuery = true, value = "SELECT " + COLUMNS + ", 'alias' AS \"matchType\", "
            + "CAST(1.0 AS double precision) AS \"score\" "
            + "FROM food_aliases a JOIN foods f ON f.id = a.food_id "
            + "WHERE a.alias = norm_name(:q) AND (a.owner_user_id = :userId OR a.owner_user_id IS NULL) "
            + "AND " + VISIBLE + " ORDER BY a.owner_user_id NULLS LAST LIMIT 1")
    List<FoodCandidateView> findByAlias(@Param("q") String q, @Param("userId") long userId,
            @Param("lang") String lang);

    /** Step 2: full text over the names of one language, boosted for products sold in the country. */
    @Query(nativeQuery = true, value = "SELECT " + COLUMNS + ", 'fts' AS \"matchType\", "
            + "CAST(max(ts_rank(fn.tsv, tsq.query) "
            + "* CASE WHEN CAST(:country AS text) = ANY (f.countries) THEN 1.5 ELSE 1 END) AS double precision) "
            + "AS \"score\" "
            + "FROM food_names fn JOIN foods f ON f.id = fn.food_id "
            + "CROSS JOIN plainto_tsquery(CAST(:config AS regconfig), norm_name(:q)) AS tsq(query) "
            + "WHERE fn.lang = :searchLang AND fn.tsv @@ tsq.query AND " + VISIBLE
            + " GROUP BY f.id ORDER BY \"score\" DESC LIMIT :limit")
    List<FoodCandidateView> fullText(@Param("q") String q, @Param("userId") long userId,
            @Param("lang") String lang, @Param("searchLang") String searchLang, @Param("config") String config,
            @Param("country") String country, @Param("limit") int limit);

    /** Step 3: trigrams catch typos ("bonana"); pg_trgm's default similarity threshold is 0.3. */
    @Query(nativeQuery = true, value = "SELECT " + COLUMNS + ", 'trigram' AS \"matchType\", "
            + "CAST(max(similarity(norm_name(fn.name), norm_name(:q))) AS double precision) AS \"score\" "
            + "FROM food_names fn JOIN foods f ON f.id = fn.food_id "
            + "WHERE fn.lang IN (:lang, 'en') AND norm_name(fn.name) % norm_name(:q) AND " + VISIBLE
            + " GROUP BY f.id ORDER BY \"score\" DESC LIMIT :limit")
    List<FoodCandidateView> trigram(@Param("q") String q, @Param("userId") long userId,
            @Param("lang") String lang, @Param("limit") int limit);

    @Query(nativeQuery = true, value = "SELECT " + COLUMNS + ", 'recent' AS \"matchType\", "
            + "CAST(NULL AS double precision) AS \"score\" "
            + "FROM foods f JOIN (SELECT food_id, max(id) AS last_id FROM meal_entries "
            + "WHERE user_id = :userId AND deleted_at IS NULL AND food_id IS NOT NULL "
            + "GROUP BY food_id ORDER BY last_id DESC LIMIT :limit) r ON r.food_id = f.id "
            + "ORDER BY r.last_id DESC")
    List<FoodCandidateView> recent(@Param("userId") long userId, @Param("lang") String lang,
            @Param("limit") int limit);

    /** Upsert: a repeat of the same alias only counts a hit; the stored food is kept. */
    @Query(nativeQuery = true, value = "INSERT INTO food_aliases AS a (alias, food_id, owner_user_id) "
            + "VALUES (norm_name(:alias), :foodId, CAST(:owner AS bigint)) "
            + "ON CONFLICT ON CONSTRAINT food_aliases_uq "
            + "DO UPDATE SET hits = a.hits + 1, last_used_at = now() "
            + "RETURNING a.alias AS \"alias\", a.food_id AS \"foodId\", a.hits AS \"hits\"")
    AliasView upsertAlias(@Param("alias") String alias, @Param("foodId") long foodId,
            @Param("owner") Long ownerUserId);

    /** The user's personal copy of a barcode first, else the shared record. */
    @Query(nativeQuery = true, value = "SELECT " + COLUMNS + ", 'barcode' AS \"matchType\", "
            + "CAST(NULL AS double precision) AS \"score\" FROM foods f "
            + "WHERE f.barcode = :barcode AND " + VISIBLE + " ORDER BY f.owner_user_id NULLS LAST LIMIT 1")
    List<FoodCandidateView> findByBarcode(@Param("barcode") String barcode, @Param("userId") long userId,
            @Param("lang") String lang);

    /** The given foods in the given order; order is a Postgres array literal such as {3,1,2}. */
    @Query(nativeQuery = true, value = "SELECT " + COLUMNS + ", CAST(:matchType AS text) AS \"matchType\", "
            + "CAST(NULL AS double precision) AS \"score\" FROM foods f WHERE f.id IN (:ids) "
            + "ORDER BY array_position(CAST(:order AS bigint[]), f.id)")
    List<FoodCandidateView> findByIds(@Param("ids") Collection<Long> ids, @Param("order") String order,
            @Param("lang") String lang, @Param("matchType") String matchType);

    /** Caches an outside food. A unique-index conflict (a concurrent import) is a no-op. */
    @Query(nativeQuery = true, value = "INSERT INTO foods (kind, canonical_name, brand, barcode, kcal_100g, "
            + "protein_100g, fat_100g, carbs_100g, serving_g, source, source_ref, countries) "
            + "VALUES ('product', :name, CAST(:brand AS text), CAST(:barcode AS text), :kcal, :protein, :fat, "
            + ":carbs, CAST(:serving AS numeric), :source, CAST(:sourceRef AS text), CAST(:countries AS text[])) "
            + "ON CONFLICT DO NOTHING RETURNING id")
    Optional<Long> insertShared(@Param("name") String name, @Param("brand") String brand,
            @Param("barcode") String barcode, @Param("kcal") BigDecimal kcal, @Param("protein") BigDecimal protein,
            @Param("fat") BigDecimal fat, @Param("carbs") BigDecimal carbs, @Param("serving") BigDecimal serving,
            @Param("source") String source, @Param("sourceRef") String sourceRef,
            @Param("countries") String countries);

    @Query(nativeQuery = true, value = "SELECT id FROM foods WHERE barcode = :barcode AND owner_user_id IS NULL")
    Optional<Long> sharedIdByBarcode(@Param("barcode") String barcode);

    @Query(nativeQuery = true, value = "SELECT id FROM foods WHERE source = :source AND source_ref = :ref "
            + "AND owner_user_id IS NULL")
    Optional<Long> sharedIdByRef(@Param("source") String source, @Param("ref") String ref);

    @Query(nativeQuery = true, value = "SELECT id FROM foods WHERE kind = 'product' AND barcode IS NULL "
            + "AND owner_user_id IS NULL AND norm_name(canonical_name) = norm_name(:name) "
            + "AND norm_name(coalesce(brand, '')) = norm_name(coalesce(CAST(:brand AS text), ''))")
    Optional<Long> sharedIdByName(@Param("name") String name, @Param("brand") String brand);

    @Modifying
    @Query(nativeQuery = true, value = "INSERT INTO food_names (food_id, lang, name) VALUES (:foodId, :lang, :name) "
            + "ON CONFLICT DO NOTHING")
    void addName(@Param("foodId") long foodId, @Param("lang") String lang, @Param("name") String name);
}
