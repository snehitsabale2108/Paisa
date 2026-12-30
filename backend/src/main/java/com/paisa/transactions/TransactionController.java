package com.paisa.transactions;

import com.paisa.accounts.AccountService;
import com.paisa.categories.Category;
import com.paisa.categories.CategoryService;
import com.paisa.common.CurrentUser;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/transactions")
public class TransactionController {

    private final TransactionService service;
    private final CategoryService categories;
    private final AccountService accounts;

    public TransactionController(TransactionService service, CategoryService categories, AccountService accounts) {
        this.service = service;
        this.categories = categories;
        this.accounts = accounts;
    }

    public record SuggestInput(@NotBlank(message = "Enter where the money went.") String text, String type) {
    }

    @GetMapping
    public TransactionService.TransactionPage list(@RequestParam(required = false) String q,
                                                   @RequestParam(required = false) String type,
                                                   @RequestParam(required = false) Long accountId,
                                                   @RequestParam(required = false) Long categoryId,
                                                   @RequestParam(required = false) LocalDate from,
                                                   @RequestParam(required = false) LocalDate to,
                                                   @RequestParam(defaultValue = "0") int page,
                                                   @RequestParam(defaultValue = "30") int size) {
        return service.search(CurrentUser.id(), new TransactionService.Filter(q, type, accountId, categoryId, from, to),
                Math.max(0, page), Math.min(Math.max(1, size), 200));
    }

    @PostMapping
    public Transaction create(@Valid @RequestBody TransactionInput in) {
        return service.create(CurrentUser.id(), in, in.receiptFile() == null ? "MANUAL" : "RECEIPT");
    }

    @PutMapping("/{id}")
    public Transaction update(@PathVariable Long id, @Valid @RequestBody TransactionInput in) {
        return service.update(CurrentUser.id(), id, in);
    }

    @DeleteMapping("/{id}")
    public Map<String, String> delete(@PathVariable Long id) {
        service.delete(CurrentUser.id(), id);
        return Map.of("message", "Transaction deleted.");
    }

    /** Suggests a category while the person is typing. An empty answer means the ML service is off. */
    @PostMapping("/suggest")
    public Map<String, Object> suggest(@Valid @RequestBody SuggestInput in) {
        String type = "INCOME".equals(in.type()) ? "INCOME" : "EXPENSE";
        Map<String, Object> out = new HashMap<>();
        service.suggest(CurrentUser.id(), in.text(), type).ifPresent(s -> {
            out.put("categoryId", s.categoryId());
            out.put("confidence", s.confidence());
            out.put("source", s.source());
        });
        return out;
    }

    @PostMapping("/categorize-pending")
    public Map<String, Object> categorizePending() {
        return Map.of("changed", service.categorizePending(CurrentUser.id()));
    }

    @GetMapping("/export")
    public ResponseEntity<byte[]> export(@RequestParam(required = false) String q,
                                         @RequestParam(required = false) String type,
                                         @RequestParam(required = false) Long accountId,
                                         @RequestParam(required = false) Long categoryId,
                                         @RequestParam(required = false) LocalDate from,
                                         @RequestParam(required = false) LocalDate to) {
        Long userId = CurrentUser.id();
        Map<Long, Category> names = categories.byId(userId);
        Map<Long, String> accountNames = new HashMap<>();
        accounts.list(userId).forEach(a -> accountNames.put(a.id(), a.name()));
        List<Transaction> rows = service.export(userId, new TransactionService.Filter(q, type, accountId, categoryId, from, to));
        StringBuilder csv = new StringBuilder("\uFEFFDate,Type,Merchant,Category,Account,Amount,Note,Tags\n");
        for (Transaction t : rows) {
            Category c = names.get(t.getCategoryId());
            csv.append(t.getTxnDate()).append(',').append(t.getType()).append(',').append(cell(t.getMerchant())).append(',')
                    .append(cell(c == null ? "" : c.getName())).append(',').append(cell(accountNames.get(t.getAccountId())))
                    .append(',').append(t.getAmount()).append(',').append(cell(t.getNote())).append(',').append(cell(t.getTags()))
                    .append('\n');
        }
        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=\"paisa-transactions.csv\"")
                .contentType(MediaType.parseMediaType("text/csv;charset=UTF-8"))
                .body(csv.toString().getBytes(StandardCharsets.UTF_8));
    }

    /** Quotes a value, and stops Excel from running text that looks like a formula. */
    static String cell(String value) {
        if (value == null || value.isEmpty()) {
            return "";
        }
        String safe = "=+-@".indexOf(value.charAt(0)) >= 0 ? "'" + value : value;
        return "\"" + safe.replace("\"", "\"\"") + "\"";
    }
}
