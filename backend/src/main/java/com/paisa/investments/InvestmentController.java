package com.paisa.investments;

import com.paisa.accounts.AccountService;
import com.paisa.common.ApiException;
import com.paisa.common.CurrentUser;
import com.paisa.common.Dates;
import jakarta.validation.Valid;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.Map;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/investments")
public class InvestmentController {

    private final InvestmentRepository investments;
    private final InvestmentService service;
    private final AccountService accounts;

    public InvestmentController(InvestmentRepository investments, InvestmentService service, AccountService accounts) {
        this.investments = investments;
        this.service = service;
        this.accounts = accounts;
    }

    public record InvestmentInput(
            @NotBlank(message = "Give the investment a name.") @Size(max = 80, message = "Use a shorter name.") String name,
            @NotNull(message = "Choose the kind.")
            @Pattern(regexp = "MUTUAL_FUND|STOCK|FD|PF|NPS|GOLD|OTHER", message = "Choose the kind.") String type,
            @NotNull(message = "Enter an amount.") @DecimalMin(value = "0", message = "This amount is not right.")
            @Digits(integer = 10, fraction = 2, message = "This amount is not right.") BigDecimal invested,
            @NotNull(message = "Enter an amount.") @DecimalMin(value = "0", message = "This amount is not right.")
            @Digits(integer = 10, fraction = 2, message = "This amount is not right.") BigDecimal value,
            @DecimalMin(value = "1", message = "This amount is not right.")
            @Digits(integer = 10, fraction = 2, message = "This amount is not right.") BigDecimal sipAmount,
            LocalDate sipNext, Long accountId) {
    }

    public record MoveInput(
            @NotNull(message = "Enter an amount.")
            @Digits(integer = 10, fraction = 2, message = "This amount is not right.") BigDecimal amount,
            Long accountId, @NotNull(message = "Choose a date.") LocalDate date) {
    }

    @GetMapping
    public InvestmentService.Overview list() {
        return service.overview(CurrentUser.id());
    }

    @PostMapping
    public InvestmentService.Holding create(@Valid @RequestBody InvestmentInput in) {
        Investment i = new Investment();
        i.setUserId(CurrentUser.id());
        return save(i, in);
    }

    @PutMapping("/{id}")
    public InvestmentService.Holding update(@PathVariable Long id, @Valid @RequestBody InvestmentInput in) {
        return save(service.owned(CurrentUser.id(), id), in);
    }

    /** Payments already made stay in the transaction list, because that money really left the account. */
    @DeleteMapping("/{id}")
    public Map<String, String> delete(@PathVariable Long id) {
        investments.deleteById(service.owned(CurrentUser.id(), id).getId());
        return Map.of("message", "Investment deleted.");
    }

    /** A positive amount adds money, a negative one takes it out. */
    @PostMapping("/{id}/move")
    public InvestmentService.Holding move(@PathVariable Long id, @Valid @RequestBody MoveInput in) {
        return service.move(CurrentUser.id(), id, in.amount(), in.accountId(), in.date(), "INVEST");
    }

    @PostMapping("/{id}/sip")
    public InvestmentService.Holding paySip(@PathVariable Long id) {
        return service.paySip(CurrentUser.id(), id);
    }

    @DeleteMapping("/moves/{transactionId}")
    public Map<String, String> undo(@PathVariable Long transactionId) {
        service.undo(CurrentUser.id(), transactionId);
        return Map.of("message", "Undone.");
    }

    private InvestmentService.Holding save(Investment i, InvestmentInput in) {
        if ((in.sipAmount() == null) != (in.sipNext() == null)) {
            throw ApiException.badRequest("For a SIP, fill in both the amount and the next date.");
        }
        if (in.accountId() != null) {
            accounts.owned(in.accountId(), i.getUserId());
        }
        if (i.getCurrentValue() == null || i.getCurrentValue().compareTo(in.value()) != 0) {
            i.setValueDate(Dates.today());
        }
        if (in.sipNext() == null) {
            i.setSipDay(null);
        } else if (!in.sipNext().equals(i.getSipNext())) {
            i.setSipDay(in.sipNext().getDayOfMonth());
        }
        i.setName(in.name().trim());
        i.setType(in.type());
        i.setInvestedAmount(in.invested());
        i.setCurrentValue(in.value());
        i.setSipAmount(in.sipAmount());
        i.setSipNext(in.sipNext());
        i.setAccountId(in.accountId());
        return InvestmentService.view(investments.save(i));
    }
}
