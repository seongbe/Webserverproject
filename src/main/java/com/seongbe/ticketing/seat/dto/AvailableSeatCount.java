package com.seongbe.ticketing.seat.dto;

/** 경기별 잔여석 집계 결과 (JPQL 생성자 표현식용) */
public record AvailableSeatCount(Long matchId, long count) {
}
