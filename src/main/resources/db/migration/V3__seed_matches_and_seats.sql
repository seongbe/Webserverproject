-- legacy ticket_page.jsp에 하드코딩돼 있던 경기 10개를 옮긴다.
-- 날짜는 2026/2027년으로 옮기고, 지난 경기는 CLOSED, 예정 경기는 OPEN으로 둔다.
INSERT INTO `match` (title, venue, starts_at, status, created_at, updated_at) VALUES
    ('FC라플 vs 동국',     '동국대학교 대운동장', '2026-06-09 16:30:00', 'CLOSED', NOW(6), NOW(6)),
    ('FC라플 vs 의정부FC', '곤제 근린공원',       '2026-06-09 19:00:00', 'CLOSED', NOW(6), NOW(6)),
    ('FC서울 vs FC부산',   '서울 월드컵 경기장',  '2026-06-12 14:00:00', 'CLOSED', NOW(6), NOW(6)),
    ('FC대전 vs FC인천',   '대전 월드컵 경기장',  '2026-06-12 18:00:00', 'CLOSED', NOW(6), NOW(6)),
    ('FC수원 vs FC광주',   '수원 월드컵 경기장',  '2027-06-15 15:00:00', 'OPEN',   NOW(6), NOW(6)),
    ('FC제주 vs FC전북',   '제주 월드컵 경기장',  '2027-06-15 17:30:00', 'OPEN',   NOW(6), NOW(6)),
    ('FC서울 vs FC부산',   '서울 월드컵 경기장',  '2027-07-01 16:30:00', 'OPEN',   NOW(6), NOW(6)),
    ('FC대전 vs FC인천',   '대전 월드컵 경기장',  '2027-07-01 19:00:00', 'OPEN',   NOW(6), NOW(6)),
    ('FC수원 vs FC광주',   '수원 월드컵 경기장',  '2027-07-03 14:00:00', 'OPEN',   NOW(6), NOW(6)),
    ('FC제주 vs FC전북',   '제주 월드컵 경기장',  '2027-07-03 18:00:00', 'OPEN',   NOW(6), NOW(6));

-- 경기마다 좌석 100개: 열 A~J × 번호 1~10, 전 좌석 10,000원
INSERT INTO seat (match_id, seat_row, seat_number, price, status, reservation_id, created_at, updated_at)
WITH RECURSIVE seat_rows (n) AS (
    SELECT 0 UNION ALL SELECT n + 1 FROM seat_rows WHERE n < 9
), seat_numbers (n) AS (
    SELECT 1 UNION ALL SELECT n + 1 FROM seat_numbers WHERE n < 10
)
SELECT m.id, CHAR(65 + r.n USING utf8mb4), c.n, 10000, 'AVAILABLE', NULL, NOW(6), NOW(6)
FROM `match` m
CROSS JOIN seat_rows r
CROSS JOIN seat_numbers c;
