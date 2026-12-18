package com.menzo.Product_Service.product.service;

import com.example.productservice.catalog.common.Text;
import com.menzo.Product_Service.product.entity.variation.Variation;
import com.menzo.Product_Service.product.entity.variation.VariationOption;
import com.menzo.Product_Service.repository.product.VariationOptionRepository;
import com.menzo.Product_Service.repository.product.VariationRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.stereotype.Component;
import org.springframework.transaction.support.TransactionTemplate;

import java.util.List;

/**
 * Creates the two built-in variations (COLOR, SIZE) with a starter set of options - only when the variation itself is missing, so
 * options an admin later deleted are never brought back. Safe to run on every start (and on several instances: a lost race just logs).
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class CatalogSeeder implements ApplicationRunner {

    private record Opt(String name, String code, String hex) {
    }

    private static final List<Opt> COLORS = List.of(
            new Opt("Black", "BK", "#000000"), new Opt("White", "WH", "#FFFFFF"), new Opt("Navy Blue", "NV", "#1F2A44"),
            new Opt("Blue", "BL", "#1E5AA8"), new Opt("Sky Blue", "SB", "#87CEEB"), new Opt("Red", "RD", "#C62828"),
            new Opt("Maroon", "MR", "#800000"), new Opt("Green", "GR", "#2E7D32"), new Opt("Olive", "OL", "#6B7A2A"),
            new Opt("Grey", "GY", "#808080"), new Opt("Charcoal", "CH", "#36454F"), new Opt("Beige", "BG", "#D9C7A3"),
            new Opt("Brown", "BR", "#6D4C41"), new Opt("Yellow", "YL", "#F2C200"), new Opt("Mustard", "MS", "#C99700"),
            new Opt("Pink", "PK", "#E75480"), new Opt("Purple", "PR", "#6A1B9A"), new Opt("Orange", "OR", "#EF6C00"));

    private static final List<Opt> SIZES = List.of(
            new Opt("XS", "XS", null), new Opt("S", "S", null), new Opt("M", "M", null), new Opt("L", "L", null),
            new Opt("XL", "XL", null), new Opt("XXL", "XXL", null), new Opt("3XL", "3XL", null));

    private final VariationRepository variations;
    private final VariationOptionRepository options;
    private final TransactionTemplate tx;

    @Override
    public void run(ApplicationArguments args) {
        try {
            tx.executeWithoutResult(s -> seed(Variation.COLOR, "Color", COLORS));
            tx.executeWithoutResult(s -> seed(Variation.SIZE, "Size", SIZES));
        } catch (RuntimeException e) {
            log.warn("Catalog seed skipped (another instance probably seeded at the same time): {}", e.getMessage());
        }
    }

    private void seed(String systemKey, String name, List<Opt> opts) {
        if (variations.findBySystemKey(systemKey).isPresent()) {
            return;
        }
        Variation v = new Variation();
        v.setVariationName(name);
        v.setNameKey(Text.key(name));
        v.setSystemKey(systemKey);
        v.setActive(true);
        variations.saveAndFlush(v);
        int order = 0;
        for (Opt o : opts) {
            VariationOption vo = new VariationOption();
            vo.setVariation(v);
            vo.setOptionValue(o.name());
            vo.setValueKey(Text.key(o.name()));
            vo.setCode(o.code());
            vo.setHexCode(o.hex());
            vo.setSortOrder(order++);
            vo.setActive(true);
            options.save(vo);
        }
        log.info("Seeded system variation {} with {} options", systemKey, opts.size());
    }
}
