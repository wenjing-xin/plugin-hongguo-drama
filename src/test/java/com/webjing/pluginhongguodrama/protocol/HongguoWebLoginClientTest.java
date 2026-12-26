package com.webjing.pluginhongguodrama.protocol;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.web.reactive.function.client.ClientResponse;
import org.springframework.web.reactive.function.client.WebClient;
import reactor.core.publisher.Mono;
import reactor.test.StepVerifier;

class HongguoWebLoginClientTest {
    @Test
    void shouldKeepLoginStateIssuedBeforeTheRedirectAndVerifyTheProfile() {
        var client = new HongguoWebLoginClient(WebClient.builder().exchangeFunction(request -> {
            assertEquals("hongguoduanju.com", request.url().getHost());
            var response = ClientResponse.create(HttpStatus.OK);
            switch (request.url().getPath()) {
                case "/passport/web/get_qrcode/" -> response
                        .header(HttpHeaders.SET_COOKIE, "challenge=test; Secure; Path=/")
                        .body("""
                                {"message":"success","data":{"token":"test","qrcode":"AAAAAAAAAAAAAAAAAAAAAAAA"}}
                                """);
                case "/passport/web/check_qrconnect/" -> {
                    assertEquals("challenge=test", request.headers().getFirst(HttpHeaders.COOKIE));
                    response.header(HttpHeaders.SET_COOKIE, "sessionid=fixture; Secure; HttpOnly; Path=/")
                            .body("""
                                    {"message":"success","data":{"status":"3","redirect_url":"/confirm"}}
                                    """);
                }
                case "/confirm" -> response.body("OK");
                case "/passport/account/info/v2/" -> {
                    assertTrue(request.headers().getFirst(HttpHeaders.COOKIE).contains("sessionid=fixture"));
                    response.body("""
                            {"message":"success","data":{"has_login":true,"user_id":"123"}}
                            """);
                }
                default -> throw new AssertionError("Unexpected login request");
            }
            return Mono.just(response.build());
        }).build());
        var jar = HongguoCookieJar.empty();
        StepVerifier.create(client.createQr(jar).flatMap(qr -> client.poll(jar, qr.token())))
                .assertNext(result -> assertEquals(HongguoWebLoginClient.PollResult.Status.CONFIRMED, result.status()))
                .verifyComplete();
    }

    @Test
    void shouldRejectConfirmationWithoutAWebsiteSession() {
        var client = new HongguoWebLoginClient(WebClient.builder().exchangeFunction(request ->
                Mono.just(ClientResponse.create(HttpStatus.OK).body("""
                        {"message":"success","data":{"status":"3","redirect_url":"/confirm"}}
                        """).build())).build());
        StepVerifier.create(client.poll(HongguoCookieJar.empty(), "test"))
                .expectErrorMessage("官网尚未下发登录态，请重新扫码")
                .verify();
    }
}
