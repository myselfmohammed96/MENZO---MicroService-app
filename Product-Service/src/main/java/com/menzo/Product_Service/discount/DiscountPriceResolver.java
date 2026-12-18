package com.menzo.Product_Service.discount;

import com.example.productservice.commerce.config.CommerceProperties;
import com.example.productservice.commerce.pricing.PriceResolver;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

@Component
@RequiredArgsConstructor
public class DiscountPriceResolver implements PriceResolver {

    private final DiscountCache cache;
    private final CommerceProperties props;

    @Override
    public Map<UUID, Resolved> resolve(Collection<Input> inputs) {
        List<DiscountMath.Rule> rules = cache.rules();
        Map<UUID, Resolved> out = new HashMap<>();
        for (Input in : inputs) {
            DiscountMath.Outcome o = DiscountMath.resolve(in, rules, props.discount().maxPercentOfMrp(), props.discount().strategy());
            out.put(in.itemId(), new Resolved(o.unitPrice(), DiscountMath.percentOffMrp(in.mrp(), o.unitPrice()), o.label(), o.discountId()));
        }
        return out;
    }
}
