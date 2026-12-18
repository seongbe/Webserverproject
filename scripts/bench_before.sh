#!/usr/bin/env bash
# 마이그레이션 전/후 비교용 측정 스크립트.
# 같은 스크립트를 Spring 버전에도 돌릴 수 있도록 URL만 환경변수로 바꾼다.
#
# 사용법:
#   BASE=http://localhost:8080/project/viewmodel ./scripts/bench_before.sh
#
# 필요: ab(macOS 기본 포함), curl, mysql CLI, ProjectDB(root/1234)
set -euo pipefail

BASE=${BASE:-http://localhost:8080/project/viewmodel}
MYSQL=${MYSQL:-/opt/homebrew/opt/mysql/bin/mysql}
DB="-u root -p1234 ProjectDB"
OUT=${OUT:-$(mktemp -d)}
mkdir -p "$OUT"
N=${N:-2000}
C=${C:-20}

LOGIN_URL="$BASE/onborading/login_process.jsp"
SIGNUP_URL="$BASE/onborading/insert_process.jsp"
SEAT_LIST_URL="$BASE/page/ticket_buy_page.jsp"
BOARD_URL="$BASE/page/other_page.jsp"
BOOK_URL="$BASE/page/updateSeats.jsp"
MAIN_URL="$BASE/main.jsp"

sql() { $MYSQL $DB -N -e "$1" 2>/dev/null; }
conns() { $MYSQL -u root -p1234 -N -e "SHOW GLOBAL STATUS LIKE 'Connections'" 2>/dev/null | awk '{print $2}'; }

signup() { # $1=username
  curl -s -o /dev/null --data-urlencode "username=$1" -d passwd=pw -d name=t \
    -d phone1=010 -d phone2=0000 -d phone3=0000 --data-urlencode "sex=남성" "$SIGNUP_URL"
}
login() { # $1=username $2=cookiejar
  curl -s -o /dev/null -c "$2" -d "username=$1" -d passwd=pw "$LOGIN_URL"
}

echo "== 결과 저장 위치: $OUT"
sql "UPDATE seats SET is_occupied=FALSE; DELETE FROM user_seats; DELETE FROM LoginUser WHERE username LIKE 'bench%';"

# ---------- 1. 동시 예매 정합성 ----------
echo
echo "== 1) 동시 예매: 10명이 좌석 1번을 동시에 예매"
for i in $(seq 1 10); do signup "bench$i"; login "bench$i" "$OUT/c$i.txt"; done
seq 1 10 | xargs -P 10 -I{} sh -c "curl -s -b $OUT/c{}.txt -d seats=1 $BOOK_URL > $OUT/r{}.txt"
ok=$(cat "$OUT"/r*.txt | grep -c '^success' || true)
owners=$(sql "SELECT COUNT(*) FROM user_seats WHERE seat_id=1")
echo "   success 응답: $ok / 10   좌석1 소유 기록: $owners   (기대값: 1 / 1)"

echo "== 1-b) 순차 재예매: 이미 팔린 좌석 1번을 다른 사람이 다시 예매"
r=$(curl -s -b "$OUT/c2.txt" -d seats=1 "$BOOK_URL" | tr -d '\r\n')
echo "   응답: $r   (기대값: 실패)"

# ---------- 2. 응답 시간 / 처리량 ----------
echo
echo "== 2) 부하 측정 (n=$N, c=$C, keep-alive)"
SID=$(awk '/JSESSIONID/{print $7}' "$OUT/c1.txt")
printf 'username=bench1&passwd=pw' > "$OUT/login.body"
ab -q -n 200 -c 10 "$MAIN_URL" >/dev/null 2>&1 # warm-up (JSP 컴파일)

run() {
  local name=$1; shift
  local c0 c1; c0=$(conns)
  ab -q -k -n "$N" -c "$C" "$@" > "$OUT/ab_$name.txt" 2>&1
  c1=$(conns)
  printf '   %-12s rps=%-9s mean=%-7sms p50=%-4s p95=%-4s p99=%-4s fail=%-5s newDBconn=%s\n' "$name" \
    "$(awk '/Requests per second/{print $4}' "$OUT/ab_$name.txt")" \
    "$(awk '/Time per request.*\(mean\)$/{print $4}' "$OUT/ab_$name.txt")" \
    "$(awk '$1=="50%"{print $2}' "$OUT/ab_$name.txt")" \
    "$(awk '$1=="95%"{print $2}' "$OUT/ab_$name.txt")" \
    "$(awk '$1=="99%"{print $2}' "$OUT/ab_$name.txt")" \
    "$(awk '/Failed requests/{print $3}' "$OUT/ab_$name.txt")" \
    "$((c1 - c0 - 1))"
}
run main_nodb  "$MAIN_URL"
run login      -p "$OUT/login.body" -T application/x-www-form-urlencoded "$LOGIN_URL"
run seat_list  -C "JSESSIONID=$SID" "$SEAT_LIST_URL"
run board_list -C "JSESSIONID=$SID" "$BOARD_URL"

# ---------- 3. 고부하 시 오류 ----------
echo
echo "== 3) 좌석 조회 동시 200: DB 연결 고갈 여부"
ab -v 4 -k -n 1000 -c 200 -C "JSESSIONID=$SID" "$SEAT_LIST_URL" > "$OUT/ab_c200.txt" 2>&1
echo "   'Too many connections' 응답 수: $(grep -c 'Too many connections' "$OUT/ab_c200.txt" || true) / 1000"
echo "   그중 HTTP 200으로 나간 에러 페이지인지: $(grep -c '^HTTP/1.1 200' "$OUT/ab_c200.txt" || true) 개의 응답이 200"

sql "UPDATE seats SET is_occupied=FALSE; DELETE FROM user_seats; DELETE FROM LoginUser WHERE username LIKE 'bench%';"
echo
echo "== 완료 (테스트 데이터 정리됨)"
