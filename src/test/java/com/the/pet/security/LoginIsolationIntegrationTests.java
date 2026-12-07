package com.the.pet.security;

import com.the.pet.model.entity.PetEntity;
import com.the.pet.repository.PetRepository;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.test.web.servlet.MockMvc;
import com.fasterxml.jackson.databind.ObjectMapper;

import java.util.List;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest(properties = {
        "spring.datasource.url=jdbc:h2:mem:login-test;DB_CLOSE_DELAY=-1",
        "spring.datasource.driver-class-name=org.h2.Driver",
        "spring.jpa.hibernate.ddl-auto=create-drop",
        "spring.security.user.name=user",
        "spring.security.user.password=original-password",
        "oracle.oci.config.path=unused",
        "oracle.oci.config.profile=unused",
        "oracle.object-storage.namespace=unused",
        "oracle.object-storage.bucket-name=unused",
        "kakao.api.url=http://localhost",
        "kakao.api.admin-key=unused"
})
@AutoConfigureMockMvc
class LoginIsolationIntegrationTests {
    @Autowired MockMvc mvc;
    @Autowired ObjectMapper json;
    @Autowired PetRepository pets;

    @AfterEach
    void clearAuthentication() { SecurityContextHolder.clearContext(); }

    @Test
    void user2LoginOnlySeesOwnData() throws Exception {
        SecurityContextHolder.getContext().setAuthentication(
                new UsernamePasswordAuthenticationToken("user", null, List.of()));
        PetEntity existing = new PetEntity();
        existing.setPetName("original-shop-pet");
        pets.saveAndFlush(existing);
        SecurityContextHolder.clearContext();

        String body = mvc.perform(post("/flutterLogin").contentType("application/json")
                        .content("{\"username\":\"user2\",\"password\":\"1111\"}"))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString();
        String token = json.readTree(body).get("token").asText();
        mvc.perform(get("/selectAll").header("Authorization", "Bearer " + token))
                .andExpect(status().isOk()).andExpect(content().json("[]"));
        mvc.perform(post("/flutterLogin").contentType("application/json")
                        .content("{\"username\":\"user2\",\"password\":\"wrong\"}"))
                .andExpect(status().isUnauthorized());
        mvc.perform(get("/selectAll").header("Authorization", "Bearer invalid"))
                .andExpect(status().is3xxRedirection());
        mvc.perform(post("/login").param("username", "user2").param("password", "1111"))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/calendar"));
    }
}
