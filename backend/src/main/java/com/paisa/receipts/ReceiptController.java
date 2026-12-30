package com.paisa.receipts;

import com.paisa.categories.CategoryService;
import com.paisa.common.ApiException;
import com.paisa.common.CurrentUser;
import com.paisa.common.Dates;
import com.paisa.common.RateLimiter;
import com.paisa.ml.MlClient;
import java.io.IOException;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import org.springframework.http.CacheControl;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

@RestController
@RequestMapping("/api/receipts")
public class ReceiptController {

    private final FileStorage files;
    private final MlClient ml;
    private final CategoryService categories;
    private final RateLimiter limiter;

    public ReceiptController(FileStorage files, MlClient ml, CategoryService categories, RateLimiter limiter) {
        this.files = files;
        this.ml = ml;
        this.categories = categories;
        this.limiter = limiter;
    }

    /** What was read from the photo. The person checks it before anything is saved as a transaction. */
    public record Reading(String receiptFile, BigDecimal amount, LocalDate date, String merchant, Long categoryId) {
    }

    @PostMapping
    public Reading scan(@RequestParam("file") MultipartFile file) throws IOException {
        Long userId = CurrentUser.id();
        limiter.check("receipt:" + userId, 30, 10);
        byte[] data = file.getBytes();
        String type = FileStorage.imageType(data);
        if (type == null) {
            throw ApiException.badRequest("Use a JPG, PNG or WebP photo.");
        }
        MlClient.Receipt r = ml.receipt("receipt." + type, data);
        String name = files.save(userId, data, type);
        LocalDate date = r.date() == null ? null : LocalDate.parse(r.date());
        if (date != null && date.isAfter(Dates.today())) {
            date = null; // the camera misread it
        }
        return new Reading(name, r.amount() == null ? null : BigDecimal.valueOf(r.amount()).setScale(2, RoundingMode.HALF_UP), date,
                r.merchant(), CategoryService.idOf(categories.visible(userId), r.category(), "EXPENSE"));
    }

    /** The folder is chosen by the logged-in user's id, so nobody can open another person's receipt. */
    @GetMapping("/{name}")
    public ResponseEntity<byte[]> image(@PathVariable String name) {
        byte[] data = files.read(CurrentUser.id(), name);
        String type = name.endsWith("png") ? "image/png" : name.endsWith("webp") ? "image/webp" : "image/jpeg";
        return ResponseEntity.ok().contentType(MediaType.parseMediaType(type)).cacheControl(CacheControl.noStore()).body(data);
    }
}
