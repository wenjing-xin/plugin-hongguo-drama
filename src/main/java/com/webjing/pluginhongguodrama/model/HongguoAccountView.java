package com.webjing.pluginhongguodrama.model;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * Non-sensitive connection status for the site's single Hongguo account.
 *
 * @author webjing
 * @since 1.0.0
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
public class HongguoAccountView {
    private boolean connected;
    private String accountId;
    private String displayName;
    private String avatarUrl;
    private String connectedAt;
    private String lastSyncedAt;
    private HongguoDataVisibility visibility = new HongguoDataVisibility();
}
