package com.seongbe.ticketing.member.dto;

public final class MemberValidation {

    public static final String LOGIN_ID_REGEX = "^[a-z0-9_]{4,20}$";
    public static final String LOGIN_ID_MESSAGE = "아이디는 영문 소문자, 숫자, _ 로 4~20자입니다.";

    private MemberValidation() {
    }
}
