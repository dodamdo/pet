package com.the.pet.controller;

import com.the.pet.model.entity.SchEntity;
import com.the.pet.repository.PetRepository;
import com.the.pet.repository.SchRepository;
import com.the.pet.service.SchService;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import java.time.LocalDate;
import java.util.*;
import java.util.stream.Collectors;
import java.util.stream.IntStream;

@Controller
@Slf4j
public class SchController {
    @Autowired
    private SchService schService;

    @Autowired
    private SchRepository schRepository;
    @Autowired
    private PetRepository petRepository;

    /** 월 선택 바에 보여줄 연도 (서비스 시작 2023년 ~ 내년) */
    private List<Integer> years() {
        int last = LocalDate.now().getYear() + 1;
        return IntStream.rangeClosed(2023, last).boxed().sorted(Comparator.reverseOrder()).collect(Collectors.toList());
    }

    @GetMapping("/schedule/schList")
    public String schlist(@RequestParam(defaultValue = "0") int page, @RequestParam(defaultValue = "") String search, Model model) {
        search = search.trim();
        String digits = search.replaceAll("[^0-9]", "");
        if (digits.length() > 3 && digits.startsWith("010")) digits = digits.substring(3);
        Page<SchEntity> result = schRepository.searchSchedules(search, digits,
                PageRequest.of(Math.max(0, page), 20, Sort.by(Sort.Order.desc("schDate"), Sort.Order.desc("schId"))));
        schService.withPetInfo(result.getContent());
        model.addAttribute("schList", result.getContent());
        model.addAttribute("result", result);
        model.addAttribute("search", search);
        model.addAttribute("years", years());
        model.addAttribute("year", LocalDate.now().getYear());
        model.addAttribute("month", null);
        return "schedule/schList";
    }

    @GetMapping("/schedule/schMonth")
    public String getschMonth(@RequestParam int year, @RequestParam int month, Model model) {
        if (month < 1 || month > 12) return "redirect:/schedule/schList";
        LocalDate first = LocalDate.of(year, month, 1);
        LocalDate prev = first.minusMonths(1);
        LocalDate next = first.plusMonths(1);

        List<SchEntity> schList = new ArrayList<>(schService.getSchedulesForNextMonth(year, month));
        schService.withPetInfo(schList);
        schList.sort(SchService.BY_DATE_TIME);

        int card = schService.getTotalPriceForCardPayments("카드", year, month);
        int cash = schService.getTotalPriceForCardPayments("현금", year, month);
        int account = schService.getTotalPriceForCardPayments("이체", year, month);

        model.addAttribute("schList", schList);
        model.addAttribute("year", year);
        model.addAttribute("month", month);
        model.addAttribute("previousYear", prev.getYear());
        model.addAttribute("previousMonth", prev.getMonthValue());
        model.addAttribute("nextYear", next.getYear());
        model.addAttribute("nextMonth", next.getMonthValue());
        model.addAttribute("years", years());

        model.addAttribute("card_total", card);
        model.addAttribute("cash_total", cash);
        model.addAttribute("account_total", account);
        model.addAttribute("total", card + cash + account);
        return "schedule/schMonth";
    }

    @GetMapping("/calendar")
    public String calender(@RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate schDate,
                           Model model) {
        if (schDate == null) {
            schDate = LocalDate.now();
        }
        model.addAttribute("schDate", schDate);
        model.addAttribute("today", LocalDate.now());
        return "calendar";
    }

    /** 달력에 날짜별 예약 건수 표시용 */
    @GetMapping("/calendar/summary")
    @ResponseBody
    public Map<String, Integer> calendarSummary(@RequestParam int year, @RequestParam int month) {
        return schService.monthlyCounts(year, month);
    }

    @GetMapping("/check_sch")
    @ResponseBody
    public List<SchEntity> checkSchedule(@RequestParam String date) {
        LocalDate schDate = LocalDate.parse(date);
        List<SchEntity> schList = new ArrayList<>(schRepository.findBySchDateOrderBySchTimeAsc(schDate));
        schService.withPetInfo(schList);
        schList.sort(SchService.BY_DATE_TIME);
        return schList;
    }

    @PostMapping("/calendar")
    public SchEntity addSchedule(@ModelAttribute SchEntity schentity) {
        return schRepository.save(schentity);
    }

    @GetMapping("/outcome")
    public String outcome() {
        return "outcome";
    }

    @GetMapping("/calculate")
    @ResponseBody
    public Map<String, Object> calculate(
            @RequestParam("startDate") String startDateStr,
            @RequestParam("endDate") String endDateStr) {
        LocalDate startDate = LocalDate.parse(startDateStr);
        LocalDate endDate = LocalDate.parse(endDateStr);
        int cardTotal = schService.getTotalOutcomeForCardPayments("카드", startDate, endDate);
        int cashTotal = schService.getTotalOutcomeForCardPayments("현금", startDate, endDate);
        int accountTotal = schService.getTotalOutcomeForCardPayments("이체", startDate, endDate);
        Map<String, Object> result = new HashMap<>();
        result.put("card_total", cardTotal);
        result.put("cash_total", cashTotal);
        result.put("account_total", accountTotal);
        result.put("total_amount", cardTotal + cashTotal + accountTotal);
        result.put("count", schService.countBetween(startDate, endDate));
        return result;
    }

    @GetMapping("/schedule/schUpdate")
    public String getScheduleUpdate(@RequestParam("schId") Long schId, Model model, RedirectAttributes ra) {
        SchEntity schedule = schRepository.findBySchId(schId);
        if (schedule == null) {
            ra.addFlashAttribute("toast", "예약 정보를 찾을 수 없습니다.");
            return "redirect:/schedule/schList";
        }
        schService.withPetInfo(new ArrayList<>(List.of(schedule)));
        model.addAttribute("schedule", schedule);
        return "schedule/schUpdate";
    }

    /**
     * 예약 수정: 화면에서 고칠 수 있는 항목만 반영한다.
     * (예전에는 폼에 없는 사진·예약상태 값이 지워지는 문제가 있었음)
     */
    @PostMapping("/schedule/schUpdate")
    public String schupdate(@ModelAttribute SchEntity form, RedirectAttributes ra) {
        SchEntity s = form.getSchId() == null ? null : schRepository.findBySchId(form.getSchId());
        if (s == null) {
            ra.addFlashAttribute("toast", "예약 정보를 찾을 수 없습니다.");
            return "redirect:/schedule/schList";
        }
        s.setSchDate(form.getSchDate());
        s.setSchTime(form.getSchTime());
        s.setGroomingStyle(form.getGroomingStyle());
        s.setGroomingPrice(form.getGroomingPrice());
        s.setPaymentMethod(form.getPaymentMethod());
        s.setSchNotes(form.getSchNotes());
        schRepository.save(s);
        ra.addFlashAttribute("toast", "예약을 수정했습니다.");
        return "redirect:/calendar?schDate=" + s.getSchDate();
    }

    @PostMapping("/schedule/schDelete")
    public String deleteSchedule(@RequestParam Integer schId, RedirectAttributes ra) {
        SchEntity s = schRepository.findBySchId(Long.valueOf(schId));
        schRepository.deleteById(schId);
        ra.addFlashAttribute("toast", "예약을 삭제했습니다.");
        return s != null && s.getSchDate() != null ? "redirect:/calendar?schDate=" + s.getSchDate() : "redirect:/schedule/schList";
    }

    @GetMapping("/schedule/schAdd")
    public String schAdd() {
        return "schedule/schAdd";
    }

    @PostMapping("/schedule/schAdd")
    public String schAddDB(@ModelAttribute SchEntity schentity, RedirectAttributes ra) {
        if (schentity.getPetId() == null || schentity.getSchDate() == null) {
            ra.addFlashAttribute("toast", "반려동물과 날짜를 선택해 주세요.");
            return "redirect:/schedule/schAdd";
        }
        schRepository.save(schentity);
        ra.addFlashAttribute("toast", "예약을 등록했습니다.");
        return "redirect:/calendar?schDate=" + schentity.getSchDate();
    }

    /** 예약 화면: 선택한 반려동물의 최근 예약 3건 (최신순) */
    @GetMapping("/schedule/petschinfo")
    @ResponseBody
    public List<SchEntity> petschinfo(@RequestParam(value = "petId", required = false) Integer petId) {
        if (petId == null) return List.of();
        List<SchEntity> schList = schRepository.findTop3ByPetIdOrderBySchDateDescSchIdDesc(petId.longValue());
        // 예전 코드는 가장 오래된 3건을 가져오고 있었음 → 최근 3건으로 수정
        if (schList.size() > 3) {
            schList = new ArrayList<>(schList.subList(0, 3));
        }
        schService.withPetInfo(schList);
        return schList;
    }

    @PostMapping("/schedule/schmemoupdate")
    public String schmemoupdate(@RequestParam Integer schId, @RequestParam String schNotes,
                                @RequestParam(value = "petId") Integer petId, RedirectAttributes ra) {
        SchEntity schedule = schRepository.findById(schId).orElse(null);
        if (schedule != null) {
            schedule.setSchNotes(schNotes);
            schRepository.save(schedule);
            ra.addFlashAttribute("toast", "메모를 저장했습니다.");
        }
        return "redirect:/pets/petDetail?petId=" + petId;
    }
}
