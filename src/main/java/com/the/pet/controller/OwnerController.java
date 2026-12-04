package com.the.pet.controller;

import com.the.pet.model.entity.OwnerEntity;
import com.the.pet.model.entity.PetEntity;
import com.the.pet.repository.OwnerRepository;
import com.the.pet.service.PetService;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import java.util.List;

@Controller
@Slf4j
public class OwnerController {

    @Autowired
    private OwnerRepository ownerRepository;
    @Autowired
    private PetService petService;

    @GetMapping("/owners/ownerAdd")
    public String ownerAdd(@RequestParam("petId") Long petId, Model model) {
        PetEntity pet = petService.getPetById(petId);
        List<OwnerEntity> owners = ownerRepository.findByPetId(petId);
        model.addAttribute("petId", petId);
        model.addAttribute("pet", pet);
        model.addAttribute("owners", owners);
        // 앞에 "/" 가 붙으면 jar 로 실행할 때 템플릿을 찾지 못함
        return "owners/ownerAdd";
    }

    @PostMapping("/deleteOwner")
    public String deleteOwner(@RequestParam Long extraownerId, @RequestParam Long petId, RedirectAttributes ra) {
        ownerRepository.deleteById(extraownerId);
        ra.addFlashAttribute("toast", "연락처를 삭제했습니다.");
        return "redirect:/pets/petDetail?petId=" + petId;
    }
}
