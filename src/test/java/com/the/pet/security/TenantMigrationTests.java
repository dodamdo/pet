package com.the.pet.security;

import org.junit.jupiter.api.Test;
import org.springframework.core.io.ClassPathResource;
import org.springframework.jdbc.datasource.init.ResourceDatabasePopulator;
import org.springframework.jdbc.datasource.DriverManagerDataSource;
import org.springframework.jdbc.core.JdbcTemplate;

import static org.junit.jupiter.api.Assertions.assertEquals;

class TenantMigrationTests {
    @Test
    void migrationKeepsExistingRowsAndAssignsFirstBusiness() {
        var dataSource = new DriverManagerDataSource(
                "jdbc:h2:mem:migration-test;MODE=Oracle;DB_CLOSE_DELAY=-1", "sa", "");
        var jdbc = new JdbcTemplate(dataSource);
        jdbc.execute("create table pet (pet_id number primary key, pet_name varchar(100))");
        jdbc.execute("create table schedule (sch_id number primary key, sch_date date)");
        jdbc.execute("create table reservation (reser_id number primary key, reser_date date)");
        jdbc.execute("create table extraowner (extraowner_id number primary key, pet_id number)");
        jdbc.execute("create table noshow (noshow_id number primary key, pet_id number)");
        jdbc.update("insert into pet (pet_id, pet_name) values (1, 'original')");
        jdbc.update("insert into schedule (sch_id) values (2)");
        jdbc.update("insert into reservation (reser_id) values (3)");
        jdbc.update("insert into extraowner (extraowner_id, pet_id) values (4, 1)");
        jdbc.update("insert into noshow (noshow_id, pet_id) values (5, 1)");

        new ResourceDatabasePopulator(new ClassPathResource("db/tenant-migration-oracle.sql")).execute(dataSource);

        for (String table : new String[]{"pet", "schedule", "reservation", "extraowner", "noshow"}) {
            assertEquals(1, jdbc.queryForObject("select count(*) from " + table + " where tenant_id = 1", Integer.class));
        }
        assertEquals("original", jdbc.queryForObject("select pet_name from pet where pet_id = 1", String.class));
    }
}
