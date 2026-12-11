package org.donttreadonmysmartphone.app;

import android.accessibilityservice.AccessibilityService;
import android.accessibilityservice.AccessibilityServiceInfo;
import android.view.accessibility.AccessibilityEvent;
import android.os.Build;

import java.lang.ref.WeakReference;

/** Porta mínima da ação global do MEGA3 Split Rescue.
 *  Sem leitura de janelas, sem telemetria e sem execução automática.
 */
public final class SplitAccessibilityService extends AccessibilityService {
    private static WeakReference<SplitAccessibilityService> current = new WeakReference<>(null);

    @Override
    protected void onServiceConnected() {
        super.onServiceConnected();
        AccessibilityServiceInfo info = getServiceInfo();
        if (info != null) {
            info.eventTypes = 0;
            setServiceInfo(info);
        }
        current = new WeakReference<>(this);
    }

    @Override
    public void onAccessibilityEvent(AccessibilityEvent event) {
        // Não observa eventos nem conteúdo da tela.
    }

    @Override
    public void onInterrupt() {
        // Sem processo de observação contínua.
    }

    @Override
    public void onDestroy() {
        current.clear();
        super.onDestroy();
    }

    /** Android 11+ exposes the currently available global actions. */
    private static boolean available(SplitAccessibilityService instance, int action) {
        if (Build.VERSION.SDK_INT < 30) return true;
        return instance.getSystemActions().stream().anyMatch(item -> item.getId() == action);
    }

    public static boolean openRecents() {
        SplitAccessibilityService instance = current.get();
        return instance != null && available(instance, GLOBAL_ACTION_RECENTS)
                && instance.performGlobalAction(GLOBAL_ACTION_RECENTS);
    }

    public static String toggleSplitScreen() {
        SplitAccessibilityService instance = current.get();
        if (instance == null) return "Alternador desligado. Ative-o nas configurações de Acessibilidade.";
        if (!available(instance, GLOBAL_ACTION_TOGGLE_SPLIT_SCREEN))
            return "Android não anunciou essa ação global. Use os aplicativos recentes ou o diagnóstico de multi-janela.";
        return instance.performGlobalAction(GLOBAL_ACTION_TOGGLE_SPLIT_SCREEN)
                ? "Android aceitou o pedido. Confira visualmente a divisão; não é confirmação de recuperação."
                : "Android recusou a ação. Use aplicativos recentes ou consulte o diagnóstico.";
    }
}
