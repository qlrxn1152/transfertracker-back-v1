package com.dhoon.transfertracker;

import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;

@org.testcontainers.junit.jupiter.Testcontainers
@SpringBootTest(properties = {"firebase.enabled=false", "production.post-sync.enabled=false", "production.post-recovery.enabled=false"})
@ActiveProfiles("test")
class TransferTrackerApplicationTests {
    @org.testcontainers.junit.jupiter.Container
    static org.testcontainers.mysql.MySQLContainer mysql = new org.testcontainers.mysql.MySQLContainer("mysql:8.4");

    @org.springframework.test.context.DynamicPropertySource
    static void database(org.springframework.test.context.DynamicPropertyRegistry r) {
        r.add("spring.datasource.url", mysql::getJdbcUrl);
        r.add("spring.datasource.username", mysql::getUsername);
        r.add("spring.datasource.password", mysql::getPassword);
    }


	@Test
	void contextLoads() {
	}

}
