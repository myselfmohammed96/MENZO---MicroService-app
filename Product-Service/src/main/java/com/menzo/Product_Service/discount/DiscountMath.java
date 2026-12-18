package com.menzo.Product_Service.discount;

import com.example.productservice.commerce.pricing.PriceResolver;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDateTime;
import java.util.*;

/**
 * The whole pricing rule, in one pure class (no database, easy to test).
 *
 *  1. Collect the running discounts that match the item (global, its category, sub-category, colour, size, product or the item itself).
 *  2. Pick ONE. MOST_SPECIFIC: item > product > colour/size > sub-category > category > global; ties go to the bigger saving, then priority.
 *     BEST_FOR_BUYER: simply the biggest saving. Discounts never stack - stacking is what destroys margins.
 *  3. Take it off the list price, but never go below the floor:
 *        floor = max( item.minSellingPrice , MRP x (1 - maxPercentOfMrp/100) )
 *     If the floor is at or above the list price, no discount is given at all.
 */
public final class DiscountMath {

    public enum Strategy { MOST_SPECIFIC, BEST_FOR_BUYER }

    public record Rule(UUID id, String label, DiscountScope scope, DiscountType type, BigDecimal value, BigDecimal maxAmount, int priority,
                       LocalDateTime createdAt, Set<UUID> targets) {
    }

    public record Outcome(BigDecimal unitPrice, String label, UUID discountId, boolean clippedByFloor) {
    }

    private DiscountMath() {
    }

    public static boolean applies(Rule r, PriceResolver.Input in) {
        return switch (r.scope()) {
            case GLOBAL -> true;
            case CATEGORY -> r.targets().contains(in.categoryId());
            case SUB_CATEGORY -> r.targets().contains(in.subCategoryId());
            case COLOR -> r.targets().contains(in.colorOptionId());
            case SIZE -> r.targets().contains(in.sizeOptionId());
            case PRODUCT -> r.targets().contains(in.productId());
            case ITEM -> r.targets().contains(in.itemId());
        };
    }

    /** Money one rule would take off one unit (before the floor). */
    public static BigDecimal saving(Rule r, BigDecimal listPrice) {
        BigDecimal off = r.type() == DiscountType.PERCENT
                ? listPrice.multiply(r.value()).divide(BigDecimal.valueOf(100), 2, RoundingMode.HALF_UP)
                : r.value();
        if (r.maxAmount() != null && off.compareTo(r.maxAmount()) > 0) {
            off = r.maxAmount();
        }
        return off.max(BigDecimal.ZERO).setScale(2, RoundingMode.HALF_UP);
    }

    public static BigDecimal floor(PriceResolver.Input in, BigDecimal maxPercentOfMrp) {
        BigDecimal keep = BigDecimal.valueOf(100).subtract(maxPercentOfMrp).divide(BigDecimal.valueOf(100), 6, RoundingMode.HALF_UP);
        BigDecimal byMrp = in.mrp().multiply(keep).setScale(2, RoundingMode.UP);                 // round in the seller's favour
        return in.minSellingPrice() == null ? byMrp : in.minSellingPrice().max(byMrp);
    }

    public static Outcome resolve(PriceResolver.Input in, Collection<Rule> rules, BigDecimal maxPercentOfMrp, Strategy strategy) {
        BigDecimal list = in.listPrice().setScale(2, RoundingMode.HALF_UP);
        Rule best = null;
        BigDecimal bestSaving = BigDecimal.ZERO;
        for (Rule r : rules) {
            if (!applies(r, in)) {
                continue;
            }
            BigDecimal s = saving(r, list);
            if (s.signum() <= 0) {
                continue;
            }
            if (best == null || better(r, s, best, bestSaving, strategy)) {
                best = r;
                bestSaving = s;
            }
        }
        if (best == null) {
            return new Outcome(list, null, null, false);
        }
        BigDecimal floor = floor(in, maxPercentOfMrp);
        if (floor.compareTo(list) >= 0) {
            return new Outcome(list, null, null, true);                                        // nothing to give without losing money
        }
        BigDecimal wanted = list.subtract(bestSaving);
        boolean clipped = wanted.compareTo(floor) < 0;
        BigDecimal unit = clipped ? floor : wanted;
        if (unit.compareTo(list) >= 0) {
            return new Outcome(list, null, null, clipped);
        }
        return new Outcome(unit.setScale(2, RoundingMode.HALF_UP), best.label(), best.id(), clipped);
    }

    public static int percentOffMrp(BigDecimal mrp, BigDecimal unit) {
        if (mrp == null || mrp.signum() <= 0 || unit == null) {
            return 0;
        }
        return Math.max(0, mrp.subtract(unit).multiply(BigDecimal.valueOf(100)).divide(mrp, 0, RoundingMode.FLOOR).intValue());
    }

    private static boolean better(Rule a, BigDecimal aSaving, Rule b, BigDecimal bSaving, Strategy strategy) {
        Comparator<Rule> bySpecificity = Comparator.comparingInt(r -> r.scope().specificity());
        int bySaving = aSaving.compareTo(bSaving);
        if (strategy == Strategy.BEST_FOR_BUYER) {
            if (bySaving != 0) {
                return bySaving > 0;
            }
            int sp = bySpecificity.compare(a, b);
            if (sp != 0) {
                return sp > 0;
            }
        } else {
            int sp = bySpecificity.compare(a, b);
            if (sp != 0) {
                return sp > 0;
            }
            if (bySaving != 0) {
                return bySaving > 0;
            }
        }
        if (a.priority() != b.priority()) {
            return a.priority() > b.priority();
        }
        return a.createdAt() != null && b.createdAt() != null && a.createdAt().isAfter(b.createdAt());
    }
}
