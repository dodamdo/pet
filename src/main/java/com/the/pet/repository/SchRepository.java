package com.the.pet.repository;


import com.the.pet.model.entity.SchEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDate;
import java.util.List;

public interface SchRepository extends JpaRepository<SchEntity,Integer>{

    @Query("SELECT s FROM SchEntity s WHERE :search = '' OR LOWER(s.groomingStyle) LIKE LOWER(CONCAT('%', CONCAT(:search, '%'))) OR str(s.schDate) LIKE CONCAT('%', CONCAT(:search, '%')) OR EXISTS (SELECT p.petId FROM PetEntity p WHERE p.petId = s.petId AND (LOWER(p.petName) LIKE LOWER(CONCAT('%', CONCAT(:search, '%'))) OR (:digits <> '' AND str(p.ownerId) LIKE CONCAT('%', CONCAT(:digits, '%')))))")
    Page<SchEntity> searchSchedules(@Param("search") String search, @Param("digits") String digits, Pageable pageable);
    Page<SchEntity> findByPetId(Long petId, Pageable pageable);
    Page<SchEntity> findByPetIdAndPhotoUrlIsNotNullAndPhotoUrlNot(Long petId, String empty, Pageable pageable);
    long countByPetIdAndSchDateLessThanEqual(Long petId, LocalDate date);
    @Query("SELECT COALESCE(SUM(s.groomingPrice), 0) FROM SchEntity s WHERE s.petId = :petId AND s.schDate <= :date")
    long totalSpent(@Param("petId") Long petId, @Param("date") LocalDate date);
    SchEntity findFirstByPetIdAndSchDateLessThanEqualOrderBySchDateDescSchIdDesc(Long petId, LocalDate date);
    SchEntity findFirstByPetIdAndSchDateGreaterThanOrderBySchDateAscSchIdAsc(Long petId, LocalDate date);
    List<SchEntity> findTop3ByPetIdOrderBySchDateDescSchIdDesc(Long petId);


    @Query("SELECT s FROM SchEntity s WHERE s.schDate >= :startDate AND s.schDate < :nextMonthStart ORDER BY s.schDate ASC, s.schTime ASC")
    List<SchEntity> findSchedulesBetween(@Param("startDate") LocalDate startDate, @Param("nextMonthStart") LocalDate nextMonthStart);

    List<SchEntity> findBySchDateOrderBySchTimeAsc(LocalDate schDate);
    List<SchEntity> findByPetIdOrderBySchDateAsc(Integer petId);
    List<SchEntity> findByPetIdOrderBySchDateDesc(Integer petId);

    @Query("SELECT SUM(s.groomingPrice) FROM SchEntity s WHERE s.paymentMethod = :paymentMethod AND s.schDate >= :startDate AND s.schDate < :nextMonthStart")
    Integer  findTotalPriceByPaymentMethod(@Param("paymentMethod") String paymentMethod, @Param("startDate") LocalDate startDate, @Param("nextMonthStart") LocalDate nextMonthStart);

    @Query("SELECT SUM(s.groomingPrice) FROM SchEntity s WHERE s.paymentMethod = :paymentMethod AND s.schDate >= :startDate AND s.schDate <= :endDate")
    Integer  TotalPriceByPaymentMethod(@Param("paymentMethod") String paymentMethod, @Param("startDate") LocalDate startDate, @Param("endDate") LocalDate endDate);

    SchEntity findBySchId(Long schId);

    long countBySchDateBetween(LocalDate startDate, LocalDate endDate);

    @Query("SELECT s.photoUrl FROM SchEntity s WHERE s.petId = :petId AND s.photoUrl IS NOT NULL")
    List<String> findPhotoUrlsByPetId(@Param("petId") Long petId);


    @Query("SELECT s.photoUrl FROM SchEntity s WHERE s.petId = :petId AND s.photoUrl IS NOT NULL ORDER BY s.schId DESC")
    List<String> findLatestPhotosByPetId(@Param("petId") Long petId, Pageable pageable);

    default String findLatestPhotoByPetId(Long petId) {
        return findLatestPhotosByPetId(petId, org.springframework.data.domain.PageRequest.of(0, 1))
                .stream().findFirst().orElse(null);
    }

    /** 여러 반려동물의 예약을 최신순으로 한 번에: (petId, schDate, groomingStyle, photoUrl) */
    @Query("SELECT s.petId, s.schDate, s.groomingStyle, s.photoUrl FROM SchEntity s WHERE s.petId IN :ids ORDER BY s.schDate DESC, s.schId DESC")
    List<Object[]> findGroomingSummaryByPetIds(@Param("ids") java.util.Collection<Long> ids);

    @Query("SELECT s FROM SchEntity s WHERE s.petId = :petId ORDER BY s.schDate DESC")
    List<SchEntity> findLastGroomingByPetId(@Param("petId") Long petId);





}
