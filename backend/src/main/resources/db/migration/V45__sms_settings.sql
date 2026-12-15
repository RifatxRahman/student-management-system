-- CUS-03: SMS গেটওয়ের সেটিংস এখন DB-তে (admin UI থেকে বদলানো যায়)। টোকেন encrypted অবস্থায় থাকে।
CREATE TABLE sms_settings (
    id BIGINT NOT NULL,
    enabled BOOLEAN NOT NULL DEFAULT FALSE,
    provider VARCHAR(40) NOT NULL DEFAULT 'greenweb',
    api_url VARCHAR(255),
    token_encrypted VARCHAR(1024),
    sender_id VARCHAR(60),
    default_language VARCHAR(8) NOT NULL DEFAULT 'BN',
    cost_per_sms DECIMAL(8,4) NOT NULL DEFAULT 0.2500,
    updated_at DATETIME(6) NOT NULL,
    PRIMARY KEY (id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;
