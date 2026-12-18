package com.menzo.Product_Service.repository;

import com.example.productservice.commerce.entity.ItemPolicy;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.UUID;

public interface ItemPolicyRepository extends JpaRepository<ItemPolicy, UUID> {
}
