package com.menzo.Product_Service.Modules.Product.Repo;

import com.menzo.Product_Service.dep.Product.Repository.ProductsRepository;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;

@SpringBootTest
public class ProductsRepoCustomTest {

    @Autowired
    private ProductsRepository productsRepo;

//    @Test
//    public void testFindProductsContaining() {
//        String[] keywords = {"white", "L", "shirt"};
//        List<Long> result = productsRepo.findProductsContaining(keywords);
//        System.out.println(result);
//    }
}
