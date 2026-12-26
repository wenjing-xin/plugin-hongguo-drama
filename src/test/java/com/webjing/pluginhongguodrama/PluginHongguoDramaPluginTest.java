package com.webjing.pluginhongguodrama;

import static org.mockito.Mockito.verify;

import com.webjing.pluginhongguodrama.extension.HongguoSnapshot;
import com.webjing.pluginhongguodrama.service.HongguoSyncCoordinator;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import run.halo.app.extension.Scheme;
import run.halo.app.extension.SchemeManager;
import run.halo.app.plugin.PluginContext;

@ExtendWith(MockitoExtension.class)
class PluginHongguoDramaPluginTest {

    @Mock
    PluginContext context;

    @Mock
    SchemeManager schemeManager;

    @Mock
    HongguoSyncCoordinator syncCoordinator;

    @InjectMocks
    PluginHongguoDramaPlugin plugin;

    @Test
    void contextLoads() {
        plugin.start();
        plugin.stop();
        verify(schemeManager).register(HongguoSnapshot.class);
        verify(syncCoordinator).start();
        verify(syncCoordinator).stop();
        verify(schemeManager).unregister(Scheme.buildFromType(HongguoSnapshot.class));
    }
}
