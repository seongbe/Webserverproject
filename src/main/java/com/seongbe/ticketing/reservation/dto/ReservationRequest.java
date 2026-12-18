package com.seongbe.ticketing.reservation.dto;

import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;
import java.util.List;

public record ReservationRequest(
        @NotNull @Positive
        Long matchId,

        @NotEmpty @Size(max = 4, message = "한 번에 최대 4석까지 예매할 수 있습니다.")
        List<@NotNull @Positive Long> seatIds
) {
    /** 중복 제거 + 오름차순. 락을 항상 같은 순서로 잡아 데드락을 줄인다 (설계 3.1) */
    public List<Long> sortedDistinctSeatIds() {
        return seatIds.stream().distinct().sorted().toList();
    }
}
