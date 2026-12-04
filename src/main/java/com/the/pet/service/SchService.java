package com.the.pet.service;

import com.the.pet.model.entity.PetEntity;
import com.the.pet.model.entity.SchEntity;
import com.the.pet.repository.PetRepository;
import com.the.pet.repository.SchRepository;
import com.the.pet.util.ViewFormat;
import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import java.time.LocalDate;
import java.util.*;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

@Service
public class SchService {
    @Autowired
    private SchRepository schRepository;
    @Autowired
    private PetRepository petRepository;
    @PersistenceContext
    private EntityManager entityManager;

    private static final Pattern TIME = Pattern.compile("^(\\d{1,2})\\s*:\\s*(\\d{1,2})");

    /** "9:30", "14:00" 같은 시간 문자열을 분 단위로 (정렬용) */
    public static int timeKey(String t) {
        if (t == null) return 9999;
        Matcher m = TIME.matcher(t.trim());
        return m.find() ? Integer.parseInt(m.group(1)) * 60 + Integer.parseInt(m.group(2)) : 9999;
    }

    /** 날짜 오름차순, 같은 날은 시간 순 ("9:00"이 "10:00"보다 먼저 오도록) */
    public static final Comparator<SchEntity> BY_DATE_TIME = Comparator
            .comparing(SchEntity::getSchDate, Comparator.nullsLast(Comparator.naturalOrder()))
            .thenComparingInt(s -> timeKey(s.getSchTime()));

    public List<SchEntity> getAllSch() {
        return schRepository.findAll();
    }

    public List<SchEntity> getSchedulesForNextMonth(int year, int month) {
        LocalDate startDate = LocalDate.of(year, month, 1);
        LocalDate nextMonthStart = startDate.plusMonths(1);
        return schRepository.findSchedulesBetween(startDate, nextMonthStart);
    }

    public int getTotalPriceForCardPayments(String paymentMethod, int year, int month) {
        LocalDate startDate = LocalDate.of(year, month, 1);
        LocalDate nextMonthStart = startDate.plusMonths(1);
        Integer totalPrice = schRepository.findTotalPriceByPaymentMethod(paymentMethod, startDate, nextMonthStart);
        return (totalPrice != null) ? totalPrice : 0;
    }

    public int getTotalOutcomeForCardPayments(String paymentMethod, LocalDate startDate, LocalDate endDate) {
        Integer totalPrice = schRepository.TotalPriceByPaymentMethod(paymentMethod, startDate, endDate);
        return (totalPrice != null) ? totalPrice : 0;
    }

    public List<String> getPhotoUrlsByPetId(Long petId) {
        return schRepository.findPhotoUrlsByPetId(petId);
    }

    public String getLatestPhotoByPetId(Long petId) {
        return schRepository.findLatestPhotoByPetId(petId);
    }

    /**
     * 예약 목록에 반려동물 이름/연락처를 채워 넣는다.
     * (예전에는 예약 1건마다 쿼리 2번 → 이제 한 번에 조회)
     * 삭제된 반려동물의 예약이 있어도 오류가 나지 않는다.
     */
    public List<SchEntity> withPetInfo(List<SchEntity> list) {
        if (list == null || list.isEmpty()) return list;
        List<Long> ids = list.stream().map(SchEntity::getPetId).filter(Objects::nonNull).distinct().collect(Collectors.toList());
        Map<Long, PetEntity> pets = new HashMap<>();
        for (int i = 0; i < ids.size(); i += 900) {   // Oracle IN 절 1000개 제한
            for (PetEntity p : petRepository.findByPetIdIn(ids.subList(i, Math.min(i + 900, ids.size())))) {
                pets.put(p.getPetId(), p);
            }
        }
        for (SchEntity s : list) {
            PetEntity p = pets.get(s.getPetId());
            if (p != null) {
                s.setPetName(p.getPetName());
                s.setOwnerId(ViewFormat.formatPhone(p.getOwnerId()));
            } else {
                s.setPetName("(삭제된 반려동물)");
                s.setOwnerId("");
            }
        }
        return list;
    }

    /** 한 달 동안 날짜별 예약 건수 (달력 표시용) */
    public Map<String, Integer> monthlyCounts(int year, int month) {
        Map<String, Integer> counts = new TreeMap<>();
        for (SchEntity s : getSchedulesForNextMonth(year, month)) {
            if (s.getSchDate() != null) counts.merge(s.getSchDate().toString(), 1, Integer::sum);
        }
        return counts;
    }

    public long countBetween(LocalDate start, LocalDate end) {
        return schRepository.countBySchDateBetween(start, end);
    }
}
