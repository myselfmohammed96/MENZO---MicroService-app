package com.menzo.Product_Service.repository;

import com.example.productservice.commerce.entity.ProductPolicy;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.UUID;

public interface ProductPolicyRepository extends JpaRepository<ProductPolicy, UUID> {
}
