package com.webjing.pluginhongguodrama.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.webjing.pluginhongguodrama.protocol.HongguoCredentials;
import com.webjing.pluginhongguodrama.util.HongguoValues;
import java.nio.charset.StandardCharsets;
import java.util.Map;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import reactor.core.publisher.Mono;
import reactor.test.StepVerifier;
import run.halo.app.extension.Metadata;
import run.halo.app.extension.ReactiveExtensionClient;
import run.halo.app.extension.Secret;

@ExtendWith(MockitoExtension.class)
class HongguoCredentialStoreTest {

    @Mock
    ReactiveExtensionClient client;

    HongguoCredentialStore store;

    @BeforeEach
    void setUp() {
        store = new HongguoCredentialStore(client);
    }

    @Test
    void shouldCreateOpaqueSecretWithoutStringData() {
        String resourceName = HongguoCredentialStore.RESOURCE_NAME;
        when(client.fetch(Secret.class, resourceName)).thenReturn(Mono.empty());
        when(client.create(any(Secret.class)))
                .thenAnswer(invocation -> Mono.just(invocation.getArgument(0)));

        StepVerifier.create(store.save(credentials())).verifyComplete();

        var captor = ArgumentCaptor.forClass(Secret.class);
        verify(client).create(captor.capture());
        var secret = captor.getValue();
        assertEquals(resourceName, secret.getMetadata().getName());
        assertEquals(Secret.SECRET_TYPE_OPAQUE, secret.getType());
        assertNull(secret.getStringData());
        assertEquals(
                HongguoValues.MANAGED_BY_VALUE,
                secret.getMetadata().getLabels().get(HongguoValues.MANAGED_BY_LABEL));
        String encoded = new String(
                secret.getData().get(HongguoCredentialStore.DATA_KEY), StandardCharsets.UTF_8);
        assertEquals("10001", HongguoCredentials.fromJson(encoded).deviceId());
        assertFalse(encoded.isBlank());
    }

    @Test
    void shouldUpdateExistingSecretAndDiscardStringData() {
        String resourceName = HongguoCredentialStore.RESOURCE_NAME;
        var existing = new Secret();
        var metadata = new Metadata();
        metadata.setName(resourceName);
        existing.setMetadata(metadata);
        existing.setStringData(Map.of("legacy", "value"));
        existing.setData(Map.of("other", new byte[] {1}));
        when(client.fetch(Secret.class, resourceName)).thenReturn(Mono.just(existing));
        when(client.update(existing)).thenReturn(Mono.just(existing));

        StepVerifier.create(store.save(credentials())).verifyComplete();

        assertNull(existing.getStringData());
        assertTrue(existing.getData().containsKey("other"));
        assertTrue(existing.getData().containsKey(HongguoCredentialStore.DATA_KEY));
    }

    @Test
    void shouldReadAndDeleteStoredCredentials() {
        String resourceName = HongguoCredentialStore.RESOURCE_NAME;
        var secret = new Secret();
        var metadata = new Metadata();
        metadata.setName(resourceName);
        secret.setMetadata(metadata);
        secret.setData(Map.of(
                HongguoCredentialStore.DATA_KEY,
                credentials().toJson().getBytes(StandardCharsets.UTF_8)));
        when(client.fetch(Secret.class, resourceName)).thenReturn(Mono.just(secret));
        when(client.delete(secret)).thenReturn(Mono.just(secret));

        StepVerifier.create(store.get())
                .assertNext(value -> assertEquals(credentials(), value))
                .verifyComplete();
        StepVerifier.create(store.delete()).verifyComplete();

        verify(client).delete(secret);
    }

    private static HongguoCredentials credentials() {
        return new HongguoCredentials(
                "sid=fixture",
                "10001",
                "20002",
                "",
                Map.of("device_type", "Test Phone"),
                HongguoCredentials.Source.APP);
    }
}
