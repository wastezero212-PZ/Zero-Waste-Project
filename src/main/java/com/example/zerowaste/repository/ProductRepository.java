package com.example.zerowaste.repository;

import com.example.zerowaste.model.Product;
import java.util.List;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

@Repository
public interface ProductRepository extends JpaRepository<Product, Long> {

    Page<Product> findByCategories_Id(Long categoryId, Pageable pageable);

    Page<Product> findBySeller_Id(Long sellerId, Pageable pageable);

    interface NearbyProductProjection {
        Long getId();

        String getTitle();

        java.math.BigDecimal getPrice();

        int getQuantity();

        Double getLatitude();

        Double getLongitude();

        Double getDistanceMeters();
    }

    @Query(value = """
            SELECT * FROM products p
            WHERE p.is_deleted = false
              AND p.quantity > 0
              AND p.latitude BETWEEN :minLat AND :maxLat
              AND p.longtitude BETWEEN :minLon AND :maxLon
            """, nativeQuery = true)
    List<Product> findInBoundingBox(
            @Param("minLat") Double minLat,
            @Param("maxLat") Double maxLat,
            @Param("minLon") Double minLon,
            @Param("maxLon") Double maxLon);

    @Query(value = """
            SELECT
                p.id AS id,
                p.title AS title,
                p.price AS price,
                p.quantity AS quantity,
                p.latitude AS latitude,
                p.longtitude AS longitude,
                ST_Distance_Sphere(POINT(:lon, :lat), POINT(p.longtitude, p.latitude)) AS distanceMeters
            FROM products p
            WHERE p.is_deleted = false
              AND p.quantity > 0
              AND ST_Distance_Sphere(POINT(:lon, :lat), POINT(p.longtitude, p.latitude)) <= :radiusMeters
            ORDER BY distanceMeters ASC
            """, nativeQuery = true)
    List<NearbyProductProjection> findNearby(
            @Param("lat") Double lat,
            @Param("lon") Double lon,
            @Param("radiusMeters") Double radiusMeters);
}
