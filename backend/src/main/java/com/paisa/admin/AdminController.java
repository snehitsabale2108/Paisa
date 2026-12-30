package com.paisa.admin;

import com.fasterxml.jackson.databind.JsonNode;
import com.paisa.categories.Category;
import com.paisa.categories.CategoryInput;
import com.paisa.categories.CategoryRepository;
import com.paisa.categories.CategoryService;
import com.paisa.common.ApiException;
import com.paisa.common.AuditLog;
import com.paisa.common.AuditLogRepository;
import com.paisa.common.AuditService;
import com.paisa.common.CurrentUser;
import com.paisa.ml.MlClient;
import com.paisa.transactions.CategoryFeedback;
import com.paisa.transactions.CategoryFeedbackRepository;
import com.paisa.transactions.TransactionRepository;
import com.paisa.user.UserRepository;
import jakarta.validation.Valid;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** Shows counts and model health only. An admin can never open anybody's transactions. */
@RestController
@RequestMapping("/api/admin")
public class AdminController {

    private final UserRepository users;
    private final TransactionRepository transactions;
    private final CategoryRepository categories;
    private final CategoryFeedbackRepository feedback;
    private final AuditLogRepository logs;
    private final AuditService audit;
    private final MlClient ml;

    public AdminController(UserRepository users, TransactionRepository transactions, CategoryRepository categories,
                           CategoryFeedbackRepository feedback, AuditLogRepository logs, AuditService audit, MlClient ml) {
        this.users = users;
        this.transactions = transactions;
        this.categories = categories;
        this.feedback = feedback;
        this.logs = logs;
        this.audit = audit;
        this.ml = ml;
    }

    public record Overview(long users, long transactions, long corrections, boolean mlOnline, JsonNode model, List<AuditLog> activity) {
    }

    @GetMapping("/overview")
    public Overview overview() {
        JsonNode model = ml.metrics().orElse(null);
        return new Overview(users.count(), transactions.count(), feedback.count(), model != null, model, logs.findTop50ByOrderByIdDesc());
    }

    @GetMapping("/categories")
    public List<Category> defaults() {
        return categories.findByUserIdIsNullOrderByTypeAscNameAsc();
    }

    @PostMapping("/categories")
    public Category add(@Valid @RequestBody CategoryInput in) {
        if (CategoryService.idOf(defaults(), in.name().trim(), in.type()) != null) {
            throw new ApiException(409, "This category already exists.");
        }
        Category c = new Category();
        in.copyTo(c);
        return categories.save(c);
    }

    /** Only the look can change. The names of built-in categories are the labels the model was trained on. */
    @PutMapping("/categories/{id}")
    public Category restyle(@PathVariable Long id, @Valid @RequestBody CategoryInput in) {
        Category c = categories.findById(id).filter(x -> x.getUserId() == null).orElseThrow(() -> ApiException.notFound("The category"));
        c.setIcon(in.icon());
        c.setColor(in.color());
        return categories.save(c);
    }

    /** Trains the categorizer again with the corrections people made to built-in categories. */
    @PostMapping("/retrain")
    public JsonNode retrain() {
        Map<Long, String> names = new HashMap<>();
        defaults().forEach(c -> names.put(c.getId(), c.getName()));
        List<MlClient.Correction> list = new ArrayList<>();
        for (CategoryFeedback f : feedback.findTop2000ByOrderByIdDesc()) {
            String name = names.get(f.getCorrectedId());
            if (name != null) {
                list.add(new MlClient.Correction(f.getText(), name));
            }
        }
        Collections.reverse(list);
        JsonNode result = ml.retrain(list);
        audit.record(CurrentUser.id(), "MODEL_RETRAINED");
        return result;
    }
}
