package com.menzo.Product_Service.discount;

/** Where a discount applies. Order = specificity: a more specific discount beats a broader one (see DiscountMath). */
public enum DiscountScope {
    GLOBAL(0), CATEGORY(1), SUB_CATEGORY(2), COLOR(3), SIZE(3), PRODUCT(4), ITEM(5);

    private final int specificity;

    DiscountScope(int specificity) {
        this.specificity = specificity;
    }

    public int specificity() {
        return specificity;
    }
}
