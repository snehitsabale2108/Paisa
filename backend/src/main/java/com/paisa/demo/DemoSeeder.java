package com.paisa.demo;

import com.paisa.accounts.Account;
import com.paisa.accounts.AccountRepository;
import com.paisa.auth.AuthService;
import com.paisa.bills.BillService;
import com.paisa.budgets.BudgetService;
import com.paisa.categories.CategoryRepository;
import com.paisa.categories.CategoryService;
import com.paisa.common.Dates;
import com.paisa.config.PaisaProperties;
import com.paisa.debts.Debt;
import com.paisa.debts.DebtRepository;
import com.paisa.goals.Goal;
import com.paisa.goals.GoalRepository;
import com.paisa.insights.AnomalyService;
import com.paisa.splits.SplitExpense;
import com.paisa.splits.SplitExpenseRepository;
import com.paisa.splits.SplitShare;
import com.paisa.splits.SplitShareRepository;
import com.paisa.transactions.Transaction;
import com.paisa.transactions.TransactionRepository;
import com.paisa.user.User;
import com.paisa.user.UserRepository;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.YearMonth;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.stereotype.Component;

/** Fills a demo account with a year of made-up transactions, so the app can be shown without typing anything. */
@Component
public class DemoSeeder implements ApplicationRunner {

    private static final Logger log = LoggerFactory.getLogger(DemoSeeder.class);

    private final PaisaProperties props;
    private final UserRepository users;
    private final AccountRepository accounts;
    private final CategoryRepository categories;
    private final TransactionRepository transactions;
    private final GoalRepository goals;
    private final DebtRepository debts;
    private final SplitExpenseRepository splits;
    private final SplitShareRepository shares;
    private final BudgetService budgets;
    private final BillService bills;
    private final AnomalyService anomalies;

    public DemoSeeder(PaisaProperties props, UserRepository users, AccountRepository accounts, CategoryRepository categories,
                      TransactionRepository transactions, GoalRepository goals, DebtRepository debts, SplitExpenseRepository splits,
                      SplitShareRepository shares, BudgetService budgets, BillService bills, AnomalyService anomalies) {
        this.props = props;
        this.users = users;
        this.accounts = accounts;
        this.categories = categories;
        this.transactions = transactions;
        this.goals = goals;
        this.debts = debts;
        this.splits = splits;
        this.shares = shares;
        this.budgets = budgets;
        this.bills = bills;
        this.anomalies = anomalies;
    }

    @Override
    public void run(ApplicationArguments args) {
        if (!props.demo()) {
            return;
        }
        User old = users.findByEmail(AuthService.DEMO_EMAIL).orElse(null);
        if (old != null) {
            LocalDate last = transactions.findFirstByUserIdOrderByTxnDateDesc(old.getId()).map(Transaction::getTxnDate).orElse(LocalDate.MIN);
            if (last.isAfter(Dates.today().minusDays(10))) {
                return;
            }
            users.deleteById(old.getId()); // the sample data has become old, so make it fresh
        }
        seed();
        log.info("The demo account is ready");
    }

    private void seed() {
        User u = new User();
        u.setName("Aarohi Deshmukh");
        u.setEmail(AuthService.DEMO_EMAIL);
        u.setEmailReminders(false);
        Long userId = users.save(u).getId();
        Long bank = account(userId, "HDFC Savings", "BANK", 48500);
        Long upi = account(userId, "PhonePe Wallet", "UPI", 6000);
        Long cash = account(userId, "Cash", "CASH", 4500);
        Long card = account(userId, "ICICI Credit Card", "CREDIT_CARD", 0);
        Map<String, Long> cat = new HashMap<>();
        categories.findByUserIdIsNullOrderByTypeAscNameAsc().forEach(c -> cat.put(c.getName(), c.getId()));

        LocalDate today = Dates.today();
        YearMonth thisMonth = YearMonth.from(today);
        Random r = new Random(42);
        List<Transaction> all = new ArrayList<>();
        String[][] food = {{"Swiggy", "260"}, {"Zomato", "310"}, {"Vaishali Restaurant", "420"}, {"Chai Point", "90"}, {"Goodluck Cafe", "180"}};
        String[][] grocery = {{"DMart", "1250"}, {"Blinkit", "430"}, {"Chitale Dairy", "210"}, {"Shree Kirana Store", "560"}};
        String[][] ride = {{"Uber", "210"}, {"Pune Metro", "60"}, {"Rapido", "85"}, {"Ola Cabs", "190"}};
        String[][] shop = {{"Amazon", "1150"}, {"Myntra", "1400"}, {"Zudio", "890"}, {"Flipkart", "1300"}};
        String[][] fun = {{"BookMyShow", "480"}, {"PVR Cinemas", "560"}};
        String[][] care = {{"Apollo Pharmacy", "340"}, {"Tata 1mg", "420"}};
        for (int back = 12; back >= 0; back--) {
            YearMonth m = thisMonth.minusMonths(back);
            double season = m.getMonthValue() == 10 || m.getMonthValue() == 11 ? 1.35 : 1;
            all.add(txn(userId, bank, cat.get("Salary"), "INCOME", "Persistent Systems Salary", back > 6 ? 56000 : 61000, m.atDay(1)));
            if (m.getMonthValue() % 3 == 0) {
                all.add(txn(userId, bank, cat.get("Freelance"), "INCOME", "Logo Design Client", 6000 + r.nextInt(5) * 1000, m.atDay(14)));
                all.add(txn(userId, bank, cat.get("Interest"), "INCOME", "Savings Interest", 280 + r.nextInt(60), m.atDay(28)));
            }
            all.add(txn(userId, bank, cat.get("Rent"), "EXPENSE", "Flat Rent", 17500, m.atDay(3)));
            all.add(txn(userId, bank, cat.get("Loan & EMI"), "EXPENSE", "Scooter Loan EMI", 3200, m.atDay(7)));
            all.add(txn(userId, bank, cat.get("Loan & EMI"), "EXPENSE", "SBI Education Loan", 4500, m.atDay(10)));
            if (m.getMonthValue() == 5 || m.getMonthValue() == 10) {
                all.add(txn(userId, card, cat.get("Travel"), "EXPENSE", "MakeMyTrip", 8600 + r.nextInt(900), m.atDay(9)));
            }
            all.add(txn(userId, bank, cat.get("Bills & Utilities"), "EXPENSE", "MSEDCL Electricity", 900 + r.nextInt(280), m.atDay(11)));
            all.add(txn(userId, upi, cat.get("Bills & Utilities"), "EXPENSE", "Airtel Postpaid", 599, m.atDay(15)));
            all.add(txn(userId, card, cat.get("Subscriptions"), "EXPENSE", "Netflix", back > 3 ? 499 : 649, m.atDay(18)));
            all.add(txn(userId, card, cat.get("Subscriptions"), "EXPENSE", "Spotify", 119, m.atDay(21)));
            all.add(txn(userId, upi, cat.get("Personal Care"), "EXPENSE", "Cult Fit Gym", 1200, m.atDay(5)));
            some(all, r, m, userId, upi, cat.get("Food & Dining"), food, 12, season);
            some(all, r, m, userId, upi, cat.get("Groceries"), grocery, 7, season);
            some(all, r, m, userId, upi, cat.get("Transport"), ride, 9, 1);
            some(all, r, m, userId, card, cat.get("Shopping"), shop, m.getMonthValue() == 10 ? 5 : 2, season);
            some(all, r, m, userId, card, cat.get("Entertainment"), fun, 2, 1);
            some(all, r, m, userId, cash, cat.get("Health"), care, 1, 1);
            some(all, r, m, userId, cash, cat.get("Fuel"), new String[][]{{"HPCL Petrol Pump", "500"}}, 2, 1);
            if (back > 0) {
                all.add(move(userId, bank, upi, 12500, m.atDay(2)));
                all.add(move(userId, bank, cash, 1600, m.atDay(4)));
                all.add(move(userId, bank, card, m.getMonthValue() == 5 || m.getMonthValue() == 10 ? 13500 : 4800, m.atDay(25)));
            }
        }
        all.removeIf(t -> t.getTxnDate().isAfter(today));
        Transaction big = txn(userId, card, cat.get("Food & Dining"), "EXPENSE", "Barbeque Nation", 4850, today.minusDays(6));
        all.add(big);
        Transaction twice = txn(userId, upi, cat.get("Groceries"), "EXPENSE", "BigBasket", 1184, today.minusDays(3));
        all.add(twice);
        transactions.saveAll(all);
        anomalies.checkDuplicate(transactions.save(txn(userId, upi, cat.get("Groceries"), "EXPENSE", "BigBasket", 1184, today.minusDays(3))));

        for (YearMonth m : List.of(thisMonth.minusMonths(1), thisMonth)) {
            budgets.save(userId, cat.get("Food & Dining"), m, BigDecimal.valueOf(5500));
            budgets.save(userId, cat.get("Groceries"), m, BigDecimal.valueOf(7000));
            budgets.save(userId, cat.get("Transport"), m, BigDecimal.valueOf(2000));
            budgets.save(userId, cat.get("Shopping"), m, BigDecimal.valueOf(4000));
            budgets.save(userId, cat.get("Entertainment"), m, BigDecimal.valueOf(1500));
        }
        for (String name : List.of("Food & Dining", "Groceries", "Transport", "Shopping", "Entertainment")) {
            budgets.checkAlert(userId, cat.get(name), today);
        }
        goal(userId, "Goa trip with friends", "plane", 30000, 24000, today.plusMonths(3));
        goal(userId, "New laptop", "laptop", 60000, 32500, today.plusMonths(9));
        goal(userId, "Emergency fund", "umbrella", 100000, 61000, today.plusMonths(14));
        debt(userId, "Scooter loan", 41000, "10.5", 3200);
        debt(userId, "Education loan", 185000, "8.4", 4500);
        split(userId, "Lonavala weekend stay", 7200, null, List.of("Rohan", "Sneha", "Kabir"), today.minusDays(12));
        split(userId, "Concert tickets", 3000, "Sneha", List.of("Sneha"), today.minusDays(20));
        bills.detect(userId);
        anomalies.scan(userId);
    }

    private static void some(List<Transaction> all, Random r, YearMonth m, Long userId, Long account, Long category, String[][] places, int times, double factor) {
        for (int i = 0; i < times; i++) {
            String[] p = places[r.nextInt(places.length)];
            double amount = Double.parseDouble(p[1]) * factor * (0.7 + r.nextDouble() * 0.6);
            all.add(txn(userId, account, category, "EXPENSE", p[0], Math.round(amount), m.atDay(1 + r.nextInt(m.lengthOfMonth()))));
        }
    }

    private Long account(Long userId, String name, String type, int opening) {
        Account a = new Account();
        a.setUserId(userId);
        a.setName(name);
        a.setType(type);
        a.setOpeningBalance(BigDecimal.valueOf(opening));
        return accounts.save(a).getId();
    }

    private static Transaction txn(Long userId, Long account, Long category, String type, String merchant, long amount, LocalDate date) {
        Transaction t = new Transaction();
        t.setUserId(userId);
        t.setAccountId(account);
        t.setCategoryId(category);
        t.setType(type);
        t.setMerchant(merchant);
        t.setAmount(BigDecimal.valueOf(amount));
        t.setTxnDate(date);
        t.setSource("DEMO");
        return t;
    }

    private static Transaction move(Long userId, Long from, Long to, long amount, LocalDate date) {
        Transaction t = txn(userId, from, null, "TRANSFER", null, amount, date);
        t.setToAccountId(to);
        return t;
    }

    private void goal(Long userId, String name, String icon, int target, int saved, LocalDate date) {
        Goal g = new Goal();
        g.setUserId(userId);
        g.setName(name);
        g.setIcon(icon);
        g.setTargetAmount(BigDecimal.valueOf(target));
        g.setSavedAmount(BigDecimal.valueOf(saved));
        g.setTargetDate(date);
        goals.save(g);
    }

    private void debt(Long userId, String name, int balance, String rate, int payment) {
        Debt d = new Debt();
        d.setUserId(userId);
        d.setName(name);
        d.setBalance(BigDecimal.valueOf(balance));
        d.setAnnualRate(new BigDecimal(rate));
        d.setMonthlyPayment(BigDecimal.valueOf(payment));
        debts.save(d);
    }

    private void split(Long userId, String title, int amount, String paidBy, List<String> friends, LocalDate date) {
        SplitExpense s = new SplitExpense();
        s.setUserId(userId);
        s.setTitle(title);
        s.setAmount(BigDecimal.valueOf(amount));
        s.setPaidBy(paidBy);
        s.setSplitDate(date);
        Long id = splits.save(s).getId();
        for (String f : friends) {
            SplitShare x = new SplitShare();
            x.setUserId(userId);
            x.setSplitId(id);
            x.setPerson(f);
            x.setAmount(BigDecimal.valueOf(amount / (friends.size() + 1)));
            x.setDirection(paidBy == null ? "THEY_OWE" : "I_OWE");
            shares.save(x);
        }
    }
}
