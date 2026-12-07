package com.the.pet;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.data.jpa.repository.config.EnableJpaRepositories;
import com.the.pet.repository.TenantRepositoryImpl;

@SpringBootApplication
@EnableJpaRepositories(repositoryBaseClass = TenantRepositoryImpl.class)
public class PetApplication {

	public static void main(String[] args) {
		SpringApplication.run(PetApplication.class, args);
	}
}
