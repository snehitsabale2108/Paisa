package com.paisa.accounts;

import com.paisa.common.ApiException;
import com.paisa.common.CurrentUser;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import java.math.BigDecimal;
import java.util.List;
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
@RequestMapping("/api/accounts")
public class AccountController {

    private final AccountRepository accounts;
    private final AccountService service;

    public AccountController(AccountRepository accounts, AccountService service) {
        this.accounts = accounts;
        this.service = service;
    }

    public record AccountInput(
            @NotBlank(message = "Give the account a name.") @Size(max = 60, message = "Use a shorter name.") String name,
            @NotNull(message = "Choose the account type.")
            @Pattern(regexp = "BANK|CASH|UPI|CREDIT_CARD", message = "Choose the account type.") String type,
            @NotNull(message = "Enter the balance.")
            @Digits(integer = 10, fraction = 2, message = "This amount is not right.") BigDecimal openingBalance) {
    }

    @GetMapping
    public List<AccountService.AccountView> list() {
        return service.list(CurrentUser.id());
    }

    @PostMapping
    public Account create(@Valid @RequestBody AccountInput in) {
        Account a = new Account();
        a.setUserId(CurrentUser.id());
        return save(a, in);
    }

    @PutMapping("/{id}")
    public Account update(@PathVariable Long id, @Valid @RequestBody AccountInput in) {
        return save(service.owned(id, CurrentUser.id()), in);
    }

    @DeleteMapping("/{id}")
    public Map<String, String> delete(@PathVariable Long id) {
        Account a = service.owned(id, CurrentUser.id());
        if (accounts.countByUserId(a.getUserId()) == 1) {
            throw ApiException.badRequest("Keep at least one account.");
        }
        accounts.deleteById(a.getId());
        return Map.of("message", "Account deleted.");
    }

    private Account save(Account a, AccountInput in) {
        a.setName(in.name().trim());
        a.setType(in.type());
        a.setOpeningBalance(in.openingBalance());
        return accounts.save(a);
    }
}
