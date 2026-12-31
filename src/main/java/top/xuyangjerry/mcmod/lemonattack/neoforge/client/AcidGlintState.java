package top.xuyangjerry.mcmod.lemonattack.neoforge.client;

import java.util.concurrent.atomic.AtomicInteger;

// 当前正在渲染的物品是否带酸味锻造（ItemRenderer.render 期间有效）
public final class AcidGlintState {
    private static final ThreadLocal<Boolean> ACTIVE = ThreadLocal.withInitial(() -> Boolean.FALSE);
    private static final AtomicInteger RENDER_LOGS = new AtomicInteger();
    private static final AtomicInteger BUFFER_LOGS = new AtomicInteger();

    public static void set(boolean active) {
        ACTIVE.set(active);
    }

    public static boolean isActive() {
        return ACTIVE.get();
    }

    // 临时诊断用，两类日志各自限流，互不影响
    public static boolean shouldLogRender() {
        return RENDER_LOGS.incrementAndGet() <= 3;
    }

    public static boolean shouldLogBuffer() {
        return BUFFER_LOGS.incrementAndGet() <= 3;
    }

    private AcidGlintState() {
    }
}
