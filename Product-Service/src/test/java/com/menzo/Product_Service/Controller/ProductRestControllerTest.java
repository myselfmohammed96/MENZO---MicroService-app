package com.menzo.Product_Service.Controller;

import com.menzo.Product_Service.dep.Product.Controller.ProductCommandRestController;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;

@SpringBootTest
class ProductRestControllerTest {

    @Autowired
    private ProductCommandRestController productRestController;

//    @Test
//    public void testGetAllProducts() {
//        ResponseEntity<?> allProducts = productRestController.getAdminProductListing(
//                0,
//                15,
//                "",
//                null,
//                null
//        );
//        System.out.println("Here -> " + allProducts.getBody());
//    }

}