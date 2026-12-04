package com.the.pet.service;

import com.the.pet.model.entity.PetEntity;
import com.the.pet.model.entity.SchEntity;
import com.the.pet.model.request.PetInfoDto;
import com.the.pet.repository.NoShowRepository;
import com.the.pet.repository.PetRepository;
import com.the.pet.repository.SchRepository;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

@Service
public class PetService {
    @Autowired
    private PetRepository petRepository;
    @Autowired
    private SchRepository schRepository;
    @Autowired
    private NoShowRepository noShowRepository;


    public List<PetEntity> getAllPets() {
        return petRepository.findAll();
    }



    public void savePet(PetEntity pet) {
        petRepository.save(pet);
    }

    public PetEntity getPetById(Long petId) {
        return petRepository.findById(Math.toIntExact(petId)).orElse(null);
    }


    public PetInfoDto getPetDetails(Long petId) {
        PetEntity pet = petRepository.findById(Math.toIntExact(petId)).orElseThrow(() -> new RuntimeException("Pet not found"));
        List<SchEntity> lastGroomings = schRepository.findLastGroomingByPetId(pet.getPetId());

        SchEntity lastGrooming = lastGroomings.isEmpty() ? null : lastGroomings.get(0);
        LocalDate groomingDate = lastGrooming != null ? lastGrooming.getSchDate() : null;
        String groomingStyle = lastGrooming != null ? lastGrooming.getGroomingStyle() : "정보 없음";
        String photoUrl = lastGrooming != null ? lastGrooming.getPhotoUrl() : null;

        int noShowCount = noShowRepository.countNoShow(petId);  // 노쇼 카운트

        return new PetInfoDto(
                pet.getPetId(),
                pet.getPetName(),
                pet.getPetBreed(),
                pet.getPetWeight(),
                pet.getOwnerId(),
                groomingDate,
                groomingStyle,
                photoUrl,
                noShowCount
        );
    }


    public List<PetInfoDto> catchphone(Long ownerId) {
        return toInfoDtos(petRepository.findByOwnerId(ownerId));
    }

    public List<PetInfoDto> getAllPetDetails() {
        return toInfoDtos(petRepository.findAll());
    }

    /**
     * 반려동물 목록 → 최근 미용·노쇼 정보를 담은 DTO.
     * 예전에는 반려동물마다 쿼리를 2번씩 보내 수백 번 DB를 왕복했지만,
     * 이제는 900마리당 쿼리 2번으로 한꺼번에 가져온다. (응답 형식은 그대로)
     */
    private List<PetInfoDto> toInfoDtos(List<PetEntity> pets) {
        Map<Long, Object[]> lastGrooming = new HashMap<>();
        Map<Long, Integer> noShows = new HashMap<>();
        List<Long> ids = pets.stream().map(PetEntity::getPetId).filter(Objects::nonNull).distinct().toList();
        for (int i = 0; i < ids.size(); i += 900) {
            List<Long> chunk = ids.subList(i, Math.min(i + 900, ids.size()));
            for (Object[] row : schRepository.findGroomingSummaryByPetIds(chunk)) {
                lastGrooming.putIfAbsent((Long) row[0], row);   // 최신순 정렬이라 처음 나온 행이 가장 최근
            }
            for (Object[] row : noShowRepository.countNoShowByPetIds(chunk)) {
                noShows.put((Long) row[0], ((Number) row[1]).intValue());
            }
        }

        List<PetInfoDto> result = new ArrayList<>(pets.size());
        for (PetEntity pet : pets) {
            Object[] g = lastGrooming.get(pet.getPetId());
            result.add(new PetInfoDto(
                    pet.getPetId(),
                    pet.getPetName(),
                    pet.getPetBreed(),
                    pet.getPetWeight(),
                    pet.getOwnerId(),
                    g != null ? (LocalDate) g[1] : null,
                    g != null ? (String) g[2] : "정보 없음",
                    g != null ? (String) g[3] : null,
                    noShows.getOrDefault(pet.getPetId(), 0)
            ));
        }
        result.sort(Comparator.comparing(PetInfoDto::getPetId));
        return result;
    }



}
