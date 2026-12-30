CREATE TABLE investments (
    id              BIGINT PRIMARY KEY AUTO_INCREMENT,
    user_id         BIGINT         NOT NULL,
    name            VARCHAR(80)    NOT NULL,
    type            VARCHAR(12)    NOT NULL,
    invested_amount DECIMAL(12, 2) NOT NULL DEFAULT 0,
    current_value   DECIMAL(12, 2) NOT NULL DEFAULT 0,
    value_date      DATE           NOT NULL,
    sip_amount      DECIMAL(12, 2) NULL,
    sip_day         INT            NULL,
    sip_next        DATE           NULL,
    account_id      BIGINT         NULL,
    created_at      DATETIME       NOT NULL,
    INDEX idx_investment_user (user_id),
    FOREIGN KEY (user_id) REFERENCES users (id) ON DELETE CASCADE,
    FOREIGN KEY (account_id) REFERENCES accounts (id) ON DELETE SET NULL
);

ALTER TABLE transactions
    ADD COLUMN investment_id BIGINT NULL,
    ADD CONSTRAINT fk_txn_investment FOREIGN KEY (investment_id) REFERENCES investments (id) ON DELETE SET NULL;
