package com.the.pet;

import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;

@SpringBootTest(properties = {
        "spring.datasource.url=jdbc:h2:mem:context-test;DB_CLOSE_DELAY=-1",
        "spring.datasource.driver-class-name=org.h2.Driver",
        "spring.jpa.hibernate.ddl-auto=create-drop",
        "oracle.oci.config.path=unused",
        "oracle.oci.config.profile=unused",
        "oracle.object-storage.namespace=unused",
        "oracle.object-storage.bucket-name=unused",
        "kakao.api.url=http://localhost",
        "kakao.api.admin-key=unused"
})
class PetApplicationTests {

	@Test
	void contextLoads() {
	}

}
