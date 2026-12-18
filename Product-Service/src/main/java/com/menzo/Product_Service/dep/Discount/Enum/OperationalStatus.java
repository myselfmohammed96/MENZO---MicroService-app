package com.menzo.Product_Service.dep.Discount.Enum;

public enum OperationalStatus {

//  Lifecycle
    SCHEDULED,
    ACTIVE,
    PAUSED,
    EXPIRED,

//  Manual/terminal
    INACTIVE,
    CANCELLED,

//  Coupon specific
    REDEEMED,
    USED,
    LIMITED

}
