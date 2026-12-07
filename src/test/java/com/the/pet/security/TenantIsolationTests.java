package com.the.pet.security;

import com.the.pet.model.entity.PetEntity;
import com.the.pet.repository.PetRepository;
import com.the.pet.repository.SchRepository;
import com.the.pet.model.entity.SchEntity;
import com.the.pet.repository.NoShowRepository;
import com.the.pet.model.entity.NoShowEntity;
import com.the.pet.repository.ReserRepository;
import com.the.pet.model.entity.ReserEntity;
import org.springframework.transaction.support.TransactionTemplate;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;
import org.springframework.context.annotation.Import;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

@DataJpaTest(properties = "spring.jpa.hibernate.ddl-auto=create-drop")
@Import(TenantResolver.class)
@Transactional(propagation = Propagation.NOT_SUPPORTED)
class TenantIsolationTests {
    @Autowired PetRepository pets;
    @Autowired SchRepository schedules;
    @Autowired NoShowRepository noShows;
    @Autowired ReserRepository reservations;
    @Autowired TransactionTemplate transactions;

    private void login(String username) {
        SecurityContextHolder.getContext().setAuthentication(
                new UsernamePasswordAuthenticationToken(username, null, List.of()));
    }

    @Test
    void secondBusinessCanCreateAndUpdateItsOwnReservation() {
        login("user2");
        PetEntity pet = new PetEntity();
        pet.setPetName("second shop pet");
        pet = pets.saveAndFlush(pet);
        ReserEntity reservation = new ReserEntity();
        reservation.setPetId(pet.getPetId());
        reservation.setOwnerId(12345678L);
        reservation.setReserDate(java.time.LocalDate.now());
        reservation = reservations.saveAndFlush(reservation);

        ReserEntity fromRequest = new ReserEntity();
        fromRequest.setReserId(reservation.getReserId());
        fromRequest.setPetId(pet.getPetId());
        fromRequest.setOwnerId(12345678L);
        fromRequest.setReserDate(java.time.LocalDate.now());
        fromRequest.setReserNotes("updated");
        reservations.saveAndFlush(fromRequest);
        assertEquals("updated", reservations.findById(Math.toIntExact(reservation.getReserId())).orElseThrow().getReserNotes());
        login("user");
        assertTrue(reservations.findById(Math.toIntExact(reservation.getReserId())).isEmpty());
    }

    @Test
    void bulkDeleteDoesNotRemoveOtherBusinessRecord() {
        login("user");
        PetEntity pet = new PetEntity();
        pet.setPetName("pet");
        pet = pets.saveAndFlush(pet);
        NoShowEntity noShow = new NoShowEntity();
        noShow.setPetId(pet.getPetId());
        noShow.setNoshowCancelDate(new java.util.Date());
        noShow.setNoshowCancelInfo("no-show");
        long id = noShows.saveAndFlush(noShow).getNoshowId();

        login("user2");
        transactions.executeWithoutResult(status -> noShows.deleteNoshow(id));
        login("user");
        assertTrue(noShows.findById(id).isPresent());
    }

    @AfterEach
    void clearAuthentication() {
        SecurityContextHolder.clearContext();
    }

    @Test
    void otherBusinessCannotListOrLoadPetById() {
        login("user");
        PetEntity pet = new PetEntity();
        pet.setPetName("first shop pet");
        long id = pets.saveAndFlush(pet).getPetId();

        login("user2");
        assertTrue(pets.findAll().stream().noneMatch(p -> p.getPetId().equals(id)));
        assertTrue(pets.findById(Math.toIntExact(id)).isEmpty());
        pets.deleteById(Math.toIntExact(id));

        PetEntity forged = new PetEntity();
        forged.setPetId(id);
        forged.setPetName("replacement");
        assertThrows(org.springframework.dao.InvalidDataAccessApiUsageException.class, () -> pets.save(forged));

        SchEntity schedule = new SchEntity();
        schedule.setPetId(id);
        schedule.setSchDate(java.time.LocalDate.now());
        assertThrows(org.springframework.dao.InvalidDataAccessApiUsageException.class, () -> schedules.save(schedule));

        login("user");
        assertEquals("first shop pet", pets.findById(Math.toIntExact(id)).orElseThrow().getPetName());
    }
}
