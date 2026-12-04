package com.michelloliveira.controlelg.update

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageInstaller
import android.os.Build

/**
 * Resultado da instalação da atualização: o Android primeiro pede a
 * confirmação do usuário, depois reporta sucesso ou falha.
 */
class InstallReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        when (
            val status = intent.getIntExtra(
                PackageInstaller.EXTRA_STATUS,
                PackageInstaller.STATUS_FAILURE,
            )
        ) {
            PackageInstaller.STATUS_PENDING_USER_ACTION -> {
                // janela do Android: "Quer atualizar este app?"
                val confirm = if (Build.VERSION.SDK_INT >= 33) {
                    intent.getParcelableExtra(Intent.EXTRA_INTENT, Intent::class.java)
                } else {
                    @Suppress("DEPRECATION")
                    intent.getParcelableExtra(Intent.EXTRA_INTENT)
                }
                if (confirm == null) {
                    Updates.failed("Sem janela de confirmação")
                    return
                }
                try {
                    context.startActivity(confirm.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
                } catch (e: Exception) {
                    Updates.failed(e.message ?: "Falha ao abrir confirmação")
                }
            }
            PackageInstaller.STATUS_SUCCESS -> Updates.installed()
            else -> {
                val message = intent.getStringExtra(PackageInstaller.EXTRA_STATUS_MESSAGE)
                    ?: "status $status"
                Updates.failed(
                    if (status == PackageInstaller.STATUS_FAILURE_ABORTED) {
                        "Atualização cancelada"
                    } else {
                        message
                    },
                )
            }
        }
    }
}
