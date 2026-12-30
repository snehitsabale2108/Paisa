package com.paisa.accounts;

import com.paisa.common.ApiException;
import com.paisa.common.Money;
import com.paisa.transactions.TransactionRepository;
import java.math.BigDecimal;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import org.springframework.stereotype.Service;

@Service
public class AccountService {

    private final AccountRepository accounts;
    private final TransactionRepository transactions;

    public AccountService(AccountRepository accounts, TransactionRepository transactions) {
        this.accounts = accounts;
        this.transactions = transactions;
    }

    /** For a credit card the balance is negative while money is owed. */
    public record AccountView(Long id, String type, String name, BigDecimal openingBalance, BigDecimal balance, long transactions) {
    }

    public List<AccountView> list(Long userId) {
        Map<Long, BigDecimal> change = new HashMap<>();
        Map<Long, Long> counts = new HashMap<>();
        for (TransactionRepository.AccountChange c : transactions.accountChanges(userId)) {
            change.merge(c.getAccountId(), Money.nz(c.getTotal()), BigDecimal::add);
            counts.merge(c.getAccountId(), c.getEntries(), Long::sum);
        }
        for (TransactionRepository.AccountChange c : transactions.transfersIn(userId)) {
            change.merge(c.getAccountId(), Money.nz(c.getTotal()), BigDecimal::add);
            counts.merge(c.getAccountId(), c.getEntries(), Long::sum);
        }
        return accounts.findByUserIdOrderByIdAsc(userId).stream()
                .map(a -> new AccountView(a.getId(), a.getType(), a.getName(), a.getOpeningBalance(),
                        a.getOpeningBalance().add(change.getOrDefault(a.getId(), BigDecimal.ZERO)),
                        counts.getOrDefault(a.getId(), 0L)))
                .toList();
    }

    /** Money that can be spent now: bank, cash and UPI wallets, not credit cards. */
    public BigDecimal available(Long userId) {
        return list(userId).stream().filter(a -> !"CREDIT_CARD".equals(a.type())).map(AccountView::balance)
                .reduce(BigDecimal.ZERO, BigDecimal::add);
    }

    public Account owned(Long id, Long userId) {
        if (id == null) {
            throw ApiException.badRequest("Choose an account.");
        }
        return accounts.findByIdAndUserId(id, userId).orElseThrow(() -> ApiException.notFound("The account"));
    }
}
