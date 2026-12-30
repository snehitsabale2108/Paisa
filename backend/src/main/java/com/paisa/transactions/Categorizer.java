package com.paisa.transactions;

import com.paisa.categories.Category;
import com.paisa.categories.CategoryService;
import com.paisa.ml.MlClient;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import org.springframework.stereotype.Service;

/** Asks the ML service for categories and remembers every correction, so the same mistake is not repeated. */
@Service
public class Categorizer {

    private final MlClient ml;
    private final CategoryService categories;
    private final CategoryFeedbackRepository feedback;

    public Categorizer(MlClient ml, CategoryService categories, CategoryFeedbackRepository feedback) {
        this.ml = ml;
        this.categories = categories;
        this.feedback = feedback;
    }

    public record Suggestion(Long categoryId, String category, double confidence, String source) {
    }

    /** One suggestion per item, in the same order. Empty when the ML service is not running. */
    public Optional<List<Suggestion>> suggest(Long userId, List<MlClient.Item> items) {
        List<Category> visible = categories.visible(userId);
        return ml.categorize(items, corrections(userId)).map(g -> {
            List<Suggestion> out = new ArrayList<>();
            for (int i = 0; i < items.size(); i++) {
                MlClient.Guess guess = g.results().get(i);
                Long id = CategoryService.idOf(visible, guess.category(), items.get(i).type());
                out.add(new Suggestion(id, guess.category(), guess.confidence(), guess.source()));
            }
            return out;
        });
    }

    public Optional<Suggestion> suggestOne(Long userId, String text, String type) {
        if (text == null || text.isBlank()) {
            return Optional.empty();
        }
        return suggest(userId, List.of(new MlClient.Item(text, type))).map(List::getFirst);
    }

    public void learn(Long userId, Long transactionId, String text, Long predictedId, Long correctedId) {
        if (text == null || text.isBlank() || correctedId == null || correctedId.equals(predictedId)) {
            return;
        }
        CategoryFeedback f = new CategoryFeedback();
        f.setUserId(userId);
        f.setTransactionId(transactionId);
        f.setText(text);
        f.setPredictedId(predictedId);
        f.setCorrectedId(correctedId);
        feedback.save(f);
    }

    private List<MlClient.Correction> corrections(Long userId) {
        Map<Long, Category> byId = categories.byId(userId);
        List<MlClient.Correction> out = new ArrayList<>();
        for (CategoryFeedback f : feedback.findTop300ByUserIdOrderByIdDesc(userId)) {
            Category c = byId.get(f.getCorrectedId());
            if (c != null) {
                out.add(new MlClient.Correction(f.getText(), c.getName()));
            }
        }
        Collections.reverse(out); // newest last, because the newest correction wins
        return out;
    }
}
