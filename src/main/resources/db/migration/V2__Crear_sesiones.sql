CREATE TABLE sesiones (
    id CHAR(36) PRIMARY KEY,
    usuario_id BIGINT NOT NULL,
    generacion BIGINT NOT NULL,
    expira_en TIMESTAMP(6) NOT NULL,
    revocada BOOLEAN NOT NULL DEFAULT FALSE,
    INDEX idx_sesiones_expira_en (expira_en)
);
