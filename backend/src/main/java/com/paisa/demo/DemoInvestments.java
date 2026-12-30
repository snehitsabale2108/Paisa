package com.paisa.demo;

import com.paisa.auth.AuthService;
import com.paisa.common.Dates;
import com.paisa.investments.Investment;
import com.paisa.investments.InvestmentMath;
import com.paisa.investments.InvestmentRepository;
import com.paisa.user.UserRepository;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.YearMonth;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Component;

/** Gives the demo account a few made-up investments. Runs after DemoSeeder. */
@Component
public class DemoInvestments {

    private final UserRepository users;
    private final InvestmentRepository investments;

    public DemoInvestments(UserRepository users, InvestmentRepository investments) {
        this.users = users;
        this.investments = investments;
    }

    @EventListener(ApplicationReadyEvent.class)
    public void addSamples() {
        users.findByEmail(AuthService.DEMO_EMAIL).map(u -> u.getId())
                .filter(id -> investments.findByUserIdOrderByCurrentValueDesc(id).isEmpty()).ifPresent(id -> {
                    add(id, "Index fund (sample)", "MUTUAL_FUND", 48000, 55340, 2000);
                    add(id, "PPF account", "PF", 60000, 66850, null);
                    add(id, "Bank FD, 1 year", "FD", 40000, 42100, null);
                    add(id, "Gold savings (sample)", "GOLD", 15000, 18420, 500);
                    add(id, "Company shares (sample)", "STOCK", 22000, 20150, null);
                });
    }

    private void add(Long userId, String name, String type, int invested, int value, Integer sip) {
        Investment i = new Investment();
        i.setUserId(userId);
        i.setName(name);
        i.setType(type);
        i.setInvestedAmount(BigDecimal.valueOf(invested));
        i.setCurrentValue(BigDecimal.valueOf(value));
        i.setValueDate(Dates.today());
        if (sip != null) {
            LocalDate next = InvestmentMath.sipDate(YearMonth.from(Dates.today()).plusMonths(1), 5);
            i.setSipAmount(BigDecimal.valueOf(sip));
            i.setSipDay(5);
            i.setSipNext(next);
        }
        investments.save(i);
    }
}
