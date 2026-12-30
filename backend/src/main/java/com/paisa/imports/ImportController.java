package com.paisa.imports;

import com.paisa.common.ApiException;
import com.paisa.common.CurrentUser;
import com.paisa.common.RateLimiter;
import jakarta.validation.Valid;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import java.io.IOException;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

/** Two steps: read the statement and show it, then save only the rows the person keeps. */
@RestController
@RequestMapping("/api/imports")
public class ImportController {

    private final ImportService service;
    private final RateLimiter limiter;

    public ImportController(ImportService service, RateLimiter limiter) {
        this.service = service;
        this.limiter = limiter;
    }

    public record RowInput(
            @NotNull(message = "A row has no date.") LocalDate date,
            @NotNull @Pattern(regexp = "INCOME|EXPENSE", message = "A row has no type.") String type,
            @NotNull @DecimalMin(value = "0.01", message = "A row has no amount.")
            @Digits(integer = 10, fraction = 2, message = "An amount is not right.") BigDecimal amount,
            @Size(max = 80, message = "A name is too long.") String merchant,
            @Size(max = 250, message = "A note is too long.") String note,
            Long categoryId, Long suggestedCategoryId) {
    }

    public record SaveInput(@NotNull(message = "Choose an account.") Long accountId,
                            @NotEmpty(message = "Choose at least one row.") @Size(max = 5000, message = "Import fewer rows at a time.")
                            List<@Valid RowInput> rows) {
    }

    @PostMapping("/statement")
    public List<ImportService.PreviewRow> read(@RequestParam("file") MultipartFile file,
                                               @RequestParam("accountId") Long accountId,
                                               @RequestParam(value = "password", required = false) String password) throws IOException {
        Long userId = CurrentUser.id();
        limiter.check("import:" + userId, 20, 10);
        String name = file.getOriginalFilename() == null ? "" : file.getOriginalFilename().toLowerCase(Locale.ROOT);
        if (!name.matches(".*\\.(csv|txt|xls|xlsx|pdf)")) {
            throw ApiException.badRequest("Use a CSV, Excel or PDF statement.");
        }
        return service.preview(userId, accountId, name, file.getBytes(), password);
    }

    @PostMapping("/save")
    public Map<String, Object> save(@Valid @RequestBody SaveInput in) {
        Long userId = CurrentUser.id();
        int saved = service.save(userId, in);
        service.afterImport(userId);
        return Map.of("saved", saved);
    }
}
