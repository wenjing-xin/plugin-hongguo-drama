package com.webjing.pluginhongguodrama.protocol;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.time.Duration;
import org.springframework.core.io.buffer.DataBufferLimitException;
import org.springframework.http.HttpHeaders;
import org.springframework.web.reactive.function.client.ExchangeStrategies;
import org.springframework.web.reactive.function.client.WebClient;
import reactor.core.publisher.Mono;

/**
 * Shared non-blocking HTTP primitives for fixed upstream hosts.
 *
 * @author webjing
 * @since 1.0.0
 */
final class HongguoHttpSupport {
    static final int DEFAULT_RESPONSE_LIMIT = 4 * 1024 * 1024;
    static final int DETAIL_RESPONSE_LIMIT = 8 * 1024 * 1024;
    static final ObjectMapper JSON = new ObjectMapper();

    private HongguoHttpSupport() {
    }

    static WebClient client(int maxInMemorySize) {
        return WebClient.builder()
                .exchangeStrategies(ExchangeStrategies.builder()
                        .codecs(configurer -> configurer.defaultCodecs()
                                .maxInMemorySize(maxInMemorySize))
                        .build())
                .build();
    }

    static Mono<ResponseData> exchange(WebClient.RequestHeadersSpec<?> request) {
        return request.exchangeToMono(response -> {
                    var status = response.statusCode();
                    var headers = response.headers().asHttpHeaders();
                    if (status.is3xxRedirection()) {
                        return Mono.just(new ResponseData(status.value(), headers, ""));
                    }
                    return response.bodyToMono(String.class)
                            .defaultIfEmpty("")
                            .map(body -> new ResponseData(status.value(), headers, body));
                })
                .timeout(Duration.ofSeconds(25));
    }

    static JsonNode parseObject(String body, String message) {
        try {
            var node = JSON.readTree(body);
            if (node == null || !node.isObject()) {
                throw new HongguoProtocolException(message);
            }
            return node;
        } catch (HongguoProtocolException e) {
            throw e;
        } catch (Exception e) {
            throw new HongguoProtocolException(message);
        }
    }

    static String body(ResponseData response, String message) {
        if (response.status() < 200 || response.status() >= 300) {
            throw new HongguoProtocolException(message);
        }
        if (response.body().isBlank()) {
            throw new HongguoProtocolException(message);
        }
        return response.body();
    }

    static boolean isBodyLimit(Exception error) {
        return error instanceof DataBufferLimitException;
    }

    record ResponseData(int status, HttpHeaders headers, String body) {
        boolean redirect() {
            return status >= 300 && status < 400;
        }
    }
}
