package com.webjing.pluginhongguodrama.model;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * A short-lived QR login attempt. The polling identifier is scoped to the site's console.
 *
 * @author webjing
 * @since 1.0.0
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
public class HongguoQrStart {
    private String attemptId;
    private String imageDataUrl;
    private long expiresAt;
}
