-- 좌석 번호를 열(A~J)과 번호(1~10)로 나눈다. 숫자로 정렬되도록 (A2가 A10보다 앞)
-- V1에서 만든 seat 테이블은 비어 있는 상태에서 적용된다.
ALTER TABLE seat
    DROP INDEX uk_seat_match_seat_no,
    DROP COLUMN seat_no,
    ADD COLUMN seat_row    VARCHAR(2) NOT NULL AFTER match_id,
    ADD COLUMN seat_number INT        NOT NULL AFTER seat_row,
    ADD CONSTRAINT uk_seat_match_row_number UNIQUE (match_id, seat_row, seat_number);
