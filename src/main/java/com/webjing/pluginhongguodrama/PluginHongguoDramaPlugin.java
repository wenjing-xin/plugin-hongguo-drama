package com.webjing.pluginhongguodrama;

import com.webjing.pluginhongguodrama.extension.HongguoSnapshot;
import com.webjing.pluginhongguodrama.service.HongguoSyncCoordinator;
import org.springframework.stereotype.Component;
import run.halo.app.plugin.BasePlugin;
import run.halo.app.plugin.PluginContext;
import run.halo.app.extension.Scheme;
import run.halo.app.extension.SchemeManager;

/**
 * Plugin main class to manage the lifecycle of the plugin.
 *
 * <p>This class must be public and have a public constructor.
 *
 * <p>Only one main class extending {@link BasePlugin} is allowed per plugin.
 *
 * @author webjing
 * @since 1.0.0
 */
@Component
public class PluginHongguoDramaPlugin extends BasePlugin {
    private final SchemeManager schemeManager;
    private final HongguoSyncCoordinator syncCoordinator;

    public PluginHongguoDramaPlugin(
            PluginContext pluginContext,
            SchemeManager schemeManager,
            HongguoSyncCoordinator syncCoordinator) {
        super(pluginContext);
        this.schemeManager = schemeManager;
        this.syncCoordinator = syncCoordinator;
    }

    @Override
    public void start() {
        schemeManager.register(HongguoSnapshot.class);
        syncCoordinator.start();
    }

    @Override
    public void stop() {
        syncCoordinator.stop();
        schemeManager.unregister(Scheme.buildFromType(HongguoSnapshot.class));
    }
}
