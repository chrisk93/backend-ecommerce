package com.prueba.thomas.product;

import java.util.Locale;

import org.springframework.data.jpa.domain.Specification;

/**
 * Criterios de búsqueda de productos. Un criterio sin valor no restringe la consulta,
 * así se pueden combinar con {@link Specification#allOf} solo los que vengan informados.
 */
public final class ProductSpecifications {

    private static final char ESCAPE = '\\';

    private ProductSpecifications() {
    }

    public static Specification<Product> hasId(Integer id) {
        if (id == null) {
            return Specification.unrestricted();
        }
        return (root, query, cb) -> cb.equal(root.get("idProduct"), id);
    }

    public static Specification<Product> nameContains(String name) {
        if (name == null || name.isBlank()) {
            return Specification.unrestricted();
        }
        String pattern = "%" + escapeLike(name.trim().toLowerCase(Locale.ROOT)) + "%";
        return (root, query, cb) -> cb.like(cb.lower(root.get("name")), pattern, ESCAPE);
    }

    public static Specification<Product> isActive(Boolean active) {
        if (active == null) {
            return Specification.unrestricted();
        }
        return (root, query, cb) -> cb.equal(root.get("active"), active);
    }

    private static String escapeLike(String value) {
        return value.replace("\\", "\\\\").replace("%", "\\%").replace("_", "\\_");
    }
}
