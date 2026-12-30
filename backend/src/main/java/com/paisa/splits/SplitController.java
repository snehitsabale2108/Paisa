package com.paisa.splits;

import com.paisa.common.ApiException;
import com.paisa.common.CurrentUser;
import jakarta.validation.Valid;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.stream.Collectors;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/splits")
public class SplitController {

    private static final String THEY_OWE = "THEY_OWE";
    private static final String I_OWE = "I_OWE";

    private final SplitExpenseRepository splits;
    private final SplitShareRepository shares;

    public SplitController(SplitExpenseRepository splits, SplitShareRepository shares) {
        this.splits = splits;
        this.shares = shares;
    }

    /** paidBy is empty when the person paid, otherwise the friend's name. Everyone, the person included, pays the same. */
    public record SplitInput(
            @NotBlank(message = "What was it for?") @Size(max = 80, message = "Use a shorter name.") String title,
            @NotNull(message = "Enter an amount.") @DecimalMin(value = "0.01", message = "Enter an amount above zero.")
            @Digits(integer = 10, fraction = 2, message = "This amount is not right.") BigDecimal amount,
            @NotNull(message = "Choose a date.") LocalDate date,
            String paidBy,
            @NotEmpty(message = "Add at least one friend.") @Size(max = 30, message = "Add fewer friends.")
            List<@NotBlank(message = "A name is empty.") @Size(max = 40, message = "A name is too long.") String> friends) {
    }

    public record SettleInput(@NotBlank(message = "Choose a friend.") String person) {
    }

    /** A positive net means the friend owes the person. */
    public record Friend(String person, BigDecimal net) {
    }

    public record SplitView(Long id, String title, BigDecimal amount, String paidBy, LocalDate date, List<SplitShare> shares) {
    }

    public record Overview(List<Friend> friends, List<SplitView> splits) {
    }

    @GetMapping
    public Overview list() {
        Long userId = CurrentUser.id();
        List<SplitShare> all = shares.findByUserId(userId);
        Map<String, BigDecimal> net = new TreeMap<>();
        for (SplitShare s : all) {
            BigDecimal value = s.getSettledAt() != null ? BigDecimal.ZERO : THEY_OWE.equals(s.getDirection()) ? s.getAmount() : s.getAmount().negate();
            net.merge(s.getPerson(), value, BigDecimal::add);
        }
        Map<Long, List<SplitShare>> bySplit = all.stream().collect(Collectors.groupingBy(SplitShare::getSplitId));
        List<Friend> friends = net.entrySet().stream().map(e -> new Friend(e.getKey(), e.getValue()))
                .sorted(Comparator.comparing((Friend f) -> f.net().abs()).reversed()).toList();
        return new Overview(friends, splits.findByUserIdOrderBySplitDateDescIdDesc(userId).stream()
                .map(s -> new SplitView(s.getId(), s.getTitle(), s.getAmount(), s.getPaidBy(), s.getSplitDate(),
                        bySplit.getOrDefault(s.getId(), List.of()))).toList());
    }

    @PostMapping
    @Transactional
    public Map<String, Object> create(@Valid @RequestBody SplitInput in) {
        Long userId = CurrentUser.id();
        List<String> friends = in.friends().stream().map(String::trim).distinct().toList();
        String payer = in.paidBy() == null || in.paidBy().isBlank() ? null : in.paidBy().trim();
        if (payer != null && !friends.contains(payer)) {
            throw ApiException.badRequest("The person who paid must be one of the friends.");
        }
        SplitExpense s = new SplitExpense();
        s.setUserId(userId);
        s.setTitle(in.title().trim());
        s.setAmount(in.amount());
        s.setPaidBy(payer);
        s.setSplitDate(in.date());
        Long splitId = splits.save(s).getId();

        List<BigDecimal> parts = SplitMath.equal(in.amount(), friends.size() + 1); // the first part belongs to the person
        List<SplitShare> rows = new ArrayList<>();
        if (payer == null) {
            for (int i = 0; i < friends.size(); i++) {
                rows.add(share(userId, splitId, friends.get(i), parts.get(i + 1), THEY_OWE));
            }
        } else {
            rows.add(share(userId, splitId, payer, parts.getFirst(), I_OWE));
        }
        shares.saveAll(rows);
        return Map.of("id", splitId);
    }

    @PostMapping("/settle")
    @Transactional
    public Map<String, String> settle(@Valid @RequestBody SettleInput in) {
        List<SplitShare> open = shares.findByUserIdAndPersonAndSettledAtIsNull(CurrentUser.id(), in.person());
        open.forEach(s -> s.setSettledAt(LocalDateTime.now()));
        shares.saveAll(open);
        return Map.of("message", "Settled with " + in.person() + ".");
    }

    @DeleteMapping("/{id}")
    public Map<String, String> delete(@PathVariable Long id) {
        SplitExpense s = splits.findByIdAndUserId(id, CurrentUser.id()).orElseThrow(() -> ApiException.notFound("The split"));
        splits.deleteById(s.getId());
        return Map.of("message", "Split deleted.");
    }

    private static SplitShare share(Long userId, Long splitId, String person, BigDecimal amount, String direction) {
        SplitShare s = new SplitShare();
        s.setUserId(userId);
        s.setSplitId(splitId);
        s.setPerson(person);
        s.setAmount(amount);
        s.setDirection(direction);
        return s;
    }
}
