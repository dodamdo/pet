package com.the.pet.controller.rest;

import com.the.pet.security.JwtTokenProvider;
import com.the.pet.service.AuthService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.security.core.userdetails.UserDetailsService;

import java.util.HashMap;
import java.util.Map;

@RestController
public class AuthController {

    @Autowired
    private AuthService authService;

    @Autowired
    private JwtTokenProvider tokenProvider;

    @Autowired
    private UserDetailsService users;

    private String fixedUsername = "user";
    private String encodedPassword = "$2a$10$TOMEogdfqpw1cLJf27AoDOMo0B8i6M.P4wXEhsqjBpd.8S6cEupAm";

    @CrossOrigin(origins = "*")
    @PostMapping("/flutterLogin")
    public ResponseEntity<Map<String, String>> login(@RequestBody Map<String, String> request) {
        if (request == null) {
            return ResponseEntity.ok().build();
        }
        String username = request.get("username");
        String password = request.get("password");
        boolean firstAccount = fixedUsername.equals(username) && password != null && authService.matches(password, encodedPassword);
        boolean secondAccount = "user2".equals(username) && password != null
                && authService.matches(password, users.loadUserByUsername("user2").getPassword());
        if (firstAccount || secondAccount) {
            String token = tokenProvider.generateToken(username);
            Map<String, String> response = new HashMap<>();
            response.put("message", "로그인 성공");
            response.put("token", token);

            return ResponseEntity.ok(response);
        }  else {
            Map<String, String> errorResponse = new HashMap<>();
            errorResponse.put("message", "인증 실패");
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED).body(errorResponse);
        }
    }
}
