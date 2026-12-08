-- Kimlik doğrulama: araştırmacının dağıttığı gizli katılımcı kodları ve giriş token'ları.
-- Kodun ve token'ın kendisi saklanmaz, yalnızca hash'i (hex SHA-256 / HMAC-SHA256, 64 karakter).

-- Onayın verildiği an (KVKK kaydı). Eski katılımcılarda boş kalır.
ALTER TABLE participant ADD COLUMN consent_given_at TIMESTAMPTZ NULL;

-- Bir katılımcının birden fazla kodu olabilir (kaybolan kod iptal edilip yenisi verilir),
-- ama geçerli (revoked_at IS NULL) olan en fazla bir tane.
CREATE TABLE participant_code (
                                  code_hash      VARCHAR(64) PRIMARY KEY,
                                  participant_id UUID        NOT NULL REFERENCES participant (participant_id),
                                  created_at     TIMESTAMPTZ NOT NULL DEFAULT now(),
                                  revoked_at     TIMESTAMPTZ NULL
);
CREATE UNIQUE INDEX uq_participant_code_active ON participant_code (participant_id) WHERE revoked_at IS NULL;

CREATE TABLE auth_token (
                            token_hash     VARCHAR(64) PRIMARY KEY,
                            participant_id UUID        NOT NULL REFERENCES participant (participant_id),
                            created_at     TIMESTAMPTZ NOT NULL DEFAULT now(),
                            expires_at     TIMESTAMPTZ NOT NULL
);
CREATE INDEX idx_auth_token_participant ON auth_token (participant_id);
CREATE INDEX idx_auth_token_expires ON auth_token (expires_at);
