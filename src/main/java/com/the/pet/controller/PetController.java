package com.the.pet.controller;

import com.the.pet.model.entity.NoShowEntity;
import com.the.pet.model.entity.OwnerEntity;
import com.the.pet.model.entity.PetEntity;
import com.the.pet.model.entity.SchEntity;
import com.the.pet.repository.NoShowRepository;
import com.the.pet.repository.OwnerRepository;
import com.the.pet.repository.PetRepository;
import com.the.pet.repository.SchRepository;
import com.the.pet.service.ObjectStorageService;
import com.the.pet.service.PetService;
import com.the.pet.service.SchService;
import com.the.pet.util.ViewFormat;
import jakarta.transaction.Transactional;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.web.PageableDefault;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import java.io.File;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDate;
import java.util.*;

@Controller
@Slf4j
public class PetController {
    private static final int PAGE_SIZE = 15;

    @Autowired
    private PetService petService;
    @Autowired
    private ObjectStorageService objectStorageService;
    @Autowired
    private SchRepository schRepository;
    @Autowired
    private PetRepository petRepository;
    @Autowired
    private SchService schService;
    @Autowired
    private NoShowRepository noshowRepository;
    @Autowired
    private OwnerRepository ownerRepository;
    @Autowired
    private ViewFormat viewFormat;

    private void addPaging(Model model, Page<?> page) {
        model.addAttribute("currentPage", page.getNumber() + 1);
        model.addAttribute("totalPages", page.getTotalPages());
        model.addAttribute("totalElements", page.getTotalElements());
        model.addAttribute("prevPage", page.hasPrevious() ? page.getNumber() - 1 : null);
        model.addAttribute("nextPage", page.hasNext() ? page.getNumber() + 1 : null);
        model.addAttribute("lastPage", Math.max(page.getTotalPages() - 1, 0));
        int cur = page.getNumber();
        int from = Math.max(0, cur - 2);
        int to = Math.min(page.getTotalPages() - 1, from + 4);
        from = Math.max(0, to - 4);
        List<Integer> pages = new ArrayList<>();
        for (int i = from; i <= to; i++) pages.add(i);
        model.addAttribute("pageNumbers", pages);
    }

    @GetMapping("/pets/petList")
    public String getAllPets(Model model, @PageableDefault(size = PAGE_SIZE) Pageable pageable) {
        pageable = PageRequest.of(pageable.getPageNumber(), PAGE_SIZE, Sort.by("petId").descending());
        Page<PetEntity> pets = petRepository.findAll(pageable);
        model.addAttribute("pets", pets);
        addPaging(model, pets);
        return "pets/petList";
    }

    @GetMapping("/pets/petSearch")
    public String getPetSearch(
            @RequestParam(value = "search", required = false) String search,
            Model model,
            @PageableDefault(size = PAGE_SIZE) Pageable pageable) {

        if (search == null || search.isBlank()) return "redirect:/pets/petList";
        search = search.trim();
        // 전화번호를 010-1234-5678 형태로 입력해도 검색되도록
        String digits = search.replaceAll("[\\s-]", "");
        boolean isNumeric = digits.matches("\\d{1,18}");
        if (isNumeric && digits.length() > 3 && digits.startsWith("010")) digits = digits.substring(3);

        pageable = PageRequest.of(pageable.getPageNumber(), PAGE_SIZE, Sort.by("petId").descending());
        Page<PetEntity> pets;
        List<OwnerEntity> owners;
        if (isNumeric) {
            model.addAttribute("searchtype", "전화번호 검색");
            Long ownerId = Long.parseLong(digits);
            pets = petRepository.findByOwnerIdLike(ownerId, pageable);
            owners = ownerRepository.findByOwnerId(ownerId);
        } else {
            model.addAttribute("searchtype", "이름 검색");
            pets = petRepository.findByPetNameContainingIgnoreCase(search, pageable);
            owners = ownerRepository.findByPetName(search);
        }

        model.addAttribute("pets", pets);
        model.addAttribute("owners", owners);
        model.addAttribute("search", search);
        addPaging(model, pets);
        return "pets/petSearch";
    }

    @GetMapping("/pets/petadd")
    public String petadd(Model model) {
        PetEntity pet = new PetEntity();
        pet.setShopId(1L);
        model.addAttribute("pet", pet);
        return "pets/petadd";
    }

    @PostMapping("/pets/petadd")
    public String petaddpost(@ModelAttribute PetEntity pet, RedirectAttributes ra) {
        if (pet.getShopId() == null) pet.setShopId(1L);
        PetEntity saved = petRepository.save(pet);
        ra.addFlashAttribute("toast", pet.getPetName() + " 등록 완료!");
        return "redirect:/pets/petDetail?petId=" + saved.getPetId();
    }

    @GetMapping("/pets/petDetail")
    public String petDetail(@RequestParam("petId") Long petId, @RequestParam(defaultValue = "0") int page,
                            @RequestParam(defaultValue = "0") int photoPage, Model model, RedirectAttributes ra) {
        PetEntity pet = petService.getPetById(petId);
        if (pet == null) {
            ra.addFlashAttribute("toast", "반려동물 정보를 찾을 수 없습니다.");
            return "redirect:/pets/petList";
        }
        pet.setFormattedOwnerId(ViewFormat.formatPhone(pet.getOwnerId()));
        model.addAttribute("pet", pet);

        Sort order = Sort.by(Sort.Order.desc("schDate"), Sort.Order.desc("schId"));
        Page<SchEntity> history = schRepository.findByPetId(petId, PageRequest.of(Math.max(0, page), 15, order));
        Page<SchEntity> photoResult = schRepository.findByPetIdAndPhotoUrlIsNotNullAndPhotoUrlNot(petId, "", PageRequest.of(Math.max(0, photoPage), 8, order));
        model.addAttribute("petsch", history.getContent());
        model.addAttribute("historyPage", history);
        model.addAttribute("photoPage", photoResult);
        LocalDate today = LocalDate.now();
        SchEntity last = schRepository.findFirstByPetIdAndSchDateLessThanEqualOrderBySchDateDescSchIdDesc(petId, today);
        SchEntity next = schRepository.findFirstByPetIdAndSchDateGreaterThanOrderBySchDateAscSchIdAsc(petId, today);
        model.addAttribute("visitCount", schRepository.countByPetIdAndSchDateLessThanEqual(petId, today));
        model.addAttribute("totalSpent", schRepository.totalSpent(petId, today));
        model.addAttribute("lastVisit", last);
        model.addAttribute("nextVisit", next);
        model.addAttribute("daysSinceLast", last == null ? null : java.time.temporal.ChronoUnit.DAYS.between(last.getSchDate(), today));

        // 사진 (최신 사진이 먼저)
        List<String> photos = photoResult.getContent().stream().map(SchEntity::getPhotoUrl).toList();
        model.addAttribute("photoUrls", photos);
        List<String> photoFull = new ArrayList<>();
        for (String p : photos) photoFull.add(viewFormat.photo(p));
        model.addAttribute("photoFullUrls", photoFull);
        model.addAttribute("today", today);

        // 노쇼 / 당일취소
        model.addAttribute("noshowcount", noshowRepository.countNoShow(petId));
        model.addAttribute("cancelcount", noshowRepository.countCancel(petId));
        model.addAttribute("noshowlist", noshowRepository.findNoShowList(petId));
        model.addAttribute("cancellist", noshowRepository.findCancelList(petId));

        // 추가 연락처
        model.addAttribute("owners", ownerRepository.findByPetId(petId));
        return "pets/petDetail";
    }

    @GetMapping("/slider")
    public String slider(@RequestParam("petId") Integer petId, Model model) {
        List<String> photoUrls = schService.getPhotoUrlsByPetId(Long.valueOf(petId));
        if (photoUrls == null || photoUrls.isEmpty()) {
            photoUrls = List.of("default-pet.jpg");
        }
        model.addAttribute("photoUrls", photoUrls);
        return "slider";
    }

    @GetMapping("/pets/petUpdate")
    public String showUpdateForm(@RequestParam("petId") Long petId, Model model, RedirectAttributes ra) {
        PetEntity pet = petService.getPetById(petId);
        if (pet == null) {
            ra.addFlashAttribute("toast", "반려동물 정보를 찾을 수 없습니다.");
            return "redirect:/pets/petList";
        }
        model.addAttribute("pet", pet);
        return "pets/petUpdate";
    }

    /** 정보 수정: 화면에 있는 항목만 반영 (매장 ID 등 다른 값은 그대로 유지) */
    @PostMapping("/pets/petUpdate")
    public String updatePet(@ModelAttribute("pet") PetEntity form, RedirectAttributes ra) {
        PetEntity pet = form.getPetId() == null ? null : petService.getPetById(form.getPetId());
        if (pet == null) {
            ra.addFlashAttribute("toast", "반려동물 정보를 찾을 수 없습니다.");
            return "redirect:/pets/petList";
        }
        pet.setPetName(form.getPetName());
        pet.setOwnerId(form.getOwnerId());
        pet.setPetBreed(form.getPetBreed());
        pet.setPetGender(form.getPetGender());
        pet.setPetAge(form.getPetAge());
        pet.setPetWeight(form.getPetWeight());
        pet.setPetNotes(form.getPetNotes());
        pet.setIsAltered(form.getIsAltered());
        petRepository.save(pet);
        ra.addFlashAttribute("toast", "정보를 수정했습니다.");
        return "redirect:/pets/petDetail?petId=" + pet.getPetId();
    }

    @PostMapping("/pets/petDelete")
    public String deletePet(@ModelAttribute("pet") PetEntity pet, RedirectAttributes ra) {
        petRepository.deleteById(Math.toIntExact(pet.getPetId()));
        ra.addFlashAttribute("toast", "반려동물 정보를 삭제했습니다.");
        return "redirect:/pets/petList";
    }

    @GetMapping("/pets/petinfo")
    @ResponseBody
    public List<PetEntity> petinfo(@RequestParam(value = "search", required = false) String search) {
        if (search == null || search.isBlank()) return List.of();
        search = search.trim();
        String digits = search.replaceAll("[\\s-]", "");
        if (digits.matches("\\d{1,18}")) {
            if (digits.length() > 3 && digits.startsWith("010")) digits = digits.substring(3);
            return petRepository.findByOwnerIdLike(Long.parseLong(digits));
        }
        return petRepository.findByPetNameContainingIgnoreCase(search);
    }

    @PostMapping("/pets/uploadPhoto")
    public String uploadPhoto(@RequestParam("file") MultipartFile file,
                              @RequestParam("schId") Long schId,
                              @RequestParam("petId") Long petId,
                              RedirectAttributes ra) {
        Path tmp = null;
        try {
            SchEntity sch = schRepository.findBySchId(schId);
            if (sch == null) {
                ra.addFlashAttribute("toast", "예약 정보를 찾을 수 없습니다.");
                return "redirect:/pets/petDetail?petId=" + petId;
            }
            String original = file.getOriginalFilename() == null ? "photo.jpg" : new File(file.getOriginalFilename()).getName();
            String uniqueFileName = UUID.randomUUID() + "_" + original.replaceAll("[\\s/\\\\]+", "_");
            // 같은 이름의 파일이 동시에 올라와도 섞이지 않도록 임시 파일 이름을 고유하게
            tmp = Files.createTempFile("pet-upload-", "-" + uniqueFileName);
            file.transferTo(tmp);
            objectStorageService.uploadPhoto(tmp.toString(), uniqueFileName, file.getContentType());

            sch.setPhotoUrl(uniqueFileName);
            schRepository.save(sch);
            ra.addFlashAttribute("toast", "사진을 등록했습니다.");
        } catch (Exception e) {
            log.error("사진 업로드 실패", e);
            ra.addFlashAttribute("toast", "사진 업로드 실패: " + e.getMessage());
            ra.addFlashAttribute("toastType", "error");
        } finally {
            if (tmp != null) {
                try { Files.deleteIfExists(tmp); } catch (Exception ignore) { }
            }
        }
        return "redirect:/pets/petDetail?petId=" + petId;
    }

    @PostMapping("/noshow/add")
    public String addNoShow(@RequestParam Long petId,
                            @RequestParam @DateTimeFormat(pattern = "yyyy-MM-dd") Date noshowCancelDate,
                            @RequestParam String noshowCancelInfo,
                            RedirectAttributes ra) {
        NoShowEntity noShowEntity = new NoShowEntity();
        noShowEntity.setPetId(petId);
        noShowEntity.setNoshowCancelDate(noshowCancelDate);
        noShowEntity.setNoshowCancelInfo(noshowCancelInfo);
        noshowRepository.save(noShowEntity);
        ra.addFlashAttribute("toast", noshowCancelInfo + " 기록을 추가했습니다.");
        return "redirect:/pets/petDetail?petId=" + petId;
    }

    @Transactional
    @PostMapping("/noshow/delete")
    public String deleteNoshow(@RequestParam Long noshowId, @RequestParam Long petId, RedirectAttributes ra) {
        noshowRepository.deleteNoshow(noshowId);
        ra.addFlashAttribute("toast", "기록을 삭제했습니다.");
        return "redirect:/pets/petDetail?petId=" + petId;
    }

    @Transactional
    @PostMapping("/pets/ownerAdd")
    public String ownerAddDB(@ModelAttribute OwnerEntity owner, RedirectAttributes ra) {
        if (owner.getPetName() == null || owner.getPetName().isBlank()) {
            PetEntity pet = petService.getPetById(owner.getPetId());
            if (pet != null) owner.setPetName(pet.getPetName());
        }
        ownerRepository.save(owner);
        ra.addFlashAttribute("toast", "연락처를 추가했습니다.");
        return "redirect:/pets/petDetail?petId=" + owner.getPetId();
    }
}
