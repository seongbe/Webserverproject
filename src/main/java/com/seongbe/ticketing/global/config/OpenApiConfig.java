package com.seongbe.ticketing.global.config;

import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.Operation;
import io.swagger.v3.oas.models.PathItem;
import io.swagger.v3.oas.models.info.Info;
import io.swagger.v3.oas.models.responses.ApiResponse;
import io.swagger.v3.oas.models.responses.ApiResponses;
import org.springdoc.core.customizers.OpenApiCustomizer;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/** Swagger 문서 설정. springdoc이 꺼진 profile에서는 이 Bean들이 만들어져도 노출되지 않는다 */
@Configuration
public class OpenApiConfig {

    @Bean
    public OpenAPI ticketingOpenApi() {
        return new OpenAPI().info(new Info()
                .title("경기 좌석 예매 API")
                .version("v1")
                .description("""
                        인증은 세션 쿠키(JSESSIONID) 방식입니다. Swagger UI에서 `POST /api/auth/login`을 먼저 호출하면
                        같은 브라우저의 이후 요청에 쿠키가 자동으로 붙습니다.
                        POST 요청의 CSRF 헤더(X-XSRF-TOKEN)는 Swagger UI가 자동으로 넣습니다.
                        XSRF-TOKEN 쿠키가 없으면 GET 요청(예: 경기 목록)을 한 번 먼저 호출하세요.
                        실패 응답 형식: {"code": "ERROR_CODE", "message": "..."}"""));
    }

    /** 로그아웃은 Controller가 아니라 Security 필터가 처리하므로 문서에 직접 추가한다 */
    @Bean
    public OpenApiCustomizer logoutEndpointCustomizer() {
        return openApi -> openApi.path("/api/auth/logout", new PathItem().post(new Operation()
                .addTagsItem("인증")
                .summary("로그아웃")
                .description("세션을 무효화하고 JSESSIONID 쿠키를 삭제합니다.")
                .responses(new ApiResponses()
                        .addApiResponse("204", new ApiResponse().description("로그아웃 성공")))));
    }
}
