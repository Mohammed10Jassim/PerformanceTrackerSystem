package com.pt.PerformanceTracker;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;

import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** Swagger stays closed without an admin token unless app.swagger.public is set, as in production. */
@SpringBootTest(properties = "app.swagger.public=false")
class SwaggerLockedTest
{
    @Autowired
    private WebApplicationContext applicationContext;

    @Test
    void swaggerNeedsALogin() throws Exception
    {
        var mvc = MockMvcBuilders.webAppContextSetup(applicationContext).apply(springSecurity()).build();
        mvc.perform(get("/v3/api-docs")).andExpect(status().isUnauthorized());
        mvc.perform(get("/swagger-ui/index.html")).andExpect(status().isUnauthorized());
    }
}
