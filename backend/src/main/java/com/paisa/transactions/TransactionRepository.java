package com.paisa.transactions;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

/** Every query starts with the user id. Totals are added up by MySQL, never by an AI model. */
public interface TransactionRepository extends JpaRepository<Transaction, Long> {

    interface TypeTotal {
        String getType();

        BigDecimal getTotal();

        Long getEntries();
    }

    interface CategoryTotal {
        Long getCategoryId();

        BigDecimal getTotal();

        Long getEntries();
    }

    interface MonthTotal {
        String getMonthKey();

        String getType();

        BigDecimal getTotal();
    }

    interface CategoryMonthTotal {
        Long getCategoryId();

        String getMonthKey();

        BigDecimal getTotal();
    }

    interface MerchantTotal {
        String getMerchant();

        BigDecimal getTotal();

        Long getEntries();
    }

    interface AccountChange {
        Long getAccountId();

        BigDecimal getTotal();

        Long getEntries();
    }

    Optional<Transaction> findByIdAndUserId(Long id, Long userId);

    List<Transaction> findByUserIdOrderByTxnDateDescIdDesc(Long userId);

    List<Transaction> findByUserIdAndTxnDateBetweenOrderByTxnDateDescIdDesc(Long userId, LocalDate from, LocalDate to);

    List<Transaction> findByUserIdAndTypeAndTxnDateBetweenOrderByTxnDateDescIdDesc(Long userId, String type, LocalDate from, LocalDate to);

    List<Transaction> findTop5ByUserIdAndTypeAndTxnDateBetweenOrderByAmountDesc(Long userId, String type, LocalDate from, LocalDate to);

    List<Transaction> findByUserIdAndCategoryIdIsNullAndTypeNotOrderByIdDesc(Long userId, String type);

    Optional<Transaction> findFirstByUserIdOrderByTxnDateAsc(Long userId);

    Optional<Transaction> findFirstByUserIdOrderByTxnDateDesc(Long userId);

    Optional<Transaction> findFirstByReceiptFileAndUserId(String receiptFile, Long userId);

    List<Transaction> findTop8ByUserIdAndInvestmentIdIsNotNullOrderByTxnDateDescIdDesc(Long userId);

    long countByUserId(Long userId);

    @Query(nativeQuery = true, value = """
            SELECT t.* FROM transactions t
            WHERE t.user_id = :userId AND t.txn_date BETWEEN :from AND :to
              AND (:type = '' OR t.type = :type)
              AND (:accountId = 0 OR t.account_id = :accountId OR t.to_account_id = :accountId)
              AND (:categoryId = 0 OR t.category_id = :categoryId OR (:categoryId = -1 AND t.category_id IS NULL AND t.type <> 'TRANSFER'))
              AND (:q = '' OR t.merchant LIKE CONCAT('%', :q, '%') OR t.note LIKE CONCAT('%', :q, '%') OR t.tags LIKE CONCAT('%', :q, '%'))
            ORDER BY t.txn_date DESC, t.id DESC
            LIMIT :size OFFSET :skip
            """)
    List<Transaction> search(@Param("userId") Long userId, @Param("from") LocalDate from, @Param("to") LocalDate to,
                             @Param("type") String type, @Param("accountId") Long accountId, @Param("categoryId") Long categoryId,
                             @Param("q") String q, @Param("size") int size, @Param("skip") int skip);

    @Query(nativeQuery = true, value = """
            SELECT t.type AS type, SUM(t.amount) AS total, COUNT(*) AS entries FROM transactions t
            WHERE t.user_id = :userId AND t.txn_date BETWEEN :from AND :to
              AND (:type = '' OR t.type = :type)
              AND (:accountId = 0 OR t.account_id = :accountId OR t.to_account_id = :accountId)
              AND (:categoryId = 0 OR t.category_id = :categoryId OR (:categoryId = -1 AND t.category_id IS NULL AND t.type <> 'TRANSFER'))
              AND (:q = '' OR t.merchant LIKE CONCAT('%', :q, '%') OR t.note LIKE CONCAT('%', :q, '%') OR t.tags LIKE CONCAT('%', :q, '%'))
            GROUP BY t.type
            """)
    List<TypeTotal> searchTotals(@Param("userId") Long userId, @Param("from") LocalDate from, @Param("to") LocalDate to,
                                 @Param("type") String type, @Param("accountId") Long accountId,
                                 @Param("categoryId") Long categoryId, @Param("q") String q);

    @Query(nativeQuery = true, value = """
            SELECT type AS type, SUM(amount) AS total, COUNT(*) AS entries FROM transactions
            WHERE user_id = :userId AND txn_date BETWEEN :from AND :to AND type <> 'TRANSFER'
            GROUP BY type
            """)
    List<TypeTotal> typeTotals(@Param("userId") Long userId, @Param("from") LocalDate from, @Param("to") LocalDate to);

    @Query(nativeQuery = true, value = """
            SELECT category_id AS categoryId, SUM(amount) AS total, COUNT(*) AS entries FROM transactions
            WHERE user_id = :userId AND type = :type AND txn_date BETWEEN :from AND :to
            GROUP BY category_id ORDER BY total DESC
            """)
    List<CategoryTotal> categoryTotals(@Param("userId") Long userId, @Param("type") String type,
                                       @Param("from") LocalDate from, @Param("to") LocalDate to);

    @Query(nativeQuery = true, value = """
            SELECT DATE_FORMAT(txn_date, '%Y-%m') AS monthKey, type AS type, SUM(amount) AS total FROM transactions
            WHERE user_id = :userId AND txn_date BETWEEN :from AND :to AND type <> 'TRANSFER'
            GROUP BY monthKey, type ORDER BY monthKey
            """)
    List<MonthTotal> monthTotals(@Param("userId") Long userId, @Param("from") LocalDate from, @Param("to") LocalDate to);

    @Query(nativeQuery = true, value = """
            SELECT category_id AS categoryId, DATE_FORMAT(txn_date, '%Y-%m') AS monthKey, SUM(amount) AS total FROM transactions
            WHERE user_id = :userId AND type = 'EXPENSE' AND category_id IS NOT NULL AND txn_date BETWEEN :from AND :to
            GROUP BY category_id, monthKey
            """)
    List<CategoryMonthTotal> categoryMonthTotals(@Param("userId") Long userId, @Param("from") LocalDate from, @Param("to") LocalDate to);

    @Query(nativeQuery = true, value = """
            SELECT merchant AS merchant, SUM(amount) AS total, COUNT(*) AS entries FROM transactions
            WHERE user_id = :userId AND type = 'EXPENSE' AND merchant IS NOT NULL AND merchant <> '' AND txn_date BETWEEN :from AND :to
            GROUP BY merchant ORDER BY total DESC LIMIT 300
            """)
    List<MerchantTotal> merchantTotals(@Param("userId") Long userId, @Param("from") LocalDate from, @Param("to") LocalDate to);

    @Query(nativeQuery = true, value = """
            SELECT account_id AS accountId, SUM(CASE WHEN type = 'INCOME' THEN amount ELSE -amount END) AS total, COUNT(*) AS entries
            FROM transactions WHERE user_id = :userId GROUP BY account_id
            """)
    List<AccountChange> accountChanges(@Param("userId") Long userId);

    @Query(nativeQuery = true, value = """
            SELECT to_account_id AS accountId, SUM(amount) AS total, COUNT(*) AS entries
            FROM transactions WHERE user_id = :userId AND type = 'TRANSFER' GROUP BY to_account_id
            """)
    List<AccountChange> transfersIn(@Param("userId") Long userId);
}
