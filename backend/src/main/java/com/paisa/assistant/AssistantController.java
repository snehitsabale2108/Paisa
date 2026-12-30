package com.paisa.assistant;

import com.paisa.common.CurrentUser;
import com.paisa.common.RateLimiter;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/assistant")
public class AssistantController {

    private final AssistantService service;
    private final RateLimiter limiter;

    public AssistantController(AssistantService service, RateLimiter limiter) {
        this.service = service;
        this.limiter = limiter;
    }

    public record ChatInput(@NotBlank(message = "Type a question.") @Size(max = 300, message = "Ask a shorter question.") String message) {
    }

    @PostMapping("/chat")
    public AssistantService.Answer chat(@Valid @RequestBody ChatInput in) {
        Long userId = CurrentUser.id();
        limiter.check("chat:" + userId, 40, 10);
        return service.answer(userId, in.message());
    }
}
