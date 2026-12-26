package com.webjing.pluginhongguodrama.service;

import com.webjing.pluginhongguodrama.model.HongguoQrPoll;
import com.webjing.pluginhongguodrama.model.HongguoQrStart;
import com.webjing.pluginhongguodrama.protocol.HongguoAccountApiClient;
import com.webjing.pluginhongguodrama.protocol.HongguoCookieJar;
import com.webjing.pluginhongguodrama.protocol.HongguoCredentials;
import com.webjing.pluginhongguodrama.protocol.HongguoDeviceRegistrar;
import com.webjing.pluginhongguodrama.protocol.HongguoProtocolException;
import com.webjing.pluginhongguodrama.protocol.HongguoWebLoginClient;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicReference;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;
import reactor.core.publisher.Mono;

/**
 * Coordinates the short-lived website QR login attempt for the site's single account.
 *
 * @author webjing
 * @since 1.0.0
 */
@Service
public class HongguoQrLoginService {
    private static final Duration ATTEMPT_TTL = Duration.ofMinutes(10);
    private final AtomicReference<LoginAttempt> attempt = new AtomicReference<>();
    private final HongguoCredentialStore credentialStore;
    private final HongguoSnapshotStore snapshotStore;
    private final HongguoWebLoginClient webLoginClient;
    private final HongguoDeviceRegistrar deviceRegistrar;
    private final HongguoAccountApiClient accountApiClient;

    @Autowired
    public HongguoQrLoginService(
            HongguoCredentialStore credentialStore, HongguoSnapshotStore snapshotStore) {
        this(
                credentialStore,
                snapshotStore,
                new HongguoWebLoginClient(),
                new HongguoDeviceRegistrar(),
                new HongguoAccountApiClient());
    }

    HongguoQrLoginService(
            HongguoCredentialStore credentialStore,
            HongguoSnapshotStore snapshotStore,
            HongguoWebLoginClient webLoginClient,
            HongguoDeviceRegistrar deviceRegistrar,
            HongguoAccountApiClient accountApiClient) {
        this.credentialStore = credentialStore;
        this.snapshotStore = snapshotStore;
        this.webLoginClient = webLoginClient;
        this.deviceRegistrar = deviceRegistrar;
        this.accountApiClient = accountApiClient;
    }

    public Mono<HongguoQrStart> start() {
        purgeExpired();
        var jar = HongguoCookieJar.empty();
        return webLoginClient.createQr(jar)
                .map(challenge -> {
                    var now = Instant.now();
                    var created = new LoginAttempt(
                            UUID.randomUUID().toString(),
                            challenge.token(),
                            jar,
                            now.plus(ATTEMPT_TTL),
                            deviceRegistrar.newDeviceProfile());
                    attempt.set(created);
                    return new HongguoQrStart(
                            created.id, challenge.imageDataUrl(), challenge.expiresAt());
                })
                .onErrorMap(this::sanitize);
    }

    public Mono<HongguoQrPoll> poll(String attemptId) {
        if (attemptId == null || attemptId.isBlank()) {
            return Mono.error(new ResponseStatusException(HttpStatus.NOT_FOUND, "登录二维码不存在"));
        }
        var current = attempt.get();
        if (current == null || !current.id.equals(attemptId)) {
            return Mono.error(new ResponseStatusException(HttpStatus.NOT_FOUND, "登录二维码不存在"));
        }
        if (current.expiresAt.isBefore(Instant.now())) {
            attempt.compareAndSet(current, null);
            return Mono.just(new HongguoQrPoll("EXPIRED", null, "二维码已过期，请重新获取"));
        }
        if (!current.polling.compareAndSet(false, true)) {
            return Mono.error(new ResponseStatusException(HttpStatus.CONFLICT, "登录状态正在检查"));
        }
        return webLoginClient.poll(current.cookies, current.token)
                .flatMap(result -> switch (result.status()) {
                    case PENDING -> Mono.just(new HongguoQrPoll("PENDING", null, ""));
                    case SCANNED -> Mono.just(new HongguoQrPoll("SCANNED", null, "已扫码，请在手机上确认"));
                    case EXPIRED -> {
                        attempt.compareAndSet(current, null);
                        yield Mono.just(new HongguoQrPoll("EXPIRED", null, result.message()));
                    }
                    case CONFIRMED -> complete(current, result)
                            .doFinally(signal -> attempt.compareAndSet(current, null))
                            .map(account -> new HongguoQrPoll("CONFIRMED", account, "连接成功"));
                })
                .onErrorMap(this::sanitize)
                .doFinally(signal -> current.polling.set(false));
    }

    private Mono<com.webjing.pluginhongguodrama.model.HongguoAccountView> complete(
            LoginAttempt current, HongguoWebLoginClient.PollResult result) {
        Mono<HongguoCredentials> credentials = current.pendingCredentials == null
                ? deviceRegistrar.register(current.deviceProfile)
                        .map(registered -> {
                            var created = new HongguoCredentials(
                                    result.cookieHeader(),
                                    registered.deviceId(),
                                    registered.installId(),
                                    registered.appDeviceCookie(),
                                    current.deviceProfile,
                                    HongguoCredentials.Source.WEBSITE);
                            current.pendingCredentials = created;
                            return created;
                        })
                : Mono.just(current.pendingCredentials);
        return credentials
                .flatMap(created -> accountApiClient.profile(created).map(profile -> {
                    current.pendingCredentials = created;
                    return profile;
                }).flatMap(profile -> credentialStore.get()
                        .map(Optional::of)
                        .defaultIfEmpty(Optional.empty())
                        .flatMap(previous -> credentialStore.save(created)
                                .then(snapshotStore.update(spec -> {
                                    if (!profile.accountId().equals(spec.getAccountId())) {
                                        spec.setPublicProfile(false);
                                        spec.setPublicHistory(false);
                                        spec.setPublicFavorites(false);
                                        spec.setPublicReservations(false);
                                        spec.setPublicReviews(false);
                                        spec.setLastSyncedAt(null);
                                        spec.setHistory(new ArrayList<>());
                                        spec.setFavorites(new ArrayList<>());
                                        spec.setReservationsOnline(new ArrayList<>());
                                        spec.setReservationsOffline(new ArrayList<>());
                                    }
                                    spec.setAccountId(profile.accountId());
                                    spec.setDisplayName(profile.displayName());
                                    spec.setAvatarUrl(profile.avatarUrl());
                                    spec.setConnectedAt(Instant.now().toString());
                                }))
                                .onErrorResume(error -> restoreCredential(previous.orElse(null))
                                        .then(Mono.error(error)))
                                .map(snapshot -> HongguoViewMappers.snapshot(snapshot).getAccount()))));
    }

    private Mono<Void> restoreCredential(HongguoCredentials previous) {
        return previous == null
                ? credentialStore.delete()
                : credentialStore.save(previous);
    }

    private void purgeExpired() {
        var now = Instant.now();
        var current = attempt.get();
        if (current != null && current.expiresAt.isBefore(now)) {
            attempt.compareAndSet(current, null);
        }
    }

    private Throwable sanitize(Throwable error) {
        if (error instanceof ResponseStatusException || error instanceof HongguoProtocolException) {
            return error;
        }
        return new HongguoProtocolException("红果登录服务暂不可用，请稍后重试");
    }

    private static final class LoginAttempt {
        private final String id;
        private final String token;
        private final HongguoCookieJar cookies;
        private final Instant expiresAt;
        private final AtomicBoolean polling = new AtomicBoolean();
        private final java.util.Map<String, String> deviceProfile;
        private volatile HongguoCredentials pendingCredentials;

        private LoginAttempt(
                String id,
                String token,
                HongguoCookieJar cookies,
                Instant expiresAt,
                java.util.Map<String, String> deviceProfile) {
            this.id = id;
            this.token = token;
            this.cookies = cookies;
            this.expiresAt = expiresAt;
            this.deviceProfile = deviceProfile;
        }
    }
}
