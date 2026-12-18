package com.seongbe.ticketing.reservation;

import com.seongbe.ticketing.reservation.service.IdempotencyService;
import java.time.LocalDateTime;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/** 만료된 멱등 기록 삭제. 사용자 요청과 무관하고 늦게 실행돼도 정합성에 영향이 없다 (설계 1.3) */
@Slf4j
@Component
@RequiredArgsConstructor
public class IdempotencyCleanupScheduler {

    private final IdempotencyService idempotencyService;

    @Scheduled(initialDelayString = "PT1M", fixedDelayString = "PT1H")
    public void deleteExpired() {
        int deleted = idempotencyService.deleteExpired(LocalDateTime.now());
        if (deleted > 0) {
            log.info("Deleted {} expired idempotency records", deleted);
        }
    }
}
