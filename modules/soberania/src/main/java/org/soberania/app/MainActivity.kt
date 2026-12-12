package org.soberania.app

import android.Manifest
import android.app.Activity
import android.app.AlertDialog
import android.provider.Settings
import android.content.Intent
import android.content.pm.PackageManager
import android.net.VpnService
import android.os.Build
import android.os.Bundle
import android.view.Gravity
import android.widget.Button
import android.widget.LinearLayout
import android.widget.Space
import android.widget.TextView
import org.soberania.app.packet.lab.TunLabCounters
import org.soberania.app.packet.lab.TunLabPacketSender
import org.soberania.app.transport.wireguard.JniWireGuardNativeEngine
import org.soberania.app.vpn.SoberaniaVpnService

class MainActivity : Activity() {

    private lateinit var status: TextView
    private lateinit var action: Button
    private lateinit var labTest: Button
    private lateinit var wireGuardNativeStatus: TextView
    private lateinit var wireGuardNativeCheck: Button
    private lateinit var blockTest: Button
    private val refreshHandler = android.os.Handler(android.os.Looper.getMainLooper())
    private val periodicRefresh = object : Runnable {
        override fun run() { if (::status.isInitialized) refreshUi(); refreshHandler.postDelayed(this, 1000L) }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        requestNotificationPermissionIfNeeded()
        val screen = android.widget.ScrollView(this).apply {
            addView(buildUi())
            if (Build.VERSION.SDK_INT >= 30) {
                window.setDecorFitsSystemWindows(false)
                setOnApplyWindowInsetsListener { view, insets ->
                    val safe = insets.getInsets(android.view.WindowInsets.Type.systemBars() or
                        android.view.WindowInsets.Type.displayCutout() or android.view.WindowInsets.Type.ime())
                    view.setPadding(safe.left, safe.top, safe.right, safe.bottom)
                    insets
                }
            }
        }
        setContentView(screen)
        screen.requestApplyInsets()
        refreshUi()
    }

    override fun onResume() {
        super.onResume()
        if (::status.isInitialized) refreshUi()
        refreshHandler.removeCallbacks(periodicRefresh)
        refreshHandler.post(periodicRefresh)
    }

    override fun onPause() {
        refreshHandler.removeCallbacks(periodicRefresh)
        super.onPause()
    }

    @Deprecated("Used intentionally to keep M0 free of AndroidX dependencies.")
    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)

        if (requestCode == REQUEST_VPN && resultCode == RESULT_OK) {
            startLabTunnel()
        } else if (requestCode == REQUEST_BLOCK_VPN && resultCode == RESULT_OK) {
            startLabTunnel(SoberaniaVpnService.ACTION_BLOCK_LAB)
        }
    }

    private fun buildUi(): LinearLayout {
        val density = resources.displayMetrics.density
        val padding = (24 * density).toInt()

        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER_HORIZONTAL
            setPadding(padding, padding, padding, padding)
        }

        val title = TextView(this).apply {
            text = getString(R.string.soberania_name)
            textSize = 34f
            gravity = Gravity.CENTER
        }

        val motto = TextView(this).apply {
            text = getString(R.string.motto)
            textSize = 16f
            gravity = Gravity.CENTER
        }

        status = TextView(this).apply {
            textSize = 18f
            gravity = Gravity.CENTER
        }

        action = Button(this).apply {
            setOnClickListener {
                if (SoberaniaVpnService.isRunning) {
                    stopService(Intent(this@MainActivity, SoberaniaVpnService::class.java))
                    status.postDelayed({ refreshUi() }, LAB_REFRESH_DELAY_MS)
                } else {
                    requestVpnPermission()
                }
            }
        }

        labTest = Button(this).apply {
            text = getString(R.string.send_lab_packet)
            isEnabled = false

            setOnClickListener {
                isEnabled = false

                Thread({
                    TunLabPacketSender.send()

                    runOnUiThread {
                        labTest.postDelayed({
                            refreshUi()
                        }, LAB_REFRESH_DELAY_MS)
                    }
                }, "Soberania-M0-TestSender").start()
            }
        }

        wireGuardNativeStatus = TextView(this).apply {
            text = getString(R.string.wireguard_native_not_checked)
            textSize = 14f
            gravity = Gravity.CENTER
        }

        wireGuardNativeCheck = Button(this).apply {
            text = getString(R.string.check_wireguard_native)

            setOnClickListener {
                checkWireGuardNativeEngine()
            }
        }

        blockTest = Button(this).apply {
            text = "Testar bloqueio de rede — 30 segundos"
            setOnClickListener {
                if (SoberaniaVpnService.isRunning) return@setOnClickListener
                AlertDialog.Builder(this@MainActivity)
                    .setTitle("Teste de Kill Switch — sem acesso à internet")
                    .setMessage("Este teste instala rotas IPv4 e IPv6 e descarta os pacotes, sem peer ou servidor. Pode interromper mensagens e chamadas por internet. Não teste durante uma emergência. Encerra após 30 segundos ou pelo botão Parar; a rede normal poderá voltar. Não é proteção permanente.")
                    .setNegativeButton("Cancelar", null)
                    .setPositiveButton("Autorizar teste") { _, _ ->
                        val intent = VpnService.prepare(this@MainActivity)
                        if (intent != null) startActivityForResult(intent, REQUEST_BLOCK_VPN)
                        else startLabTunnel(SoberaniaVpnService.ACTION_BLOCK_LAB)
                    }.show()
            }
        }
        val vpnSettings = Button(this).apply {
            text = "Configurações de VPN do Android"
            setOnClickListener {
                try { startActivity(Intent(Settings.ACTION_VPN_SETTINGS)) }
                catch (_: Exception) { status.text = "Abra as configurações de VPN manualmente." }
            }
        }
        root.addView(title)
        root.addView(space(20))
        root.addView(motto)
        root.addView(space(48))
        root.addView(status)
        root.addView(space(32))
        root.addView(action)
        root.addView(space(16))
        root.addView(labTest)
        root.addView(space(32))
        root.addView(wireGuardNativeStatus)
        root.addView(space(12))
        root.addView(wireGuardNativeCheck)
        root.addView(space(24))
        root.addView(blockTest)
        root.addView(vpnSettings)

        return root
    }

    private fun checkWireGuardNativeEngine() {
        /*
         * Diagnóstico passivo:
         * apenas tenta carregar a biblioteca e consultar a versão.
         * Não cria TUN, não abre peer, não altera rota e não toca em DNS.
         */
        val engine = JniWireGuardNativeEngine()

        wireGuardNativeStatus.text = if (!engine.isAvailable()) {
            getString(R.string.wireguard_native_unavailable)
        } else {
            val version = engine.version() ?: getString(R.string.wireguard_native_unknown_version)
            getString(
                R.string.wireguard_native_available,
                version
            )
        }
    }

    private fun space(dp: Int): Space {
        val density = resources.displayMetrics.density
        return Space(this).apply {
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                (dp * density).toInt()
            )
        }
    }

    private fun requestVpnPermission() {
        val intent = VpnService.prepare(this)
        if (intent != null) {
            @Suppress("DEPRECATION")
            startActivityForResult(intent, REQUEST_VPN)
        } else {
            startLabTunnel()
        }
    }

    private fun startLabTunnel(action: String = SoberaniaVpnService.ACTION_START) {
        val intent = Intent(this, SoberaniaVpnService::class.java)
            .setAction(action)

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            startForegroundService(intent)
        } else {
            startService(intent)
        }

        status.postDelayed({ refreshUi() }, LAB_REFRESH_DELAY_MS)
    }

    private fun refreshUi() {
        blockTest.isEnabled = !SoberaniaVpnService.isRunning
        if (SoberaniaVpnService.blockLabActive) {
            status.text = "TESTE DE BLOQUEIO ATIVO — sem encaminhamento de rede. Não é proteção permanente."
            action.text = "Parar teste de bloqueio"
            labTest.isEnabled = false
            return
        }
        if (SoberaniaVpnService.isRunning) {
            val snapshot = TunLabCounters.snapshot()

            status.text = if (snapshot.running) {
                getString(
                    R.string.status_tun_probe,
                    snapshot.ipv4Packets,
                    snapshot.ipv6Packets,
                    snapshot.unknownPackets,
                    snapshot.bytes
                )
            } else {
                getString(R.string.status_tun_probe_unavailable)
            }

            action.setText(R.string.stop_lab)
            labTest.isEnabled = snapshot.running
        } else {
            status.setText(R.string.status_idle)
            action.setText(R.string.activate_lab)
            labTest.isEnabled = false
        }
    }

    private fun requestNotificationPermissionIfNeeded() {
        if (
            Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) {
            requestPermissions(arrayOf(Manifest.permission.POST_NOTIFICATIONS), REQUEST_NOTIFICATIONS)
        }
    }

    companion object {
        private const val REQUEST_VPN = 1001
        private const val REQUEST_BLOCK_VPN = 1003
        private const val REQUEST_NOTIFICATIONS = 1002
        private const val LAB_REFRESH_DELAY_MS = 250L
    }
}
