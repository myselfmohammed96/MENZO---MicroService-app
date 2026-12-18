package com.menzo.Product_Service.product.common;

import jakarta.persistence.Query;

import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Used to build WHERE clause
 * JPQL builder for optional-filter:
 * add predicates only when the filter was actually sent
 * (no "? is null or" tricks).
 */
public final class Jpql {

    private final StringBuilder where = new StringBuilder();
    private final Map<String, Object> params = new LinkedHashMap<>();


    /**
     * Adds a predicate to the WHERE clause with 'AND'
     */
    public Jpql and(String predicate) {
        where.append(where.isEmpty() ? " WHERE " : " AND ")
                .append(predicate);
        return this;
    }


    /**
     * Adds the predicate to the WHERE clause with 'AND' (using :name, if value is not null)
     * adds the predicate value to the params map
     */
    public Jpql and(String predicate, String name, Object value) {
        if (value != null) {
            and(predicate);
            params.put(name, value);
        }
        return this;
    }


    /**
     * Adds the param values to the params map
     */
    public Jpql param(String name, Object value) {
        params.put(name, value);
        return this;
    }


    /**
     * Provide the WHERE clause as string
     */
    public String where() {
        return where.toString();
    }


    /**
     * Apply the query of type Q (Q must extend jakarta.persistence.Query)
     *  - sets the parameter values from the params map and returns the query
     *  - could throw ParameterNotFoundException, if the query name doesn't match with the params key
     */
    public <Q extends Query> Q apply(Q query) {
        params.forEach(query::setParameter);
        return query;
    }
}
