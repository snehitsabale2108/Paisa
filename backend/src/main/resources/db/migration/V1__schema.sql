CREATE TABLE users (
    id              BIGINT PRIMARY KEY AUTO_INCREMENT,
    name            VARCHAR(80)  NOT NULL,
    email           VARCHAR(160) NOT NULL UNIQUE,
    password_hash   VARCHAR(100),
    google_id       VARCHAR(64) UNIQUE,
    role            VARCHAR(10)  NOT NULL DEFAULT 'USER',
    currency        CHAR(3)      NOT NULL DEFAULT 'INR',
    language        CHAR(2)      NOT NULL DEFAULT 'en',
    email_reminders BOOLEAN      NOT NULL DEFAULT TRUE,
    created_at      DATETIME     NOT NULL
);

CREATE TABLE refresh_tokens (
    id         BIGINT PRIMARY KEY AUTO_INCREMENT,
    user_id    BIGINT   NOT NULL,
    token_hash CHAR(64) NOT NULL UNIQUE,
    expires_at DATETIME NOT NULL,
    FOREIGN KEY (user_id) REFERENCES users (id) ON DELETE CASCADE
);

CREATE TABLE password_resets (
    id         BIGINT PRIMARY KEY AUTO_INCREMENT,
    user_id    BIGINT   NOT NULL,
    token_hash CHAR(64) NOT NULL UNIQUE,
    expires_at DATETIME NOT NULL,
    FOREIGN KEY (user_id) REFERENCES users (id) ON DELETE CASCADE
);

CREATE TABLE accounts (
    id              BIGINT PRIMARY KEY AUTO_INCREMENT,
    user_id         BIGINT         NOT NULL,
    type            VARCHAR(12)    NOT NULL,
    name            VARCHAR(60)    NOT NULL,
    opening_balance DECIMAL(12, 2) NOT NULL DEFAULT 0,
    created_at      DATETIME       NOT NULL,
    FOREIGN KEY (user_id) REFERENCES users (id) ON DELETE CASCADE
);

CREATE TABLE categories (
    id      BIGINT PRIMARY KEY AUTO_INCREMENT,
    user_id BIGINT NULL,
    name    VARCHAR(40) NOT NULL,
    type    VARCHAR(10) NOT NULL,
    icon    VARCHAR(30) NOT NULL DEFAULT 'tag',
    color   VARCHAR(12) NOT NULL DEFAULT 'slate',
    FOREIGN KEY (user_id) REFERENCES users (id) ON DELETE CASCADE
);

CREATE TABLE transactions (
    id              BIGINT PRIMARY KEY AUTO_INCREMENT,
    user_id         BIGINT         NOT NULL,
    account_id      BIGINT         NOT NULL,
    to_account_id   BIGINT         NULL,
    category_id     BIGINT         NULL,
    amount          DECIMAL(12, 2) NOT NULL,
    type            VARCHAR(10)    NOT NULL,
    merchant        VARCHAR(80)    NULL,
    note            VARCHAR(255)   NULL,
    tags            VARCHAR(160)   NULL,
    txn_date        DATE           NOT NULL,
    source          VARCHAR(12)    NOT NULL DEFAULT 'MANUAL',
    category_source VARCHAR(12)    NULL,
    receipt_file    VARCHAR(80)    NULL,
    created_at      DATETIME       NOT NULL,
    INDEX idx_txn_user_date (user_id, txn_date),
    INDEX idx_txn_user_category (user_id, category_id, txn_date),
    FOREIGN KEY (user_id) REFERENCES users (id) ON DELETE CASCADE,
    FOREIGN KEY (account_id) REFERENCES accounts (id) ON DELETE CASCADE,
    FOREIGN KEY (to_account_id) REFERENCES accounts (id) ON DELETE CASCADE,
    FOREIGN KEY (category_id) REFERENCES categories (id) ON DELETE SET NULL
);

CREATE TABLE category_feedback (
    id             BIGINT PRIMARY KEY AUTO_INCREMENT,
    user_id        BIGINT       NOT NULL,
    transaction_id BIGINT       NULL,
    text           VARCHAR(255) NOT NULL,
    predicted_id   BIGINT       NULL,
    corrected_id   BIGINT       NOT NULL,
    created_at     DATETIME     NOT NULL,
    FOREIGN KEY (user_id) REFERENCES users (id) ON DELETE CASCADE,
    FOREIGN KEY (transaction_id) REFERENCES transactions (id) ON DELETE SET NULL,
    FOREIGN KEY (predicted_id) REFERENCES categories (id) ON DELETE SET NULL,
    FOREIGN KEY (corrected_id) REFERENCES categories (id) ON DELETE CASCADE
);

CREATE TABLE budgets (
    id           BIGINT PRIMARY KEY AUTO_INCREMENT,
    user_id      BIGINT         NOT NULL,
    category_id  BIGINT         NOT NULL,
    month_key    CHAR(7)        NOT NULL,
    limit_amount DECIMAL(12, 2) NOT NULL,
    UNIQUE KEY uq_budget (user_id, category_id, month_key),
    FOREIGN KEY (user_id) REFERENCES users (id) ON DELETE CASCADE,
    FOREIGN KEY (category_id) REFERENCES categories (id) ON DELETE CASCADE
);

CREATE TABLE goals (
    id            BIGINT PRIMARY KEY AUTO_INCREMENT,
    user_id       BIGINT         NOT NULL,
    name          VARCHAR(60)    NOT NULL,
    icon          VARCHAR(30)    NOT NULL DEFAULT 'target',
    target_amount DECIMAL(12, 2) NOT NULL,
    saved_amount  DECIMAL(12, 2) NOT NULL DEFAULT 0,
    target_date   DATE           NOT NULL,
    created_at    DATETIME       NOT NULL,
    FOREIGN KEY (user_id) REFERENCES users (id) ON DELETE CASCADE
);

CREATE TABLE recurring_payments (
    id          BIGINT PRIMARY KEY AUTO_INCREMENT,
    user_id     BIGINT         NOT NULL,
    account_id  BIGINT         NULL,
    category_id BIGINT         NULL,
    merchant    VARCHAR(80)    NOT NULL,
    amount      DECIMAL(12, 2) NOT NULL,
    frequency   VARCHAR(10)    NOT NULL,
    next_due    DATE           NOT NULL,
    detected    BOOLEAN        NOT NULL DEFAULT FALSE,
    active      BOOLEAN        NOT NULL DEFAULT TRUE,
    INDEX idx_recurring_due (user_id, next_due),
    FOREIGN KEY (user_id) REFERENCES users (id) ON DELETE CASCADE,
    FOREIGN KEY (account_id) REFERENCES accounts (id) ON DELETE SET NULL,
    FOREIGN KEY (category_id) REFERENCES categories (id) ON DELETE SET NULL
);

CREATE TABLE anomalies (
    id             BIGINT PRIMARY KEY AUTO_INCREMENT,
    user_id        BIGINT        NOT NULL,
    transaction_id BIGINT        NOT NULL,
    kind           VARCHAR(12)   NOT NULL,
    score          DECIMAL(4, 3) NOT NULL DEFAULT 0,
    reason         VARCHAR(255)  NOT NULL,
    status         VARCHAR(10)   NOT NULL DEFAULT 'OPEN',
    created_at     DATETIME      NOT NULL,
    UNIQUE KEY uq_anomaly (transaction_id, kind),
    FOREIGN KEY (user_id) REFERENCES users (id) ON DELETE CASCADE,
    FOREIGN KEY (transaction_id) REFERENCES transactions (id) ON DELETE CASCADE
);

CREATE TABLE predictions (
    id               BIGINT PRIMARY KEY AUTO_INCREMENT,
    user_id          BIGINT         NOT NULL,
    category_id      BIGINT         NOT NULL,
    month_key        CHAR(7)        NOT NULL,
    predicted_amount DECIMAL(12, 2) NOT NULL,
    method           VARCHAR(12)    NOT NULL,
    model_version    VARCHAR(40)    NULL,
    created_at       DATETIME       NOT NULL,
    UNIQUE KEY uq_prediction (user_id, category_id, month_key),
    FOREIGN KEY (user_id) REFERENCES users (id) ON DELETE CASCADE,
    FOREIGN KEY (category_id) REFERENCES categories (id) ON DELETE CASCADE
);

CREATE TABLE monthly_summaries (
    id         BIGINT PRIMARY KEY AUTO_INCREMENT,
    user_id    BIGINT   NOT NULL,
    month_key  CHAR(7)  NOT NULL,
    content    TEXT     NOT NULL,
    created_at DATETIME NOT NULL,
    UNIQUE KEY uq_summary (user_id, month_key),
    FOREIGN KEY (user_id) REFERENCES users (id) ON DELETE CASCADE
);

CREATE TABLE notifications (
    id         BIGINT PRIMARY KEY AUTO_INCREMENT,
    user_id    BIGINT       NOT NULL,
    type       VARCHAR(12)  NOT NULL,
    message    VARCHAR(255) NOT NULL,
    link       VARCHAR(60)  NULL,
    dedupe_key VARCHAR(80)  NOT NULL,
    read_at    DATETIME     NULL,
    created_at DATETIME     NOT NULL,
    UNIQUE KEY uq_notification (user_id, dedupe_key),
    FOREIGN KEY (user_id) REFERENCES users (id) ON DELETE CASCADE
);

CREATE TABLE split_expenses (
    id         BIGINT PRIMARY KEY AUTO_INCREMENT,
    user_id    BIGINT         NOT NULL,
    title      VARCHAR(80)    NOT NULL,
    amount     DECIMAL(12, 2) NOT NULL,
    paid_by    VARCHAR(40)    NULL,
    split_date DATE           NOT NULL,
    FOREIGN KEY (user_id) REFERENCES users (id) ON DELETE CASCADE
);

CREATE TABLE split_shares (
    id         BIGINT PRIMARY KEY AUTO_INCREMENT,
    user_id    BIGINT         NOT NULL,
    split_id   BIGINT         NOT NULL,
    person     VARCHAR(40)    NOT NULL,
    amount     DECIMAL(12, 2) NOT NULL,
    direction  VARCHAR(8)     NOT NULL,
    settled_at DATETIME       NULL,
    FOREIGN KEY (user_id) REFERENCES users (id) ON DELETE CASCADE,
    FOREIGN KEY (split_id) REFERENCES split_expenses (id) ON DELETE CASCADE
);

CREATE TABLE debts (
    id              BIGINT PRIMARY KEY AUTO_INCREMENT,
    user_id         BIGINT         NOT NULL,
    name            VARCHAR(60)    NOT NULL,
    balance         DECIMAL(12, 2) NOT NULL,
    annual_rate     DECIMAL(5, 2)  NOT NULL,
    monthly_payment DECIMAL(12, 2) NOT NULL,
    FOREIGN KEY (user_id) REFERENCES users (id) ON DELETE CASCADE
);

CREATE TABLE audit_logs (
    id         BIGINT PRIMARY KEY AUTO_INCREMENT,
    user_id    BIGINT      NULL,
    action     VARCHAR(60) NOT NULL,
    created_at DATETIME    NOT NULL,
    INDEX idx_audit_user (user_id, created_at)
);
