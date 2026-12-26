package com.webjing.pluginhongguodrama.model;

import java.util.ArrayList;
import java.util.List;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * Result of one account synchronization.
 *
 * @author webjing
 * @since 1.0.0
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
public class HongguoSyncResult {
    private HongguoSnapshotView snapshot;
    private List<String> warnings = new ArrayList<>();
}
