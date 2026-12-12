package org.donttreadonmysmartphone.app;

/** Select a best-effort strategy by actual OS capabilities; never changes app compat policy. */
final class MultiWindowLaunchCommand {
    private MultiWindowLaunchCommand() {}
    private static String component(String value) {
        if (value == null || !value.matches("[A-Za-z0-9_.$]+/[A-Za-z0-9_.$]+"))
            throw new IllegalArgumentException("Componente Android inválido");
        return "'" + value + "'";
    }
    static String build(String first, String second) {
        String a = component(first), b = component(second);
        if (a.equals(b)) throw new IllegalArgumentException("Selecione dois aplicativos distintos");
        return String.format(java.util.Locale.ROOT, """
                sdk=$(getprop ro.build.version.sdk)
                case "$sdk" in ''|*[!0-9]*) echo 'SDK_DESCONHECIDO'; exit 2;; esac
                support=$(am supports-split-screen-multi-window 2>&1)
                echo "SDK=$sdk; SUPORTE=$support"
                case "$support" in
                  true) ;;
                  false) echo 'SPLIT_NAO_ANUNCIADO: consulte diagnostico'; exit 2;;
                  *) echo 'SUPORTE_INDETERMINADO: use aplicativos recentes'; exit 2;;
                esac
                if [ "$sdk" -ge 32 ]; then
                  echo 'TENTATIVA_ADJACENTE (Android 12L+)'
                  am start -W -n %s || exit 1
                  am start -W -f 0x10001000 -n %s || exit 1
                elif [ "$sdk" -ge 28 ] && [ "$sdk" -le 30 ]; then
                  echo 'TENTATIVA_LEGADA (Android 9-11)'
                  am start -W --windowingMode 3 -n %s || exit 1
                  am start -W --windowingMode 4 -n %s || exit 1
                else
                  echo 'ESTRATEGIA_AUTOMATICA_NAO_VALIDADA: use aplicativos recentes'
                  exit 2
                fi
                echo 'PEDIDOS_ENVIADOS: confirme visualmente; nao comprova split'
                """,a,b,a,b);
    }
}
