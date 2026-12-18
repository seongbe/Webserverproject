package com.seongbe.ticketing.reservation.repository;

import com.seongbe.ticketing.reservation.domain.ReservationSeat;
import java.util.Collection;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

public interface ReservationSeatRepository extends JpaRepository<ReservationSeat, Long> {

    List<ReservationSeat> findByReservationIdIn(Collection<Long> reservationIds);
}
