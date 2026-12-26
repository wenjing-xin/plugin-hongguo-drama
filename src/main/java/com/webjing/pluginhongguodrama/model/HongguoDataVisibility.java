package com.webjing.pluginhongguodrama.model;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * Controls which personal sections are visible through public APIs and theme templates.
 *
 * <p>Every section is private by default. Enabling {@link #profile} only exposes the display name and avatar, never
 * the Halo username, Hongguo account identifier, credentials, or device identity.
 *
 * @author webjing
 * @since 1.0.0
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
public class HongguoDataVisibility {
    private boolean profile;
    private boolean history;
    private boolean favorites;
    private boolean reservations;
    private boolean reviews;
}
