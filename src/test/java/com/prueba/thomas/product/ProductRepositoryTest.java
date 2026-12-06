package com.prueba.thomas.product;

import static com.prueba.thomas.product.ProductSpecifications.hasId;
import static com.prueba.thomas.product.ProductSpecifications.isActive;
import static com.prueba.thomas.product.ProductSpecifications.nameContains;
import static org.assertj.core.api.Assertions.assertThat;

import java.math.BigDecimal;
import java.util.List;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;

@DataJpaTest
class ProductRepositoryTest {

    @Autowired
    private ProductRepository repository;

    @Test
    void readsASeededProductWithAllColumns() {
        Product product = repository.findById(1).orElseThrow();

        assertThat(product.getName()).isEqualTo("Camiseta básica");
        assertThat(product.getDescription()).isEqualTo("Camiseta 100% algodón, cuello redondo, talla M.");
        assertThat(product.getPrice()).isEqualByComparingTo("49900.00");
        assertThat(product.getStock()).isEqualTo(40);
        assertThat(product.getImageUrl()).isEqualTo("https://cdn.ejemplo.com/products/camiseta-basica.jpg");
        assertThat(product.isActive()).isTrue();
        assertThat(repository.findById(11).orElseThrow().isActive()).isFalse();
    }

    @Test
    void savesANewProductActiveByDefault() {
        Product product = new Product();
        product.setName("Sombrero de paja");
        product.setPrice(new BigDecimal("45000.50"));
        product.setStock(7);

        Product saved = repository.saveAndFlush(product);

        assertThat(saved.getIdProduct()).isGreaterThan(12);
        Product found = repository.findById(saved.getIdProduct()).orElseThrow();
        assertThat(found.isActive()).isTrue();
        assertThat(found.getPrice()).isEqualByComparingTo("45000.50");
    }

    @Test
    void nameContainsIsPartialAndCaseInsensitive() {
        assertThat(names(nameContains("CAMIS"))).containsExactly("Camiseta básica");
        assertThat(names(nameContains("BÁSICA"))).containsExactly("Camiseta básica");
        assertThat(names(nameContains("  lino "))).containsExactly("Bermuda de lino");
        assertThat(names(nameContains("de"))).contains("Zapatillas deportivas", "Bermuda de lino", "Correa de cuero");
    }

    @Test
    void nameContainsTreatsWildcardsAsLiteralText() {
        assertThat(repository.findAll(nameContains("%"))).isEmpty();
        assertThat(repository.findAll(nameContains("_"))).isEmpty();
        assertThat(names(nameContains("(pack x3)"))).containsExactly("Medias deportivas (pack x3)");
    }

    @Test
    void hasIdIsExact() {
        assertThat(names(hasId(3))).containsExactly("Chaqueta impermeable");
        assertThat(repository.findAll(hasId(999))).isEmpty();
    }

    @Test
    void criteriaAreCombinedWithAnd() {
        assertThat(names(Specification.allOf(hasId(2), nameContains("jean")))).containsExactly("Jean clásico");
        assertThat(repository.findAll(Specification.allOf(hasId(1), nameContains("jean")))).isEmpty();
    }

    @Test
    void isActiveFiltersByState() {
        assertThat(repository.findAll(isActive(true))).hasSize(10)
                .extracting(Product::getIdProduct).doesNotContain(11, 12);
        assertThat(names(isActive(false))).containsExactlyInAnyOrder("Bufanda de lana", "Gafas de sol clásicas");
        assertThat(repository.findAll(Specification.allOf(nameContains("gafas"), isActive(true)))).isEmpty();
    }

    @Test
    void criteriaWithoutValueDoNotRestrict() {
        Specification<Product> noCriteria = Specification.allOf(hasId(null), nameContains(null), nameContains("  "),
                isActive(null));

        assertThat(repository.findAll(noCriteria)).hasSize(12);
    }

    @Test
    void searchSupportsPaginationAndSorting() {
        Page<Product> page = repository.findAll(isActive(true), PageRequest.of(0, 3, Sort.by("name")));

        assertThat(page.getTotalElements()).isEqualTo(10);
        assertThat(page.getTotalPages()).isEqualTo(4);
        assertThat(page.getContent()).extracting(Product::getName)
                .containsExactly("Bermuda de lino", "Buzo con capucha", "Camiseta básica");
    }

    @Test
    void findAllByIdProductInLoadsTheRequestedProducts() {
        List<Product> products = repository.findAllByIdProductIn(List.of(1, 3, 999));

        assertThat(products).extracting(Product::getIdProduct).containsExactlyInAnyOrder(1, 3);
    }

    private List<String> names(Specification<Product> specification) {
        return repository.findAll(specification).stream().map(Product::getName).toList();
    }
}
