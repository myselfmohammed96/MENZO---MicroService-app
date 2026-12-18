package com.menzo.Product_Service.Modules.Product.Service;

import com.menzo.Product_Service.dep.GlobalComponents.Service.UtilityService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;

import java.lang.reflect.Method;

@SpringBootTest
class UtilityServiceTest {

    @Autowired
    private UtilityService utilityService;

    @Test
    public void testGenerateAbbreviation() {
//        String abb = utilityService.generateAbbreviation("Colors", "Dark purple");
        String abb = utilityService.generateAbbreviation("sub-category", "Joggers");
        System.out.println("Abbreviation: " + abb);
    }

    @Test
    public void testEnsureUniqueAbbreviation() throws Exception {
        Method method = UtilityService.class.getDeclaredMethod(
                "ensureUniqueAbbreviation",
                String.class,
                StringBuilder.class
        );
        method.setAccessible(true);
        String abbreviation = (String) method.invoke(
                utilityService,
                "sub-category",
                new StringBuilder("J")
        );
        System.out.println(abbreviation);
    }
}