package com.seongbe.ticketing.reservation.service;

import com.seongbe.ticketing.global.exception.BusinessException;
import com.seongbe.ticketing.global.exception.ErrorCode;
import com.seongbe.ticketing.reservation.domain.IdempotencyRecord;
import com.seongbe.ticketing.reservation.repository.IdempotencyRecordRepository;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.Duration;
import java.time.LocalDateTime;
import java.util.HexFormat;
import java.util.List;
import java.util.Optional;
import java.util.stream.Collectors;
import lombok.RequiredArgsConstructor;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class IdempotencyServiceImpl implements IdempotencyService {

    /** 보관 기간 (설계 4장) */
    private static final Duration TTL = Duration.ofHours(24);

    private final IdempotencyRecordRepository idempotencyRecordRepository;

    @Override
    public String fingerprint(Long matchId, List<Long> sortedSeatIds) {
        String source = matchId + ":" + sortedSeatIds.stream().map(String::valueOf).collect(Collectors.joining(","));
        try {
            byte[] digest = MessageDigest.getInstance("SHA-256").digest(source.getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(digest);
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException("SHA-256 not available", e); // 모든 JVM이 지원해야 하는 알고리즘
        }
    }

    @Override
    @Transactional
    public Optional<Long> findCompletedReservationId(Long memberId, String idemKey, String requestHash) {
        Optional<IdempotencyRecord> found = idempotencyRecordRepository.findByMemberIdAndIdemKey(memberId, idemKey);
        if (found.isEmpty()) {
            return Optional.empty();
        }
        IdempotencyRecord record = found.get();
        if (record.isExpired(LocalDateTime.now())) {
            // 만료됐지만 스케줄러가 아직 안 지운 기록: 지우고 새 요청으로 처리한다
            idempotencyRecordRepository.delete(record);
            idempotencyRecordRepository.flush();
            return Optional.empty();
        }
        if (!record.isSameRequest(requestHash)) {
            throw new BusinessException(ErrorCode.IDEMPOTENCY_KEY_REUSED);
        }
        return Optional.of(record.getReservationId());
    }

    @Override
    @Transactional
    public void save(Long memberId, String idemKey, String requestHash, Long reservationId) {
        IdempotencyRecord record = IdempotencyRecord.create(memberId, idemKey, requestHash, reservationId,
                LocalDateTime.now().plus(TTL));
        try {
            idempotencyRecordRepository.saveAndFlush(record);
        } catch (DataIntegrityViolationException e) {
            // 같은 키의 다른 요청이 먼저 저장함 (설계 4장)
            throw new BusinessException(ErrorCode.IDEMPOTENCY_IN_PROGRESS);
        }
    }

    @Override
    @Transactional(propagation = Propagation.REQUIRES_NEW, readOnly = true)
    public boolean existsInNewTransaction(Long memberId, String idemKey) {
        return idempotencyRecordRepository.existsByMemberIdAndIdemKey(memberId, idemKey);
    }

    @Override
    @Transactional
    public int deleteExpired(LocalDateTime now) {
        return idempotencyRecordRepository.deleteExpired(now);
    }
}
