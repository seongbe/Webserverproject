-- 설계 문서: docs/migration/02-architecture-draft.md 2장
-- `match`는 MySQL 예약어라서 항상 백틱으로 감싼다.

CREATE TABLE member (
    id            BIGINT       NOT NULL AUTO_INCREMENT,
    login_id      VARCHAR(20)  NOT NULL,
    password_hash VARCHAR(100) NOT NULL,
    name          VARCHAR(50)  NOT NULL,
    phone         VARCHAR(20)  NOT NULL,
    gender        VARCHAR(10)  NOT NULL,
    role          VARCHAR(20)  NOT NULL,
    created_at    DATETIME(6)  NOT NULL,
    updated_at    DATETIME(6)  NOT NULL,
    PRIMARY KEY (id),
    CONSTRAINT uk_member_login_id UNIQUE (login_id)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci;

CREATE TABLE `match` (
    id         BIGINT       NOT NULL AUTO_INCREMENT,
    title      VARCHAR(100) NOT NULL,
    venue      VARCHAR(100) NOT NULL,
    starts_at  DATETIME(6)  NOT NULL,
    status     VARCHAR(20)  NOT NULL,
    created_at DATETIME(6)  NOT NULL,
    updated_at DATETIME(6)  NOT NULL,
    PRIMARY KEY (id)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci;

CREATE TABLE reservation (
    id           BIGINT      NOT NULL AUTO_INCREMENT,
    member_id    BIGINT      NOT NULL,
    match_id     BIGINT      NOT NULL,
    status       VARCHAR(20) NOT NULL,
    total_amount INT         NOT NULL,
    cancelled_at DATETIME(6) NULL,
    created_at   DATETIME(6) NOT NULL,
    updated_at   DATETIME(6) NOT NULL,
    PRIMARY KEY (id),
    INDEX idx_reservation_member_created (member_id, created_at),
    CONSTRAINT fk_reservation_member FOREIGN KEY (member_id) REFERENCES member (id),
    CONSTRAINT fk_reservation_match FOREIGN KEY (match_id) REFERENCES `match` (id)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci;

CREATE TABLE seat (
    id             BIGINT      NOT NULL AUTO_INCREMENT,
    match_id       BIGINT      NOT NULL,
    seat_no        VARCHAR(10) NOT NULL,
    price          INT         NOT NULL,
    status         VARCHAR(20) NOT NULL,
    reservation_id BIGINT      NULL,
    created_at     DATETIME(6) NOT NULL,
    updated_at     DATETIME(6) NOT NULL,
    PRIMARY KEY (id),
    CONSTRAINT uk_seat_match_seat_no UNIQUE (match_id, seat_no),
    INDEX idx_seat_match_status (match_id, status),
    CONSTRAINT fk_seat_match FOREIGN KEY (match_id) REFERENCES `match` (id),
    CONSTRAINT fk_seat_reservation FOREIGN KEY (reservation_id) REFERENCES reservation (id)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci;

CREATE TABLE reservation_seat (
    id             BIGINT      NOT NULL AUTO_INCREMENT,
    reservation_id BIGINT      NOT NULL,
    seat_id        BIGINT      NOT NULL,
    price          INT         NOT NULL,
    created_at     DATETIME(6) NOT NULL,
    updated_at     DATETIME(6) NOT NULL,
    PRIMARY KEY (id),
    INDEX idx_reservation_seat_reservation (reservation_id),
    INDEX idx_reservation_seat_seat (seat_id),
    CONSTRAINT fk_reservation_seat_reservation FOREIGN KEY (reservation_id) REFERENCES reservation (id),
    CONSTRAINT fk_reservation_seat_seat FOREIGN KEY (seat_id) REFERENCES seat (id)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci;

CREATE TABLE idempotency_record (
    id             BIGINT      NOT NULL AUTO_INCREMENT,
    member_id      BIGINT      NOT NULL,
    idem_key       VARCHAR(64) NOT NULL,
    request_hash   CHAR(64)    NOT NULL,
    reservation_id BIGINT      NOT NULL,
    expires_at     DATETIME(6) NOT NULL,
    created_at     DATETIME(6) NOT NULL,
    updated_at     DATETIME(6) NOT NULL,
    PRIMARY KEY (id),
    CONSTRAINT uk_idempotency_member_key UNIQUE (member_id, idem_key),
    INDEX idx_idempotency_expires_at (expires_at),
    CONSTRAINT fk_idempotency_member FOREIGN KEY (member_id) REFERENCES member (id),
    CONSTRAINT fk_idempotency_reservation FOREIGN KEY (reservation_id) REFERENCES reservation (id)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci;
