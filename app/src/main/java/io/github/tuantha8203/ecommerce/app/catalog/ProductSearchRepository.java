package io.github.tuantha8203.ecommerce.app.catalog;

import jakarta.persistence.EntityManager;
import jakarta.persistence.TypedQuery;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import org.springframework.stereotype.Repository;

/**
 * Câu JPQL được ghép từ các điều kiện có mặt. Giá trị luôn đi qua tham số (:name),
 * không bao giờ nối thẳng vào chuỗi → không có SQL injection.
 */
@Repository
class ProductSearchRepository {

    private final EntityManager entityManager;

    ProductSearchRepository(EntityManager entityManager) {
        this.entityManager = entityManager;
    }

    /**
     * OFFSET: database đọc (page * size) dòng đầu rồi bỏ đi, sau đó mới lấy size dòng.
     */
    List<Product> findPage(ProductFilter filter, int page, int size) {
        Map<String, Object> params = new HashMap<>();
        String jpql = "select p from Product p" + where(filter, null, params) + " order by p.id";
        TypedQuery<Product> query = entityManager.createQuery(jpql, Product.class);
        params.forEach(query::setParameter);
        return query.setFirstResult(page * size).setMaxResults(size).getResultList();
    }

    long count(ProductFilter filter) {
        Map<String, Object> params = new HashMap<>();
        String jpql = "select count(p) from Product p" + where(filter, null, params);
        TypedQuery<Long> query = entityManager.createQuery(jpql, Long.class);
        params.forEach(query::setParameter);
        return query.getSingleResult();
    }

    /**
     * KEYSET: WHERE id > :afterId ORDER BY id LIMIT n → index nhảy thẳng tới vị trí, không đọc thừa.
     */
    List<Product> findAfter(ProductFilter filter, Long afterId, int limit) {
        Map<String, Object> params = new HashMap<>();
        String jpql = "select p from Product p" + where(filter, afterId, params) + " order by p.id";
        TypedQuery<Product> query = entityManager.createQuery(jpql, Product.class);
        params.forEach(query::setParameter);
        return query.setMaxResults(limit).getResultList();
    }

    private static String where(ProductFilter filter, Long afterId, Map<String, Object> params) {
        List<String> conditions = new ArrayList<>();
        if (filter.categoryId() != null) {
            conditions.add("p.category.id = :categoryId"); // dùng thẳng cột category_id, không JOIN
            params.put("categoryId", filter.categoryId());
        }
        if (filter.minPrice() != null) {
            conditions.add("p.price >= :minPrice");
            params.put("minPrice", filter.minPrice());
        }
        if (filter.maxPrice() != null) {
            conditions.add("p.price <= :maxPrice");
            params.put("maxPrice", filter.maxPrice());
        }
        if (afterId != null) {
            conditions.add("p.id > :afterId");
            params.put("afterId", afterId);
        }
        return conditions.isEmpty() ? "" : " where " + String.join(" and ", conditions);
    }
}