package com.seongbe.ticketing.reservation.domain;

import com.seongbe.ticketing.global.common.BaseTimeEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

/** 예매한 좌석 이력. 취소 후 재판매되면 좌석 하나에 여러 행이 생길 수 있다 (설계 2.2) */
@Entity
@Table(name = "reservation_seat")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class ReservationSeat extends BaseTimeEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "reservation_id", nullable = false)
    private Long reservationId;

    @Column(name = "seat_id", nullable = false)
    private Long seatId;

    /** 예매 시점의 가격. 좌석 가격이 나중에 바뀌어도 기록은 유지된다 */
    @Column(nullable = false)
    private int price;

    private ReservationSeat(Long reservationId, Long seatId, int price) {
        this.reservationId = reservationId;
        this.seatId = seatId;
        this.price = price;
    }

    public static ReservationSeat of(Long reservationId, Long seatId, int price) {
        return new ReservationSeat(reservationId, seatId, price);
    }
}
